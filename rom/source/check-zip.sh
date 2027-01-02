#!/usr/bin/env bash
# Checks a flashable zip before the phone is wiped for it. Only reads.
# Usage: rom/source/check-zip.sh ROM.zip RELEASE_CERT.x509.pem
set -uo pipefail

[ $# = 2 ] || { sed -n '3s/^# //p' "$0"; exit 2; }
for t in unzip openssl gzip od; do command -v $t > /dev/null || { echo "error: $t is missing" >&2; exit 1; }; done
for f; do [ -s "$f" ] || { echo "error: no such file: $f" >&2; exit 1; }; done
zip=$1 cert=$2 bad=0
work=$(mktemp -d)
trap 'rm -rf "${work:?}"' EXIT
ok() { echo "ok    $*"; }
no() { echo "WRONG $*"; bad=$((bad + 1)); }
is() { if "${@:2}"; then ok "$1"; else no "$1"; fi; }
get() { unzip -p "$zip" "$1" 2> /dev/null; }

is "the zip is whole" unzip -tqq "$zip"
unzip -Z1 "$zip" > "$work/names"
get META-INF/com/google/android/updater-script > "$work/script"
get META-INF/com/android/metadata > "$work/metadata"
get dynamic_partitions_op_list > "$work/list"
get boot.img > "$work/boot"

for p in system system_ext product vendor; do
    is "$p is in it and gets flashed" eval "[ \$(grep -cxE '${p}[.](new[.]dat[.]br|transfer[.]list|patch[.]dat)' '$work/names') = 3 ] && grep -q 'block_image_update(map_partition(\"$p\")' '$work/script'"
done

# What the script writes. recovery.img may lie in the zip: the system update settings use it, the script does not.
written=$(grep -oE '/dev/[A-Za-z0-9_./-]+' "$work/script" | sort -u | tr '\n' ' ')
is "writes only boot and the partitions in super (named: $written)" [ "$written" = "/dev/block/by-name/boot " ]
others=$(grep -oE 'map_partition\("[^"]*"' "$work/script" | cut -d '"' -f 2 | sort -u | grep -vxE 'system|system_ext|product|vendor|odm')
is "no other partition${others:+: $others}" [ -z "$others" ]
programs=$(grep -oE 'run_program\("[^"]*"' "$work/script" | cut -d '"' -f 2 | sort -u | grep -vx /tmp/install/bin/backuptool.sh)
is "starts no unknown program${programs:+: $programs}" [ -z "$programs" ]
is "only for vince" eval "grep -q 'assert(getprop' '$work/script' && grep -q 'ro.product.device\") == \"vince\"' '$work/script' && grep -qx 'pre-device=vince' '$work/metadata'"
others=$(grep -oE 'getprop\("ro\.(product\.device|build\.product)"\) == "[^"]*"' "$work/script" | cut -d '"' -f 4 | sort -u | grep -vx vince | tr '\n' ' ')
is "refuses other phones${others:+, but takes $others}" [ -z "$others" ]

# device/xiaomi/vince: 512 MB of cust and 3 GB of system, less 4 MB
sum=$(awk '$1 == "resize" { s += $3 } END { printf "%d", s }' "$work/list")
is "fits into super: $((sum / 1000000)) of 3753 MB" eval "[ $sum -gt 1000000000 ] && [ $sum -le 3753902080 ]"
size=$(stat -c %s "$work/boot")
is "boot.img fits: $((size / 1000000)) of 67 MB" eval "[ $size -gt 1000000 ] && [ $size -le 67108864 ]"
is "boot.img is an Android boot image" [ "$(head -c 8 "$work/boot")" = 'ANDROID!' ]

ramdisk=$(od -An -tu4 -j 16 -N 4 "$work/boot" | tr -d ' ')
is "boot.img has a ramdisk: $((${ramdisk:-0} / 1000)) kB" [ "${ramdisk:-0}" -gt 100000 ]

# The kernel is the first gzip stream in the image.
at=$(LC_ALL=C grep -abo -m 1 $'\x1f\x8b\x08' "$work/boot" | head -1 | cut -d : -f 1)
kernel=$(tail -c "+$((${at:-0} + 1))" "$work/boot" | gzip -dc 2> /dev/null | LC_ALL=C grep -a -o -m 1 'Linux version [0-9][^ ]*' | head -1)
want=$(sed -n 's/^CONFIG_LOCALVERSION="\(.*\)"/\1/p' "$(dirname "$0")/../../kernel/vince.config")
is "the kernel is ours: ${kernel:-none found}" [ -n "$kernel" -a "${kernel%"$want"}" != "$kernel" ]

# Keymaster compares both dates with those of the keys. The boot image has year and month in 11 bits.
n=$(od -An -tu4 -j 44 -N 4 "$work/boot" | tr -d ' ')
boot=$(printf '%d-%02d' $((((${n:-0} >> 4) & 127) + 2000)) $((${n:-0} & 15)))
patch=$(sed -n 's/^post-security-patch-level=//p' "$work/metadata")
is "one patch date: system ${patch:-none}, boot $boot" [ -n "$patch" -a "${patch%-*}" = "$boot" ]
later() { [[ $1 > $2 ]]; }
is "not older than the files on the phone (2026-12)" later "$patch" 2026-12

signer=$(get META-INF/com/android/otacert | openssl x509 -noout -fingerprint -sha256 2> /dev/null)
is "has your certificate" [ -n "$signer" -a "$signer" = "$(openssl x509 -in "$cert" -noout -fingerprint -sha256 2> /dev/null)" ]
is "and not a public one" eval "! openssl x509 -in '$cert' -noout -subject | grep -qi android@android.com"

[ $bad = 0 ] && echo "all good" || { echo "$bad wrong. Do not wipe the phone for this zip."; exit 1; }
