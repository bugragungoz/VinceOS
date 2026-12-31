#!/bin/bash
# Collects the December 2026 security patches for the 19 August ROM. Writes files, does not flash.
# Usage: rom/december.sh ROM.zip AUGUST.zip DECEMBER.zip [PHONE.zip] OUT_DIR
#   AUGUST    lineage-23.2-20260818-nightly-Mi8937-signed.zip
#   DECEMBER  lineage-23.2-20261223-nightly-gta4xl-signed.zip
#   PHONE     lineage-23.2-20261223-nightly-violet-signed.zip, because gta4xl is a tablet and says so
# Needs: e2fsprogs erofs-utils brotli unzip binutils qemu-user-static, about 20 GB free.
set -euo pipefail
export LC_ALL=C

ROM_SHA=${ROM_SHA:-55856f4a47d82e3f59fba5f1d15cac65ee1c3b2a48a45cfe1c5e8f8776f58e72}
AUGUST_SHA=37a894e0e346ddc22e24a94d794a9384b9f18ea6a6daba4bd073973fe2f2236b
DECEMBER_SHA=${DECEMBER_SHA:-2fba2eebf95ce02646877bf5489a4ee886efa7fb0f88709456046a8c0c1b0a49}
PHONE_SHA=${PHONE_SHA:-27c48695a7bc85b0efb7979d3e8e9849a998f892d3a71bc8a5d6d263f32a0dc2}

die() { echo "error: $*" >&2; exit 1; }
. "$(dirname "$0")/ext4.sh"
[ $# = 4 ] || [ $# = 5 ] || { sed -n '2,7s/^# //p' "$0"; exit 2; }
for t in debugfs fsck.erofs brotli unzip strings qemu-aarch64-static; do
    command -v $t >/dev/null || die "$t is not installed"
done
mkdir -p "${!#}"; out=$(realpath "${!#}")
[ ! -e "$out/files" ] || die "$out/files already exists"

echo "Checking inputs"
rom=$(realpath "$1") august=$(realpath "$2") december=$(realpath "$3") phone_zip=
[ $# = 4 ] || phone_zip=$(realpath "$4")
check_sha() { [ "$(sha256sum < "$1")" = "$2  -" ] || die "$1 is not the expected file"; }
check_sha "$rom" "$ROM_SHA"
check_sha "$august" "$AUGUST_SHA"
check_sha "$december" "$DECEMBER_SHA"
[ -z "$phone_zip" ] || check_sha "$phone_zip" "$PHONE_SHA"

work=$(mktemp -d "$out/work.XXXXXX")
trap 'wait; rm -rf "${work:?}"' EXIT
cd "$work"

# image folder: extract ext4 or EROFS
extract() {
    mkdir -p "$2"
    if [ "$(od -An -tx4 -j1024 -N4 "$1" | tr -d ' ')" = e0f5e1e2 ]; then
        fsck.erofs --extract="$2" --overwrite --no-preserve "$1" > /dev/null
    else
        rdump "$1" "$2"
    fi
    [ -n "$(ls "$2")" ] || die "could not extract $1"
}

# zip folder partition
unpack() {
    local op ranges r i d=$2/$3
    mkdir -p "$d"
    unzip -p "$1" "$3.new.dat.br" | brotli -d > "$d.dat"
    while read -r op ranges; do
        IFS=, read -ra r <<< "$ranges"
        [ "$op" = new ] || continue
        for ((i = 1; i < ${#r[@]}; i += 2)); do
            dd of="$d.img" bs=4096 seek="${r[i]}" count=$((r[i+1] - r[i])) iflag=fullblock conv=notrunc status=none <&3
        done
    done < <(unzip -p "$1" "$3.transfer.list" | tail -n +5) 3< "$d.dat"
    rm "${d:?}.dat"
    # The end of the partition can be empty and is then missing here.
    truncate -s "$(unzip -p "$1" dynamic_partitions_op_list | awk -v p="$3" '$1 == "resize" && $2 == p {print $3}')" "$d.img"
    extract "$d.img" "$d"
    rm "${d:?}.img"
}

# file folder: the content of an APEX
unapex() {
    mkdir -p "$2.tmp"
    case $1 in
        *.capex)
            unzip -qo "$1" original_apex -d "$2.tmp"
            unzip -qo "$2.tmp/original_apex" apex_payload.img -d "$2.tmp" ;;
        *) unzip -qo "$1" apex_payload.img -d "$2.tmp" ;;
    esac
    extract "$2.tmp/apex_payload.img" "$2"
    rm -r "${2:?}.tmp"
}

# folder zip
partitions() {
    local p
    for p in system system_ext product; do unpack "$2" "$1" $p; done
    mv "$1/system" "$1/root"
    mv "$1/root/system" "$1/system"
    [ -d "$1/system/framework" ] && [ -d "$1/system_ext/etc" ] && [ -d "$1/product/etc" ] || die "$1 is incomplete"
}
# folder zip: with the content of the APEX modules
tree() {
    local f n
    partitions "$1" "$2"
    for f in "$1"/{system,system_ext,product}/apex/*apex; do
        [ -f "$f" ] || continue
        n=${f##*/}; unapex "$f" "$1/apex/${n%.*}"
    done
}

echo "Unpacking"
tree rom "$rom" & job1=$!
tree august "$august" & job2=$!
tree december "$december" & job3=$!
if [ -n "$phone_zip" ]; then partitions phone "$phone_zip"; fi
wait $job1; wait $job2; wait $job3

# APK or JAR: entries without signature, pictures and resource table. Those depend on the device.
entries() {
    unzip -v "$1" | awk '$7 ~ /^[0-9a-f]+$/ && length($7) == 8 {print $7, $8}' |
        grep -vE ' META-INF/| resources\.arsc$|\.(png|webp|jpg)$' | sort || true
}
# folder: hashes of an extracted APEX
content() {
    local f
    (cd "$1" && find . -type f ! -name 'apex_*' ! -path './lost+found/*' | sort | while read -r f; do
        case $f in
            *.apk) echo "$f $(entries "$f" | sha256sum)" ;;
            *) echo "$f $(sha256sum < "$f")" ;;
        esac
    done)
}
# folder folder file
same() {
    local n=${3##*/}
    ! cmp -s "$1/$3" "$2/$3" || return 0
    case $3 in
        *.apk|*.jar) [ "$(entries "$1/$3")" = "$(entries "$2/$3")" ] ;;
        *apex)
            # Two missing folders would look equal.
            [ -d "$1/apex/${n%.*}" ] && [ -d "$2/apex/${n%.*}" ] || die "$3 was not unpacked"
            [ "$(content "$1/apex/${n%.*}")" = "$(content "$2/apex/${n%.*}")" ] ;;
        *) return 1 ;;
    esac
}

