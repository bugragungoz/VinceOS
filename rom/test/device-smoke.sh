#!/bin/bash
# Compares the started phone with what this repository puts on it. Only reads; does nothing without a phone.
# Usage: rom/test/device-smoke.sh
set -euo pipefail
export MSYS_NO_PATHCONV=1
cd "$(dirname "$0")/../.."

command -v adb > /dev/null && [ "$(adb get-state 2>/dev/null)" = device ] || { echo "skipped: no phone with USB debugging"; exit 0; }

failed=0
ok() { echo "ok    $*"; }
bad() { echo "WRONG $*"; failed=1; }
phone() { adb shell "$1" < /dev/null | tr -d '\r'; }
# command on the phone: its answer. No answer means that nothing was checked.
asked() {
    local out
    out=$(phone "$1") || true
    [ -n "$out" ] || { echo "error: no answer from the phone to: ${1:0:60}" >&2; exit 1; }
    echo "$out"
}
# name, value on the phone, expected value
same() { if [ "$2" = "$3" ]; then ok "$1: $2"; else bad "$1: '$2' instead of '$3'"; fi; }

[ "$(phone 'getprop sys.boot_completed')" = 1 ] || { echo "error: the phone is still starting" >&2; exit 1; }
echo "kernel $(phone 'uname -r'), security patch $(phone 'getprop ro.build.version.security_patch')"

same SELinux "$(phone getenforce)" Enforcing
while read -r prop value; do
    same "$prop" "$(phone "getprop $prop")" "$value"
done <<'LIST'
ro.product.device vince
ro.crypto.state encrypted
ro.crypto.type file
ro.debuggable 0
ro.adb.secure 1
ro.build.type user
ro.build.tags release-keys
LIST
if [ -n "$(phone 'pidof shizuku_server')" ]; then ok "Shizuku runs"; else bad "Shizuku does not run"; fi
if [ "$(phone 'sed -n "s/^SwapTotal: *\([0-9]*\).*/\1/p" /proc/meminfo')" -gt 1000000 ]; then ok "zram is on"; else bad "zram is off"; fi
same "cores for background apps" "$(phone 'cat /dev/cpuset/background/cpus')" 0-3
same "cores for the compiler" "$(phone 'getprop dalvik.vm.dex2oat-cpu-set')" 0,1,2,3
webview=$(phone 'dumpsys webviewupdate' | sed -n 's/.*Current WebView package.*(com\.android\.webview, \(.*\)).*/\1/p')
if [ -n "$webview" ]; then ok "WebView $webview"; else bad "WebView is not the one of the ROM"; fi

# Overlays
want=$(
    sed -n 's/^\([a-z]*\)[, ].*/vince.material.\1/p' vendor/material-overlays/list
    printf '%s\n' vince.launcher.hide vince.wallpaper vince.wifi.mac
    for f in translations/*.xml; do f=${f##*/}; echo "${f%.xml}.turkish"; done
)
on=$(phone 'cmd overlay list' | sed -n 's/^\[x\] *//p')
missing=$(grep -vxFf <(echo "$on") <<< "$want" || true)
if [ -z "$missing" ]; then ok "$(wc -l <<< "$want") overlays are on"; else bad "overlays that are off or missing:" $missing; fi

# Apps: the files of the phone are the ones of apps.sh
while read -r name sum _; do
    same "$name" "$(phone "sha256sum /product/app/$name/$name.apk" | cut -d' ' -f1)" "$sum"
done < <(sed -n "/^list='/,/^'/p" rom/apps.sh | grep '^[A-Z]')
for name in Shizuqu MaterialFiles VLC; do
    if [ -n "$(phone "ls /product/app/$name/lib/arm64/*.so 2>/dev/null")" ]; then ok "$name has its libraries"; else bad "$name has no libraries"; fi
done
package=$(asked 'dumpsys package vince.hub')
if grep -q 'privateFlags=.* PRIVILEGED ' <<< "$package"; then ok "Vince is a privileged app"; else bad "Vince is not a privileged app"; fi

# A compressed animation does not play.
animation=$(asked 'unzip -v /product/media/bootanimation.zip')
packed=$(grep -c ' Defl' <<< "$animation" || true)
same "compressed pictures in the start animation" "$packed" 0

# System files: the same command as in the app. The signature is checked by Vince.
same "size of the list's signature" "$(phone 'stat -c %s /product/etc/vince/system.sig')" 512
read_files=$(sed -n '/READ = """/,/""";/p' app/src/main/java/vince/hub/FileCheck.java | sed '1d;$d')
list=$(asked 'cat /product/etc/vince/system.sum')
files=$(asked "$read_files")
changed=$(diff <(echo "$list") <(echo "$files") | grep '^[<>]' || true)
if [ -z "$changed" ]; then ok "system files are as in the list"; else bad "system files differ from the list:"; echo "$changed" | head -n 20; fi

# Refused accesses: installed apps and the shell are meant to be refused, the rest below is known and harmless.
known='^([a-z_]+ diag_device|system_suspend sysfs|(kernel kernel|hal_bluetooth_qti hal_bluetooth_qti) qipcrtr_socket|hal_gnss_qti vendor_pd_locater_dbg_prop|mm-qcamerad (property_socket|default_prop)|qti_init_shell sysfs_leds|vendor_init (default_prop|vendor_mwqem_prop|media_rw_data_file)|hal_fingerprint_default (system_prop|vendor_system_prop)|wcnss_service (vendor_default_prop|wifi_data_file|system_prop)|hal_wifi_default persist_vendor_debug_wifi_prop|system_app hal_imsrcsd_hwservice|qti_init_shell qti_init_shell capability|dex2oat system_data_file dir|artd app_data_file lnk_file) '
log=$(asked 'logcat -d -b all')
refused=$(sed -nE 's/.*avc: +denied +(\{.*\}) .*scontext=u:r:([^:]+):.*tcontext=u:object_r:([^:]+):.* tclass=([^ ]+).*/\2 \3 \4 \1/p; s/.*avc: +denied +(\{.*\}) .*scontext=u:r:([^:]+):.*tcontext=u:r:([^:]+):.* tclass=([^ ]+).*/\2 \3 \4 \1/p' <<< "$log" |
    sort | uniq -c | sed 's/^ *[0-9]* //' | grep -vE '^(shell|(untrusted|isolated|ephemeral|gmscore|mediaprovider)_app[0-9_]*) ' | grep -vE "$known" || true)
if [ -z "$refused" ]; then ok "no unknown SELinux refusals"; else bad "SELinux refusals to look at:"; echo "$refused"; fi
# This log may be empty, so the phone says when it is done.
crashes=$(asked 'logcat -d -b crash && echo end')
[ "${crashes##*$'\n'}" = end ] || { echo "error: the phone went away" >&2; exit 1; }
crashes=$(grep -cE 'FATAL EXCEPTION|Fatal signal' <<< "$crashes" || true)
same "crashes in the log" "$crashes" 0

[ $failed = 0 ] && echo "all good" || { echo "something is wrong, see above"; exit 1; }
