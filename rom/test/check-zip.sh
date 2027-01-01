#!/usr/bin/env bash
# Test for rom/source/check-zip.sh: a good small zip passes, and each fault is found by the right line.
set -euo pipefail

die() { echo "FAILED: $*" >&2; exit 1; }
here=$(cd "$(dirname "$0")" && pwd)
check=$here/../source/check-zip.sh
work=$(mktemp -d)
trap 'rm -rf "${work:?}"' EXIT
cd "$work"
local=$(sed -n 's/^CONFIG_LOCALVERSION="\(.*\)"/\1/p' "$here/../../kernel/vince.config")
cert() { MSYS_NO_PATHCONV=1 openssl req -x509 -newkey rsa:2048 -nodes -keyout /dev/null -out "$1" -days 9 -subj "/CN=$2" 2> /dev/null; }
cert mine.pem mine
cert other.pem other
cert public.pem android@android.com

# year, month, kernel version, size of the ramdisk
boot() {
    local v=$(((($1 - 2000) << 4) | $2))
    { printf 'ANDROID!'; head -c 8 /dev/zero; printf '\0\0%b\0' "\\x$(printf %02x "${4:-16}")"; head -c 24 /dev/zero; printf "\\x$(printf %02x $((v & 255)))\\x$(printf %02x $((v >> 8)))\\0\\0"; head -c 2000 /dev/zero
      echo "Linux version $3 (vince@local)" | gzip; head -c 1100000 /dev/zero; } > good/boot.img
}
fresh() {
    rm -rf good good.zip
    mkdir -p good/META-INF/com/google/android good/META-INF/com/android
    for p in system system_ext product vendor odm; do
        echo "$p" > "good/$p.new.dat.br"
        echo 4 > "good/$p.transfer.list"
        : > "good/$p.patch.dat"
        echo "block_image_update(map_partition(\"$p\"), package_extract_file(\"$p.transfer.list\"), \"$p.new.dat.br\", \"$p.patch.dat\");"
        echo "resize $p 600000000" >> good/dynamic_partitions_op_list
    done > good/script
    { echo 'assert(getprop("ro.product.device") == "vince" || abort("no"));'
      echo 'run_program("/tmp/install/bin/backuptool.sh", "backup", map_partition("system"), "ext4");'
      cat good/script
      echo 'package_extract_file("boot.img", "/dev/block/by-name/boot");'; } > good/META-INF/com/google/android/updater-script
    rm good/script
    printf 'post-security-patch-level=2026-12-01\npre-device=vince\n' > good/META-INF/com/android/metadata
    cp mine.pem good/META-INF/com/android/otacert
    boot 2026 12 "4.19.325$local"
    echo old > good/recovery.img
}
script=good/META-INF/com/google/android/updater-script
run() { (cd good && zip -q -r ../good.zip .); bash "$check" good.zip "${1:-mine.pem}"; }
# text of the line that must be wrong, and only that one
finds() {
    local r
    r=$(run "${2:-}" || true)
    [ "$(grep -c '^WRONG' <<< "$r")" = 1 ] && grep -q "^WRONG $1" <<< "$r" || die "$1: $r"
    fresh
}

fresh
r=$(run) || die "a good zip: $r"
grep -qx "all good" <<< "$r" || die "$r"
fresh
echo 'package_extract_file("recovery.img", "/dev/block/by-name/recovery");' >> $script; finds "writes only boot"
echo 'block_image_update(map_partition("modem"), 1);' >> $script; finds "no other partition"
echo 'run_program("/tmp/install/bin/other.sh");' >> $script; finds "starts no unknown program"
sed -i '/assert(getprop/d' $script; finds "only for vince"
sed -i 's/assert(/assert(getprop("ro.product.device") == "mido" || /' $script; finds "refuses other phones, but takes mido"
sed -i '/map_partition("vendor")/d' $script; finds "vendor is in it"
rm good/product.new.dat.br; finds "product is in it"
rm good/system.transfer.list; finds "system is in it"
boot 2026 12 "4.19.325$local" 0; finds "boot.img has a ramdisk"
echo 'resize more 900000000' >> good/dynamic_partitions_op_list; finds "fits into super"
head -c 67200000 /dev/zero >> good/boot.img; finds "boot.img fits"
boot 2026 12 4.19.325-perf-other; finds "the kernel is ours"
boot 2026 8 "4.19.325$local"; finds "one patch date"
boot 2026 8 "4.19.325$local"; sed -i 's/2026-12-01/2026-08-01/' good/META-INF/com/android/metadata; finds "not older"
cp other.pem good/META-INF/com/android/otacert; finds "has your certificate"
cp public.pem good/META-INF/com/android/otacert; finds "and not a public one" public.pem
run > /dev/null
head -c $(($(stat -c %s good.zip) / 2)) good.zip > cut.zip
if bash "$check" cut.zip mine.pem > /dev/null 2>&1; then die "a cut zip passed"; fi
echo "the check of the finished zip finds 17 faults"