# Stays ours: device settings, SELinux, init, what the phone already replaces, and programs whose source did
# not change but which are built with settings of the device: libui, vold and what belongs to it. Compiled
# code is rebuilt below.
KEEP='\.(odex|vdex|art|oat|prop|png|gz|pb|sha256)$|/selinux/|/vintf/|/build[-_]|/bootanimation\.zip$|/fs_config|^system/system_dlkm/|^system/bin/(abb|gsid|init|vold)$|/(libfs_mgr|libfs_mgr_binder|libsnapshot|libui)\.so$|/overlay/|/(webview|Dialer|CarrierConfig|framework-res)\.apk$'

echo "Comparing"
mkdir files
: > review.txt; : > remove.txt; : > taken.txt; : > compiled.txt; : > stale.txt
(cd december && find system system_ext product -type f) | sort | grep -vE "$KEEP" > december.txt
while read -r f; do
    if [ -f "august/$f" ]; then
        ! same august december "$f" || continue
        [ -f "rom/$f" ] || { echo "not in the ROM: $f" >> review.txt; continue; }
        same august rom "$f" || echo "the ROM has another version: $f" >> review.txt
    else
        [[ $f = system/etc/security/cacerts/* ]] || continue
    fi
    mkdir -p "files/${f%/*}"
    cp "december/$f" "files/$f"
    echo "$f" >> taken.txt
done < december.txt
for f in rom/system/etc/security/cacerts/*; do
    [ -f "december/${f#rom/}" ] || echo "${f#rom/}" >> remove.txt
done
for f in framework services telephony-common org.lineageos.platform; do
    grep -qx "system/framework/$f.jar" taken.txt || die "$f.jar was not collected"
done

# Texts for a phone instead of a tablet. The phone build is made for a newer processor, so an app is
# taken from it only if everything but pictures and resource table equals the December file.
: > phone.txt
if [ -n "$phone_zip" ]; then
    while read -r f; do
        [[ $f = *.apk ]] || continue
        if [ ! -f "phone/$f" ] || [ "$(entries "phone/$f")" != "$(entries "december/$f")" ]; then
            echo "not the same code in the phone build: $f" >> review.txt
        elif ! cmp -s "phone/$f" "december/$f"; then
            cp "phone/$f" "files/$f"
            echo "$f" >> phone.txt
        fi
    done < taken.txt
fi

echo "Building the boot image for this phone"
root=$work/merged
mkdir -p "$root"/{dev/socket,data/dalvik-cache,linkerconfig,out/arm64,out/arm}
touch "$root/dev/null"
cp -al rom/system rom/system_ext rom/product rom/apex "$root/"
cp "$(command -v qemu-aarch64-static)" "$root/qemu"
while read -r f; do
    cp --remove-destination "files/$f" "$root/$f"
    [[ $f = *apex ]] || continue
    n=${f##*/}; n=${n%.*}
    rm -r "${root:?}/apex/${n:?}"
    cp -al "december/apex/$n" "$root/apex/$n"
done < taken.txt

art=/apex/com.android.art
fw=system/framework
# The class paths come from the ROM's own compiled files.
primary=$(strings -n 200 rom/$fw/arm64/boot.oat | grep -m1 "^$art/javalib/core-oj" || true)
all=$(strings -n 1000 rom/$fw/oat/arm64/services.odex | grep -m1 "^$art/javalib/core-oj" || true)
[ -n "$primary" ] && [[ $all = "$primary:"* ]] || die "unexpected boot class path"
libs=$(printf '/apex/com.android.%s:' art/lib64 i18n/lib64 runtime/lib64/bionic conscrypt/lib64 os.statsd/lib64 tethering/lib64)/system/lib64
enter=(chroot); [ "$(id -u)" = 0 ] || enter=(unshare -r chroot)
phone() {
    "${enter[@]}" "$root" /qemu -cpu cortex-a53 -E LD_LIBRARY_PATH="$libs" -E ANDROID_ROOT=/system \
        -E ANDROID_ART_ROOT=$art -E ANDROID_I18N_ROOT=/apex/com.android.i18n -E ANDROID_DATA=/data \
        -E ANDROID_TZDATA_ROOT=/apex/com.android.tzdata -E BOOTCLASSPATH="$all" -E DEX2OATBOOTCLASSPATH="$primary" \
        "$linker" "$@" < /dev/null
}
linker=/apex/com.android.runtime/bin/linker64

# class path, files to compile, options...
compile() {
    local jar jars a=()
    IFS=: read -ra jars <<< "$2"
    for jar in "${jars[@]}"; do a+=("--dex-file=$jar" "--dex-location=$jar"); done
    phone $art/bin/dex2oat64 "${a[@]}" "${@:3}" --force-determinism --instruction-set-variant=cortex-a53 \
        --instruction-set-features=default --android-root=/system -j2 --runtime-arg -Xgc:CMC \
        --runtime-arg -Xms64m --runtime-arg -Xmx1g --runtime-arg "-Xbootclasspath:$1" \
        --runtime-arg "-Xbootclasspath-locations:$1" 2>> dex2oat.txt ||
        { cat dex2oat.txt; die "dex2oat failed for $2"; }
}
speed=(--compiler-filter=speed-profile --profile-file=/system/etc/boot-image.prof)
primary() {
    compile "$primary" "$primary" --image="/out/$1/boot.art" --oat-file="/out/$1/boot.oat" \
        --base=0x70000000 --instruction-set="$1" "${speed[@]}"
}
extension() {
    compile "$all" "${all#"$primary":}" --boot-image=/out/boot.art --image="/out/$1/boot.art" \
        --oat-file="/out/$1/boot.oat" --single-image --instruction-set="$1" "${speed[@]}"
}
for step in primary extension; do
    $step arm64 & job1=$!
    $step arm & job2=$!
    wait $job1; wait $job2
done
mkdir -p files/$fw/{arm64,arm}
for a in arm64 arm; do
    diff <(ls rom/$fw/$a) <(ls "$root/out/$a") || die "the $a boot image has other files than the ROM"
    for f in "$root/out/$a"/*; do
        n=${f##*/}
        if [ "${n##*.}" = vdex ]; then
            # shared by both architectures through a link
            cmp "$f" "$root/out/arm64/$n" || die "$n differs between 32 and 64 bit"
            cp "$f" files/$fw/
            cp --remove-destination "$f" "$root/$fw/$n"
        else
            cp "$f" files/$fw/$a/
            cp --remove-destination "$f" "$root/$fw/$a/$n"
        fi
    done
