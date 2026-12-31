#!/bin/bash
# Runs two steps of rom/build.sh on small images: the December files and the apps. Needs e2fsprogs. No root.
# shellcheck disable=SC2034 # the steps of build.sh use these variables
set -euo pipefail
here=$(cd "$(dirname "$0")/.." && pwd)
t=$(mktemp -d); trap 'rm -rf "$t"' EXIT
fail() { echo "failed: $*" >&2; exit 1; }
die() { echo "error: $*" >&2; exit 1; }
export LC_ALL=C E2FSPROGS_FAKE_TIME=1230768000
EPOCH=1230768000
. "$here/ext4.sh"
part() { sed -n "/$1/,/$2/p" "$here/build.sh"; }
eval "$(part '^sha() ' '$' | head -n 1)"
eval "$(part '^# image commands\.\.\.' '^echo "Unpacking"' | grep -v '^echo "Unpacking"')"
cd "$t"
mkdir -p t in dec0/files/system/{app/A,etc/security/cacerts} tree/system/{app/A,app/B,etc/security/cacerts}
echo old > tree/system/app/A/A.apk; echo old > tree/system/app/B/B.apk; echo old > tree/system/etc/security/cacerts/old.0
echo new > dec0/files/system/app/A/A.apk; echo new > dec0/files/system/etc/security/cacerts/new.0
(cd dec0/files && find . -type f | sed 's|^\./||' | sort | xargs sha256sum) > dec0/changed.txt
echo system/etc/security/cacerts/old.0 > dec0/remove.txt
find tree -exec touch -d @$EPOCH {} +
truncate -s 8M system.img product.img
mke2fs -q -t ext4 -d tree system.img
mke2fs -q -t ext4 product.img
mtime() { debugfs -R "stat $2" "$1" 2>/dev/null | sed -n 's/^ *mtime: 0x\([0-9a-f]*\).*/\1/p'; }
set_up() { edit "$1" "mkdir $2" "$(meta system_file "$2" 040755)"; }
# Labels and owner as in the ROM.
edit system.img "$(meta system_file /system/app/A/A.apk 0100644)" "$(meta system_file /system/app/A 040755)" "$(meta system_file /system/app/B 040755)"
set_up product.img /app
set_up product.img /overlay

begin=$(date +%s)
eval "$(sed -n '/^now=/p' "$here/build.sh")"
december=$t/dec0
eval "$(part '^if \[ -n "\$december" \]; then$' '^fi$' | awk '/^if/ {n++} n == 2')"
[ "$(debugfs -R 'cat /system/app/A/A.apk' system.img 2>/dev/null)" = new ] || fail "the December app is not there"
((0x$(mtime system.img /system/app/A) >= begin)) || fail "Android would keep the old manifest of a December app"
((0x$(mtime system.img /system/app/B) == EPOCH)) || fail "another folder changed"
grep -qx "removed  /system/system/etc/security/cacerts/old.0" changed.txt || fail "changed.txt names the removed certificate differently from the others"

apps=$t/apps launcher_overlay=$t/launcher.apk
mkdir -p apps/New/lib/arm64; echo app > apps/New/New.apk; echo lib > apps/New/lib/arm64/libx.so; echo o > launcher.apk
eval "$(part '^if \[ -n "\$apps" \]; then$' '^fi$' | awk '/^if/ {n++} n == 2')"
((0x$(mtime product.img /app/New) >= begin)) || fail "Android would keep the old manifest of a bundled app"
for i in system product; do e2fsck -fn $i.img > /dev/null 2>&1 || fail "$i.img is damaged"; done
echo ok
