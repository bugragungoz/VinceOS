#!/bin/bash
# Replaces the signatures listed in rom/certs.txt, all public keys among them, with our own.
# Changes the files in place, so work on a copy.
# Usage: rom/sign.sh DIR KEYS_DIR
#   DIR       ext4 images (system.img, vendor.img, ...) or folders with unpacked partitions
#   KEYS_DIR  ROLE.pk8 and ROLE.x509.pem for: release platform media shared networkstack bluetooth
#             sdk_sandbox nfc apex. The apex key must be RSA 4096.
# Needs: apksigner zipalign avbtool e2fsprogs openssl unzip zip. Root only for unpacked partitions.
set -euo pipefail
export LC_ALL=C TZ=UTC E2FSPROGS_FAKE_TIME=1230768000

ROLES='release platform media shared networkstack bluetooth sdk_sandbox nfc apex'
SHIM=com.android.apex.cts.shim    # Android checks the hash of this module, it must stay as it is

die() { echo "error: $*" >&2; exit 1; }
[ $# = 2 ] || { sed -n '2,8s/^# //p' "$0"; exit 2; }
for t in apksigner zipalign avbtool debugfs dumpe2fs e2fsck openssl unzip zip; do
    command -v $t >/dev/null || die "$t is not installed"
done
dir=$(realpath "$1") keys=$(realpath "$2")
certs=$(realpath "${CERTS:-$(dirname "$0")/certs.txt}")
work=$(mktemp -d "$dir/work.XXXXXX")
trap 'wait; chmod -R u+rwX "${work:?}"; rm -rf "${work:?}"' EXIT

pem_sha() { openssl x509 -in "$1" -outform DER | sha256sum | cut -d' ' -f1; }
role_of() { awk -v c="$1" '$1 == c {print $2}' "$certs"; }

# Newer versions of apksigner move the files inside a zip unless told not to.
keep_alignment=()
if apksigner sign --help 2>&1 | grep -q -e --alignment-preserved; then keep_alignment=(--alignment-preserved true); fi

echo "Checking keys"
declare -A ours
for r in $ROLES; do
    key=$keys/$r.pk8 cert=$keys/$r.x509.pem
    [ -f "$key" ] && [ -f "$cert" ] || die "$r.pk8 or $r.x509.pem is missing"
    pub=$(openssl pkcs8 -inform DER -nocrypt -in "$key" 2>/dev/null | openssl pkey -pubout 2>/dev/null) ||
        die "$r.pk8 is not an unencrypted PKCS#8 key in DER format"
    [ "$pub" = "$(openssl x509 -in "$cert" -noout -pubkey)" ] || die "$r.pk8 and $r.x509.pem do not belong together"
    ours[$r]=$(pem_sha "$cert")
    [ -z "$(role_of "${ours[$r]}")" ] || die "$r.x509.pem is one of the keys to replace"
done
[ "$(printf '%s\n' "${ours[@]}" | sort -u | wc -l)" = ${#ours[@]} ] || die "two roles have the same key"
(umask 077; openssl pkcs8 -inform DER -nocrypt -in "$keys/apex.pk8" -out "$work/apex.pem")
avbtool extract_public_key --key "$work/apex.pem" --output "$work/apex_pubkey"
[ "$(stat -c %s "$work/apex_pubkey")" = 1032 ] || die "the apex key is not RSA 4096"

# function: run it for every line of the input, a few at a time
each() {
    local f running=0
    while read -r f; do
        if ((running == $(nproc))); then wait -n || exit 1; running=$((running - 1)); fi
        "$1" "$f" < /dev/null & running=$((running + 1))
    done
    while ((running)); do wait -n || exit 1; running=$((running - 1)); done
}

# file [any]: sha256 of the certificate that Android will see. "any": an unknown test key is no error
signer() {
    local out sum
    out=$(apksigner verify --print-certs --min-sdk-version 36 "$1" 2>/dev/null) ||
        out=$(apksigner verify --print-certs "$1" 2>/dev/null) || die "no valid signature: ${1#"$work"/}"
    sum=$(sed -n 's/^Signer .*certificate SHA-256 digest: //p' <<< "$out" | sort -u)
    [ "$(wc -w <<< "$sum")" = 1 ] || die "more than one signer: ${1#"$work"/}"
    [[ ${2:-} = any || -n $(role_of "$sum") || " ${ours[*]} " = *" $sum "* || $out != *android@android.com* ]] ||
        die "signed with an Android test key that is not in certs.txt: ${1#"$work"/}"
    echo "$sum"
}

# file role [options]: new signature, same file
sign() {
    local tmp
    tmp=$(mktemp -u "$work/signed.XXXXXX")
    apksigner sign --key "$keys/$2.pk8" --cert "$keys/$2.x509.pem" --v4-signing-enabled false "${@:3}" \
        --out "$tmp" "$1" 2> "$tmp.log" || { cat "$tmp.log" >&2; die "could not sign $1"; }
    replace "$1" "$tmp"
    rm -f "$tmp" "$tmp.log"
}

# file new: change the content, keep mode, owner, label and date
replace() {
    local date
    date=$(stat -c %y "$1")
    cat "$2" > "$1"
    touch -d "$date" "$1"
}

# image folder
extract() {
    mkdir "$2"
    debugfs -R 'features' "$1" 2>/dev/null | grep -q extent || die "${1##*/} is not ext4; unpack it first"
    debugfs -R "rdump / $2" "$1" > /dev/null 2>&1
    rm -rf "${2:?}/lost+found"
    [ -n "$(ls "$2")" ] || die "could not extract $1"
}

free_blocks() { dumpe2fs -h "$1" 2>/dev/null | awk '/^Free blocks:/ {print $3}'; }

# image path: "logical physical length [Uninit]" of every extent
extents() {
    debugfs -R "dump_extents -l \"$2\"" "$1" 2>/dev/null | tail -n +2 | tr '/-' '  ' |
        awk '{print $5, $7, $9, $10}'
}

# image path file [grow]: write new content into an existing file. Only its blocks and size change.
# Returns 1 without a change if there is no room or, without "grow", if it needs new blocks.
put() {
    local img=$1 path=$2 new=$3 grow=${4:-} blocks old_size need a b p n
    local t=$img.put
    rm -rf "$t"; mkdir "$t"
    debugfs -R "dump \"$path\" $t/old" "$img" > /dev/null 2>&1
    old_size=$(stat -c %s "$t/old")
    blocks=$((($(stat -c %s "$new") + 4095) / 4096))
    extents "$img" "$path" > "$t/map"

    # Files in an APEX share equal blocks. There, touch only blocks that differ and never a shared one.
    : > "$t/shared"
    if debugfs -R features "$img" 2>/dev/null | grep -q shared_blocks; then
        { cmp -l "$t/old" "$new" 2>/dev/null || true; } | awk -v old="$old_size" -v blocks="$blocks" '
            {b = int(($1 - 1) / 4096)} NR == 1 || b != last {if (b < blocks) seen[b]; last = b}
            END {for (b = int(old / 4096); b < blocks; b++) seen[b]; for (b in seen) print b}' | sort -n > "$t/write"
        shared_blocks "$img" > "$t/shared"
    else
        seq 0 $((blocks - 1)) > "$t/write"
    fi
    awk -v blocks=$blocks -v t="$t" '
        FILENAME ~ /shared$/ {shared[$1]; next}
        FILENAME ~ /map$/ {for (i = 0; i < $3; i++) at[$1 + i] = $2 + i; next}
        {if (!($1 in at)) print $1 > (t "/alloc")
         else if (at[$1] in shared) {print $1 > (t "/alloc"); print $1, at[$1] > (t "/free")}}
        END {for (b in at) if (b + 0 >= blocks) print b, at[b], (at[b] in shared ? "" : "own") > (t "/free")
        }' "$t/shared" "$t/map" "$t/write"
    touch "$t/alloc" "$t/free"
    need=$(wc -l < "$t/alloc")
    # More than four extents need a block of their own.
    if ((need)); then
        a=0
        ((need + $(wc -l < "$t/map") <= 4)) || a=$((2 + need / 300))
        [ -n "$grow" ] && ((need + a <= $(free_blocks "$img"))) || { rm -r "$t"; return 1; }
    fi

    {
        while read -r b p n; do
            echo "punch \"$path\" $b $b"
            [ "$n" = own ] || echo "setb $p"
        done < "$t/free"
        ranges < "$t/alloc" | while read -r a b; do echo "fallocate \"$path\" $a $b"; done
        echo "set_inode_field \"$path\" size $(stat -c %s "$new")"
    } > "$t/cmd"
    run_debugfs "$t" "$img"
    # New blocks read as zeros until their extent is marked as written.
    extents "$img" "$path" > "$t/map"
    awk -v path="$path" '$4 == "Uninit" {print "extent_open \"" path "\"\ngoto_block " $1 "\nreplace_node " $1, $3, $2 "\nextent_close"}' \
        "$t/map" > "$t/cmd"
    run_debugfs "$t" "$img"
    ! extents "$img" "$path" | grep -q Uninit || die "unwritten blocks in $path"

    cp "$new" "$t/new"
    truncate -s $((blocks * 4096)) "$t/new"
    awk 'FILENAME ~ /map$/ {for (i = 0; i < $3; i++) at[$1 + i] = $2 + i; next}
        {if (!($1 in at)) exit 1
         if (n && $1 == a + n && at[$1] == p + n) {n++; next}
         if (n) print a, p, n
         a = $1; p = at[$1]; n = 1}
        END {if (n) print a, p, n}' "$t/map" "$t/write" > "$t/runs" || die "no block for a part of $path"
    while read -r a p n; do
        dd if="$t/new" of="$img" bs=4096 skip="$a" seek="$p" count="$n" conv=notrunc status=none
    done < "$t/runs"
    debugfs -R "dump \"$path\" $t/back" "$img" > /dev/null 2>&1
    cmp "$t/back" "$new" || die "$path is wrong after writing"
    rm -r "$t"
}
# folder with a file of commands, image: debugfs always exits 0, so any message is an error
run_debugfs() {
    debugfs -w -f "$1/cmd" "$2" 2>&1 | grep -vE '^(debugfs|extent: )' > "$1/err" || true
    [ ! -s "$1/err" ] || { cat "$1/err" >&2; die "debugfs failed"; }
}
# numbers, one per line: "first last" of every run
ranges() { awk 'NR > 1 && $1 == b + 1 {b = $1; next} NR > 1 {print a, b} {a = b = $1} END {if (NR) print a, b}'; }
# image: physical blocks that are used more than once
shared_blocks() {
    local inodes
    inodes=$(dumpe2fs -h "$1" 2>/dev/null | awk '/^Inode count:/ {print $3}')
    seq 11 "$inodes" | sed 's/.*/dump_extents -l <&>/' > "$1.cmd"
    debugfs -f "$1.cmd" "$1" 2>/dev/null | grep '^ *[0-9]' | tr '/-' '  ' |
        awk '{for (i = 0; i < $9; i++) if (n[$7 + i]++ == 1) print $7 + i}'
    rm "$1.cmd"
}

# signed file inside $tree: note it for the report and for writing back
changed() { echo "$2 ${1#"$tree"/}" >> "$log"; }

sign_app() {
    local cert role
    cert=$(signer "$1" ${module:+any})
    role=$(role_of "$cert")
    if [ -n "$role" ]; then
        sign "$1" "$role"
        changed "$1" "$role"
    elif [[ " ${ours[*]} " != *" $cert "* ]]; then
        # Module apps with a certificate of their own get the release key, as LineageOS does it.
        if [ -n "$module" ]; then sign "$1" release; changed "$1" release; else echo "$cert ${1#"$tree"/}" >> "$kept"; fi
    fi
}

# folder image: write the changed files back. If room is short, an app gets the first signature that needs no new
# block: normal, v1+v3, v3 alone. Android 9 and later reads v3.
write_back() {
    local role f v1 grow='' options=(--v2-signing-enabled false --v3-signing-enabled true --min-sdk-version 28)
    [ "$(free_blocks "$2")" -le $((4 * $(wc -l < "$log"))) ] || grow=grow
    while read -r role f; do
        put "$2" "/$f" "$1/$f" $grow && continue
        if [[ $f = *.apk ]]; then
            debugfs -R "dump \"/$f\" $log.old" "$2" > /dev/null 2>&1
            for v1 in true false; do
                # From the old file, because apksigner keeps the padding of an earlier try.
                replace "$1/$f" "$log.old"
                sign "$1/$f" "$role" "${options[@]}" --v1-signing-enabled $v1
                if [ $v1 = true ]; then echo "v1+v3 $f"; else echo "v3 $f"; fi > "$log.last"
                put "$2" "/$f" "$1/$f" && break
            done
            cat "$log.last" >> "$log.small"
        fi
        put "$2" "/$f" "$1/$f" grow || die "no room for $f in ${2##*/}"
    done < <(grep -v '\.apk$' "$log" || true; grep '\.apk$' "$log" || true)
}

# folder image: everything in the image, dates and modes included, is as in the folder
compare() {
    e2fsck -fn "$2" > "$2.fsck" 2>&1 || { cat "$2.fsck" >&2; die "${2##*/} is damaged"; }
    extract "$2" "$1.after"
    diff -r --no-dereference "$1" "$1.after" >&2 || die "${2##*/} differs from what was signed"
    diff <(listing "$1") <(listing "$1.after") >&2 ||
        die "dates or modes changed in ${2##*/}"
}
# folder: the date of a link is lost while extracting
listing() { (cd "$1" && find . -mindepth 1 \( -type l -printf '%P %l\n' -o -printf '%P %y %m %U %G %T@\n' \) | sort); }

avb() { avbtool info_image --image "$1" | sed -n "s/^ *$2: *//p" | head -n 1; }

sign_apex() {
    local f=$1 d name img root cert
    name=${f##*/}; name=${name%.*}
    [ "$name" != $SHIM ] || return 0
    cert=$(signer "$f" any)    # every module has a key of its own, and all are replaced
    [ "$cert" != "${ours[apex]}" ] || return 0
    d=$(mktemp -d "$work/$name.XXXXXX")
    img=$d/apex_payload.img
    if [[ $f = *.capex ]]; then
        unzip -qo "$f" original_apex apex_manifest.pb -d "$d"
        mv "$d/original_apex" "$d/inner.zip"
    else
        cp "$f" "$d/inner.zip"
    fi
    unzip -qo "$d/inner.zip" apex_payload.img -d "$d"
    root=$(avb "$img" 'Root Digest')

    # The apps inside, then the hash tree and signature of the file system.
    extract "$img" "$d/tree"
    (
        tree=$d/tree log=$d/log module=1
        : > "$log"
        while read -r apk; do sign_app "$apk"; done < <(find "$tree" -name '*.apk' -type f | sort)
        [ -s "$log" ] || exit 0
        write_back "$tree" "$img"
        # Corrects the block counters after shared blocks were split.
        e2fsck -fy "$img" > "$d/fsck" 2>&1 || [ $? = 1 ] || { cat "$d/fsck" >&2; die "$name is damaged"; }
        compare "$tree" "$img"
    )
    avbtool add_hashtree_footer --image "$img" --do_not_generate_fec --key "$work/apex.pem" \
        --algorithm "$(avb "$img" Algorithm)" --hash_algorithm "$(avb "$img" 'Hash Algorithm')" \
        --salt "$(avb "$img" Salt)" --prop "apex.key:$(avbtool info_image --image "$img" | sed -n "s|^ *Prop: apex.key -> '\(.*\)'$|\1|p")"

    cp "$work/apex_pubkey" "$d/"
    touch -d @1230768000 "$d"/apex_*
    (cd "$d" && zip -qX -0 inner.zip apex_payload.img apex_pubkey)
    container "$d/inner.zip" 4096
    if [[ $f = *.capex ]]; then
        mv "$d/inner.zip" "$d/original_apex"
        # The compressed module names the root digest of the one inside.
        [ "$(grep -ac "$root" "$d/apex_manifest.pb")" = 1 ] || die "unexpected manifest in $name"
        sed -i "s/$root/$(avb "$img" 'Root Digest')/" "$d/apex_manifest.pb"
        touch -d @1230768000 "$d/apex_manifest.pb" "$d/original_apex"
        cp "$f" "$d/outer.zip"
        (cd "$d" && zip -qX -0 outer.zip apex_manifest.pb apex_pubkey && zip -qX -9 outer.zip original_apex)
        container "$d/outer.zip" 4
        replace "$f" "$d/outer.zip"
    else
        replace "$f" "$d/inner.zip"
    fi
    changed "$f" apex
    [ ! -f "$d/log" ] || sed "s|^\([a-z_]*\) |\1 ${f#"$tree"/}!/|" "$d/log" >> "$log.apex"
    [ ! -f "$d/log.small" ] || sed "s| | ${f#"$tree"/}!/|" "$d/log.small" >> "$log.small"
    chmod -R u+rwX "$d"; rm -r "$d"
}
# zip alignment: drop the old v1 signature first, so that nothing moves when apksigner adds the new one
container() {
    zip -qd "$1" 'META-INF/*' > /dev/null || true
    zipalign -f "$2" "$1" "$1.aligned"
    apksigner sign --key "$keys/apex.pk8" --cert "$keys/apex.x509.pem" --v4-signing-enabled false \
        "${keep_alignment[@]}" --out "$1" "$1.aligned" 2> "$1.log" || { cat "$1.log" >&2; die "could not sign ${1##*/}"; }
    zipalign -c "$2" "$1" > /dev/null || die "${1##*/} is not aligned"
}

# mac_permissions.xml holds the certificates as hexadecimal numbers.
sign_mac() {
    local hex role
    cp "$1" "$work/mac"
    for hex in $(mac_certs "$1"); do
        role=$(role_of "$(unhex "$hex" | sha256sum | cut -d' ' -f1)")
        [ -z "$role" ] ||
            sed -i "s/$hex/$(openssl x509 -in "$keys/$role.x509.pem" -outform DER | od -An -v -tx1 | tr -d ' \n')/" "$work/mac"
    done
    cmp -s "$work/mac" "$1" || { replace "$1" "$work/mac"; changed "$1" certificates; }
}
mac_certs() { grep -oE 'signature="[0-9a-fA-F]+"' "$1" | cut -d'"' -f2 | sort -u || true; }
unhex() { printf "$(sed 's/../\\x&/g' <<< "$1")"; }

sign_ota() {
    local d=$work/ota c role n=0
    rm -rf "$d"; mkdir "$d"
    unzip -qo "$1" -d "$d"
    while read -r c; do
        role=$(role_of "$(pem_sha "$c")")
        [ -n "$role" ] || continue
        cp "$keys/$role.x509.pem" "$c"
        touch -d @1230768000 "$c"
        n=$((n + 1))
    done < <(find "$d" -type f)
    ((n)) || return 0
    (cd "$d" && find . -type f | sed 's|^\./||' | sort | zip -qX "$d.zip" -@)
    replace "$1" "$d.zip"
    changed "$1" release
    rm "$d.zip"
}

# Signs everything in the folder $tree.
sign_tree() {
    local f
    find "$tree" -name '*.apk' -type f | sort > "$log.apps"
    each sign_app < "$log.apps"
    find "$tree" \( -name '*.apex' -o -name '*.capex' \) -type f | sort > "$log.modules"
    each sign_apex < "$log.modules"
    while read -r f; do sign_mac "$f"; done < <(find "$tree" -name '*mac_permissions.xml' -type f)
    while read -r f; do sign_ota "$f"; done < <(find "$tree" -name otacerts.zip -type f)
}

# The checks read the finished files again and do not use anything noted while signing.
check_app() {
    local cert
    cert=$(signer "$1")
    [ -z "$(role_of "$cert")" ] || die "still signed with an old key: $1"
    [ -z "$module" ] || [[ " ${ours[*]} " = *" $cert "* ]] || die "module app with a foreign key: $1"
}
check_apex() {
    local f=$1 d name apk
    name=${f##*/}; name=${name%.*}
    [ "$name" != $SHIM ] || return 0
    [ "$(signer "$f")" = "${ours[apex]}" ] || die "not signed with the apex key: $name"
    d=$(mktemp -d "$work/$name.XXXXXX")
    unzip -qo "$f" -d "$d"
    cmp "$d/apex_pubkey" "$work/apex_pubkey" || die "$name has another payload key"
    if [ -f "$d/original_apex" ]; then
        mv "$d/apex_manifest.pb" "$d/outer.pb"
        [ "$(signer "$d/original_apex")" = "${ours[apex]}" ] || die "not signed with the apex key inside: $name"
        unzip -qo "$d/original_apex" -d "$d"
        cmp "$d/apex_pubkey" "$work/apex_pubkey" || die "$name has another payload key inside"
        grep -aq "$(avb "$d/apex_payload.img" 'Root Digest')" "$d/outer.pb" || die "$name names another root digest"
    fi
    avbtool verify_image --image "$d/apex_payload.img" --key "$work/apex.pem" > "$d/avb" 2>&1 ||
        { cat "$d/avb" >&2; die "the payload of $name does not verify"; }
    extract "$d/apex_payload.img" "$d/tree"
    while read -r apk; do module=1 check_app "$apk"; done < <(find "$d/tree" -name '*.apk' -type f)
    chmod -R u+rwX "$d"; rm -r "$d"
}
check_tree() {
    local f hex
    find "$1" -name '*.apk' -type f | sort > "$work/list"
    each check_app < "$work/list"
    find "$1" \( -name '*.apex' -o -name '*.capex' \) -type f | sort > "$work/list"
    each check_apex < "$work/list"
    while read -r f; do
        for hex in $(mac_certs "$f"); do
            [ -z "$(role_of "$(unhex "$hex" | sha256sum | cut -d' ' -f1)")" ] || die "old certificate in $f"
        done
    done < <(find "$1" -name '*mac_permissions.xml' -type f)
    while read -r f; do
        rm -rf "$work/ota"; unzip -qo "$f" -d "$work/ota"
        while read -r hex; do
            [ -z "$(role_of "$(pem_sha "$hex")")" ] || die "old certificate in $f"
        done < <(find "$work/ota" -type f)
    done < <(find "$1" -name otacerts.zip -type f)
}

report() {
    sed "s|^\([^ ]*\) |signed \1 $1|" "$log" | sort
    [ ! -f "$log.apex" ] || sed "s|^\([^ ]*\) |signed \1 $1|" "$log.apex" | sort
    [ ! -f "$log.small" ] || sed "s| | $1|" "$log.small" | sort
    sed "s|^\([^ ]*\) |kept   \1 $1|" "$kept" | sort
}

module=''
: > "$work/report"
found=
for part in system system_ext product vendor odm; do
    img=$dir/$part.img tree=$work/$part log=$work/$part.log kept=$work/$part.kept
    [ -f "$img" ] || [ -d "$dir/$part" ] || continue
    [ ! -f "$img" ] || [ ! -d "$dir/$part" ] || die "both $part.img and a folder $part"
    found=1
    : > "$log"; : > "$kept"
    echo "Signing $part"
    if [ -f "$img" ]; then
        extract "$img" "$tree"
        sign_tree
        write_back "$tree" "$img"
        compare "$tree" "$img"
        echo "Checking $part"
        check_tree "$tree.after"
        chmod -R u+rwX "$tree" "$tree.after"; rm -r "$tree" "$tree.after"
    else
        tree=$dir/$part
        sign_tree
        echo "Checking $part"
        check_tree "$tree"
    fi
    report "$part/" >> "$work/report"
done
[ -n "$found" ] || die "no partitions in $dir"
mv "$work/report" "$dir/signed.txt"
awk '{n[$1 == "signed" ? $2 : $1]++} END {for (r in n) print n[r], r}' "$dir/signed.txt" | sort -k2