done
images=/$fw/boot.art:/$fw/boot-framework-adservices.art
[ -f "$root/$fw/arm64/boot-framework-adservices.art" ] || die "the boot image extension is missing"

echo "Compiling apps and libraries"
(cd rom && find system system_ext product -name '*.odex') | sort > odex.txt
# file: sets arch and src
source_of() {
    local d=${1%/oat/*} n=${1##*/}
    arch=${1%/*}; arch=${arch##*/}
    src=$d/${n%.odex}.jar
    [ -f "$root/$src" ] || src=$d/${n%.odex}.apk
    [ -f "$root/$src" ]
}
key() { strings -n 4 "$1" | grep -A1 -m1 "^$2\$" | tail -n 1 || true; }
# function: run it for every line of odex.txt, a few at a time
each() {
    local f running=0
    while read -r f; do
        if ((running == ($(nproc) + 1) / 2)); then wait -n || exit 1; running=$((running - 1)); fi
        "$1" "$f" & running=$((running + 1))
    done < odex.txt
    while ((running)); do wait -n || exit 1; running=$((running - 1)); done
}
compile_app() {
    local f=$1 filter options
    source_of "$f" || return 0
    # "verify" files hold no machine code and stay valid as long as their APK or JAR does.
    filter=$(key "rom/$f" compiler-filter)
    [ "$filter" != verify ] || [ -f "files/$src" ] || return 0
    options=(--compiler-filter="$filter")
    [ ! -f "$root/$src.prof" ] || options+=(--profile-file="/$src.prof")
    mkdir -p "files/${f%/*}" "$root/out/${f%/*}"
    compile "$all" "/$src" --boot-image="$images" --oat-file="/out/$f" --instruction-set="$arch" \
        --class-loader-context="$(key "rom/$f" classpath | sed 's/\*[0-9]*//g')" "${options[@]}"
    cp "$root/out/${f%.odex}".{odex,vdex} "files/${f%/*}/"
    cp --remove-destination "$root/out/${f%.odex}".{odex,vdex} "$root/${f%/*}/"
    echo "$f" >> compiled.txt
}
check_app() {
    source_of "$1" || return 0
    phone $art/bin/dexoptanalyzer --dex-file="/$src" --isa="$arch" --image="$images" --android-data=/data \
        --compiler-filter="$(key "$root/$1" compiler-filter)" --runtime-arg -Xgc:CMC \
        --runtime-arg "-Xbootclasspath:$all" --runtime-arg "-Xbootclasspath-locations:$all" > /dev/null 2>&1 ||
        echo "$? $1" >> stale.txt
}
each compile_app

echo "Checking"
each check_app
[ ! -s stale.txt ] || { cat stale.txt; die "Android would not accept the compiled code above"; }
libs=/system/lib64/bootstrap:/system/lib64 linker=/system/bin/bootstrap/linker64
phone --list /system/bin/init > /dev/null || die "init does not find its libraries"
[ "$(phone /system/bin/toybox uname -m)" = aarch64 ] || die "toybox does not run"

(cd files && find . -type f | sed 's|^\./||' | sort | xargs -d '\n' sha256sum) > "$out/changed.txt"
mv files review.txt remove.txt phone.txt "$out/"
echo "$(wc -l < taken.txt) files from December, $(wc -l < "$out/phone.txt") of them from the phone build, $(wc -l < compiled.txt) compiled files,"
echo "$(wc -l < "$out/remove.txt") certificates to remove, $(wc -l < "$out/review.txt") lines to read in review.txt"
