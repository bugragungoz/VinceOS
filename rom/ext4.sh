# shellcheck shell=bash
# Functions of build.sh, december.sh and sign.sh for ext4 images. Needs die().

# image folder: debugfs always exits 0, so any message is an error, a full disk for example. Only root can set owners.
rdump() {
    local err
    err=$(debugfs -R "rdump / \"$2\"" "$1" 2>&1 | grep -vE '^debugfs [0-9]|while changing ownership of ' || true)
    [ -z "$err" ] || die "could not extract $1: $err"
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
    debugfs -R "dump \"$path\" \"$t/old\"" "$img" > /dev/null 2>&1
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
    # Not "grep -q": it ends early, and with pipefail a long list would then pass.
    [ "$(extents "$img" "$path" | grep -c Uninit)" = 0 ] || die "unwritten blocks in $path"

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
    debugfs -R "dump \"$path\" \"$t/back\"" "$img" > /dev/null 2>&1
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
