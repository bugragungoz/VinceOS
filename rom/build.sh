#!/bin/bash
# Patches the LineageOS 23.2 zip for vince into one flashable zip.
# Usage: rom/build.sh ROM.zip boot-vince.img Dialer.apk Vince.apk TRANSLATIONS_DIR OUT_DIR
# Optional variables:
#   WEBVIEW=webview.apk     a newer WebView from LineageOS, see rom/README.md. Also needs apksigner and aapt2
#   DECEMBER=folder         the output of rom/december.sh. Needs SIGN_KEYS, because the ROM and these files have
#                           different platform keys
#   WIFI_OVERLAY=vince.wifi.mac.apk  random MAC address for Wi-Fi, signed, see vendor/wifi-overlay. Needs kernel vince14
#   APPS=folder             the output of rom/apps.sh; needs LAUNCHER_OVERLAY
#   LAUNCHER_OVERLAY=vince.launcher.hide.apk  home screen without the apps that are opened from Vince, signed, see vendor/launcher-overlay
#   WALLPAPER_OVERLAY=vince.wallpaper.apk  default wallpaper, signed, see vendor/wallpaper-overlay
#   MATERIAL_OVERLAYS=folder  Material 3 colours for older system apps, signed, see vendor/material-overlays
#   PATCHED=folder          patched apps of the ROM, signed with SIGN_KEYS, see rom/README.md#patched-apps
#   FOLDERS=VinceFolders.apk  lets Material Files choose folders too, signed with the platform key of SIGN_KEYS, see folders
#   SIGN_KEYS=folder        your own keys from rom/make-keys.sh, for rom/sign.sh; about 12 GB free
#   PUBLIC_KEYS=1           leave the signatures of the ROM, whose keys anybody can download. Only for tests
# Needs: e2fsprogs brotli unzip zip qemu-user-static, about 5 GB free. No root.
set -euo pipefail
export LC_ALL=C E2FSPROGS_FAKE_TIME=1230768000    # keeps the images reproducible

ROM_SHA=55856f4a47d82e3f59fba5f1d15cac65ee1c3b2a48a45cfe1c5e8f8776f58e72
NAME=lineage-23.2-20260819-UNOFFICIAL-vince-patched.zip
EPOCH=1230768000    # 2009-01-01, the timestamp of every file in the ROM
# WebView 159.0.8154.80, from https://github.com/LineageOS/android_external_chromium-webview_prebuilt_arm64
WEBVIEW_SHA=${WEBVIEW_SHA:-8085dc8b3504bb739e11637c634d9a7a05e2d74ce8468cee28d73bb21f858e7c}

die() { echo "error: $*" >&2; exit 1; }
sha() { sha256sum < "$1" | cut -d' ' -f1; }

[ $# = 6 ] || { sed -n '2,/^# Needs/s/^# //p' "$0"; exit 2; }
for t in debugfs dumpe2fs e2fsck brotli unzip zip qemu-aarch64-static; do
    command -v $t >/dev/null || die "$t is not installed"
done
rom=$(realpath "$1") boot=$(realpath "$2") dialer=$(realpath "$3") app=$(realpath "$4") translations=$(realpath "$5")
webview='' sign_keys='' december='' wifi_overlay='' wallpaper='' apps='' launcher_overlay='' material='' patched='' folders=''
[ -z "${WEBVIEW:-}" ] || webview=$(realpath "$WEBVIEW")
[ -z "${SIGN_KEYS:-}" ] || sign_keys=$(realpath "$SIGN_KEYS")
[ -z "${DECEMBER:-}" ] || december=$(realpath "$DECEMBER")
[ -z "${WIFI_OVERLAY:-}" ] || wifi_overlay=$(realpath "$WIFI_OVERLAY")
[ -z "${APPS:-}" ] || apps=$(realpath "$APPS")
[ -z "${WALLPAPER_OVERLAY:-}" ] || wallpaper=$(realpath "$WALLPAPER_OVERLAY")
[ -z "${LAUNCHER_OVERLAY:-}" ] || launcher_overlay=$(realpath "$LAUNCHER_OVERLAY")
[ -z "${MATERIAL_OVERLAYS:-}" ] || material=$(realpath "$MATERIAL_OVERLAYS")
[ -z "${PATCHED:-}" ] || patched=$(realpath "$PATCHED")
[ -z "${FOLDERS:-}" ] || folders=$(realpath "$FOLDERS")
[ -n "$sign_keys" ] || [ "${PUBLIC_KEYS:-}" = 1 ] ||
    die "set SIGN_KEYS. The ROM is signed with keys that anybody can download; rom/make-keys.sh makes your own"
mkdir -p "$6"; out=$(realpath "$6")
here=$(cd "$(dirname "$0")" && pwd)
. "$here/ext4.sh"
[ ! -e "$out/$NAME" ] || die "$out/$NAME already exists"

echo "Checking inputs"
[ "$(sha "$rom")" = $ROM_SHA ] || die "not the 2026-08-19 ROM zip"
unzip -tqq "$dialer" || die "broken Dialer APK"
unzip -tqq "$app" || die "broken Vince APK"
# file name: how often the manifest has this name
names() { unzip -p "$1" AndroidManifest.xml | tr -d '\0' | grep -acF "$2" || true; }
# Only the patched dialer has a second dex file.
{ [ "$(names "$dialer" com.android.dialer.main.impl.MainActivity)" != 0 ] && unzip -l "$dialer" classes2.dex > /dev/null; } ||
    die "$3 is not the patched Dialer"
[ "$(names "$app" vince.hub.MainActivity)" != 0 ] || die "$4 is not Vince"
# Android ignores a system app without a signature.
signed() { grep -aqF 'APK Sig Block 42' "$1" || unzip -l "$1" 'META-INF/*.RSA' > /dev/null || die "$1 is not signed"; }
signed "$app"
signed "$dialer"
ls "$translations"/*.turkish.apk >/dev/null || die "no translations; see translations/build.sh"
for apk in "$translations"/*.turkish.apk; do unzip -tqq "$apk" || die "broken $apk"; signed "$apk"; done

if [ -n "$december" ]; then
    [ -n "$sign_keys" ] || die "DECEMBER needs SIGN_KEYS"
    (cd "$december/files" && sha256sum --quiet -c ../changed.txt) || die "the December files are damaged"
fi
if [ -n "$wifi_overlay" ]; then
    unzip -tqq "$wifi_overlay" || die "broken Wi-Fi overlay"
    signed "$wifi_overlay"
    # Without kernel patch 0108 Wi-Fi does not connect with this overlay.
    kernel=$( (tail -c +2049 "$boot" | gzip -dc 2>/dev/null || true) | grep -aoE '4\.19\.[0-9]+-[a-z0-9-]*-vince[0-9]+' | head -n 1 || true)
    [ "${kernel##*-vince}" -ge 14 ] 2>/dev/null ||
        die "the kernel is ${kernel:-unknown}, the Wi-Fi overlay needs vince14 or later"
fi

if [ -n "$wallpaper" ]; then
    unzip -tqq "$wallpaper" || die "broken wallpaper overlay"
    signed "$wallpaper"
fi
if [ -n "$material" ]; then
    ls "$material"/vince.material.*.apk >/dev/null || die "no overlays in $material"
    for apk in "$material"/vince.material.*.apk; do unzip -tqq "$apk" || die "broken $apk"; signed "$apk"; done
fi
# file, partition, folder, key
patched_apps='ExactCalculator product /app/ExactCalculator release
Etar product /app/Etar release
Launcher3QuickStep system_ext /priv-app/Launcher3QuickStep release
SystemUI system_ext /priv-app/SystemUI platform'
# apk role: it has our key for this role
signed_as() {
    local signer key
    for t in apksigner openssl; do command -v $t >/dev/null || die "$t is not installed"; done
    signer=$(apksigner verify --print-certs --min-sdk-version 36 "$1" 2>/dev/null |
        sed -n 's/^Signer .*certificate SHA-256 digest: //p') || die "$1 is not signed"
    key=$(openssl x509 -in "$sign_keys/$2.x509.pem" -outform DER | sha256sum | cut -d' ' -f1)
    [ "$signer" = "$key" ] || die "$1 is not signed with the $2 key of SIGN_KEYS"
}
if [ -n "$folders" ]; then
    [ -n "$sign_keys" ] || die "FOLDERS needs SIGN_KEYS"
    [ "$(names "$folders" vince.folders.PickFolderActivity)$(names "$folders" .PickFolderActivity)" != 00 ] || die "$FOLDERS is not the folder picker"
    signed_as "$folders" platform
fi
if [ -n "$patched" ]; then
    [ -n "$sign_keys" ] || die "PATCHED needs SIGN_KEYS"
    ls "$patched"/*.apk >/dev/null || die "no apps in $patched"
    for apk in "$patched"/*.apk; do
        n=$(basename "$apk" .apk)
        role=$(awk -v n="$n" '$1 == n {print $4}' <<< "$patched_apps")
        [ -n "$role" ] || die "$apk is not one of the patched apps"
        # Android refuses to start with a system interface that has another key than the platform.
        signed_as "$apk" "$role"
    done
fi
if [ -n "$apps" ]; then
    [ -n "$launcher_overlay" ] || die "APPS needs LAUNCHER_OVERLAY"
    unzip -tqq "$launcher_overlay" || die "broken launcher overlay"
    signed "$launcher_overlay"
    for d in "$apps"/*/; do
        n=$(basename "$d")
        unzip -tqq "$d$n.apk" || die "broken $n.apk"
    done
fi

webview_version() { aapt2 dump badging "$1" 2>/dev/null | sed -n "s/^package: name='com.android.webview' versionCode='\([0-9]*\)'.*/\1/p" || true; }
if [ -n "$webview" ]; then
    for t in apksigner aapt2 dumpe2fs; do command -v $t >/dev/null || die "$t is not installed"; done
    signer=$(apksigner verify --print-certs --min-sdk-version 36 "$webview" 2>/dev/null |
        sed -n 's/^Signer .*certificate SHA-256 digest: //p') || die "broken WebView APK"
    case $signer in
        518325ef7f96c0d1194c2e856b040d636166ffb846717d72fa87f4fae5be7bbb) ;;    # release key of LineageOS
        32a2fc74d731105859e5a85df16d95f102d85b22099b8064c5d8915c61dad1e0)
            # Chromium's test key. Everybody has it, so only the hash shows where the file comes from.
            [ "$(sha "$webview")" = "$WEBVIEW_SHA" ] || die "the WebView APK does not have the SHA-256 in WEBVIEW_SHA" ;;
        *) die "the WebView APK is not from LineageOS" ;;
    esac
    webview_new=$(webview_version "$webview")
    [ -n "$webview_new" ] || die "not a WebView APK"
    for abi in arm64-v8a armeabi-v7a; do
        unzip -l "$webview" "lib/$abi/libwebviewchromium.so" > /dev/null || die "the WebView APK has no $abi library"
    done
fi

work=$(mktemp -d "$out/work.XXXXXX")
trap 'rm -rf "$work"' EXIT
cd "$work"
mkdir zip in t
unzip -qq "$rom" -d zip
cp "$here"/../vendor/init.vince.power.rc "$here"/../system/{init.vince.rc,shizuku.sh,compile.sh,disable-receiver.sh,privapp-permissions-vince.hub.xml,sysconfig-vince.hub.xml} in/
cp "$dialer" in/Dialer.apk
cp "$app" in/Vince.apk
cp "$translations"/*.turkish.apk in/
[ -z "$wifi_overlay" ] || cp "$wifi_overlay" in/vince.wifi.mac.apk
[ -z "$wallpaper" ] || cp "$wallpaper" in/vince.wallpaper.apk
[ -z "$material" ] || cp "$material"/vince.material.*.apk in/
chmod 644 in/*
! grep -q $'\r' in/*.rc in/*.sh || die "CRLF line endings in an init file"

# Magic, command line and partition size must match the ROM's boot image.
[ "$(head -c 8 "$boot")" = 'ANDROID!' ] || die "not a boot image"
cmp -s <(tail -c +65 "$boot" | head -c 512) <(tail -c +65 zip/boot.img | head -c 512) ||
    die "boot image has another command line"
[ "$(stat -c %s "$boot")" -le 67108864 ] || die "boot image is too big"

# partition: rebuild PART.img from the zip
unpack() {
    local op ranges r i n max=0
    brotli -d "zip/$1.new.dat.br" -o t/dat
    while read -r op ranges; do
        IFS=, read -ra r <<< "$ranges"
        for ((i = 1; i < ${#r[@]}; i += 2)); do
            ((r[i+1] <= max)) || max=${r[i+1]}
            [ "$op" = new ] || continue
            n=$((r[i+1] - r[i]))
            dd of="$1.img" bs=4096 seek="${r[i]}" count=$n iflag=fullblock conv=notrunc status=none <&3
        done
        case $op in new|zero|erase) ;; *) die "unknown command $op in $1.transfer.list" ;; esac
    done < <(tail -n +5 "zip/$1.transfer.list") 3< t/dat
    rm t/dat
    truncate -s $((max * 4096)) "$1.img"
    grep -qx "resize $1 $((max * 4096))" zip/dynamic_partitions_op_list || die "$1 has an unexpected size"
}

# partition: write every block, so the partition equals PART.img
pack() {
    local size a=0 b
    size=$(($(stat -c %s "$1.img") / 4096))
    {
        printf '4\n%d\n0\n0\n' $size
        while ((a < size)); do
            b=$((a + 1024 < size ? a + 1024 : size))
            echo "new 2,$a,$b"
            a=$b
        done
    } > "zip/$1.transfer.list"
    brotli -f -q 6 -w 24 "$1.img" -o "zip/$1.new.dat.br"
}

# image commands...: debugfs always exits 0, so any message is an error
edit() {
    local img=$1 err
    shift
    printf '%s\n' "$@" > t/cmd
    err=$(debugfs -w -f t/cmd "$img" 2>&1 | grep -vE '^debugfs|^Allocated inode|^ *$' || true)
    [ -z "$err" ] || die "debugfs: $err"
}

# image path file: a rewrite that keeps size, inode, label and owner
same_size() {
    local b i=0
    [ "$(stat -c %s t/old)" = "$(stat -c %s "$3")" ] || die "$2 changed size"
    ! cmp -s t/old "$3" || die "$2 did not change"
    for b in $(debugfs -R "blocks $2" "$1" 2>/dev/null); do
        dd if="$3" of="$1" bs=4096 skip=$i seek="$b" count=1 conv=notrunc status=none
        i=$((i + 1))
    done
    check "$1" "$2" "$3" "$4"
}

get() {
    local err
    rm -f "$3"
    err=$(debugfs -R "dump $2 $3" "$1" 2>&1 | grep -v '^debugfs [0-9]' || true)
    { [ -z "$err" ] && [ -s "$3" ]; } || die "could not read $2 from $1: ${err:-empty}"
}

# label path mode: debugfs commands that set the metadata of a new file or folder
meta() {
    printf '%s\0' "u:object_r:$1:s0" > "t/$1"
    echo "ea_set -f t/$1 $2 security.selinux"
    printf "set_inode_field $2 %s\n" "mode $3" "uid 0" "gid 0" \
        "atime @$EPOCH" "ctime @$EPOCH" "mtime @$EPOCH" "crtime @$EPOCH"
}

# image path file label [mode]: read back content, mode, owner and label
check() {
    get "$1" "$2" t/back
    cmp -s t/back "$3" || die "$2 is wrong after writing"
    debugfs -R "stat $2" "$1" > t/stat 2>/dev/null
    grep -q "Type: regular    Mode:  ${5:-0644}" t/stat || die "$2 has a wrong mode"
    grep -qE 'User: +0 +Group: +0 ' t/stat || die "$2 has a wrong owner"
    # "stat" does not show long labels.
    debugfs -R "ea_get $2 security.selinux" "$1" 2>/dev/null | grep -qF "= \"u:object_r:$4:s0\\000\"" || die "$2 has a wrong label"
    echo "$(sha "$3")  /${1%.img}$2" >> changed.txt
}

echo "Unpacking"
for p in vendor product odm system system_ext; do unpack $p; done

echo "Patching vendor"
# Encryption: change the two /data lines, use the two disabled ones as padding.
f=/etc/fstab.qcom
get vendor.img $f t/old
[ "$(grep -cE $'^/dev/block/by-name/userdata\t.*\tlatemount,wait,check,quota,formattable$' t/old)" = 2 ] &&
    [ "$(grep -c '^# FBE /dev/block' t/old)" = 2 ] || die "unexpected fstab"
awk '
    /^\/dev\/block\/by-name\/userdata\t/ {
        n = length($0)
        sub(/check,quota/, "check,fileencryption=aes-256-xts:aes-256-cts:v2,quota")
        pad -= length($0) - n
    }
    /^# FBE \/dev\/block/ {
        pad += length($0) + 1
        if (++fbe == 2) { while (--pad > 0) printf "#"; print "" }
        next
    }
    { print }' t/old | head -c "$(stat -c %s t/old)" > t/new    # the file has no final newline
same_size vendor.img $f t/new vendor_configs_file

# Keystore: only the 3.0 Keymaster service reaches the TEE.
f=/etc/vintf/manifest.xml
get vendor.img $f t/old
[ "$(grep -cF '@4.0::IKeymasterDevice/default' t/old)" = 1 ] || die "unexpected VINTF manifest"
sed 's|@4.0::IKeymasterDevice/default|@3.0::IKeymasterDevice/default|' t/old > t/new
same_size vendor.img $f t/new vendor_configs_file

f=/etc/init/android.hardware.keymaster@4.0-service.rc
get vendor.img $f t/old
[ "$(grep -cx '    class early_hal' t/old)" = 1 ] || die "unexpected Keymaster service"
sed 's|^    class early_hal$|    disabled       |' t/old > t/new
same_size vendor.img $f t/new vendor_configs_file

# GPS: LTE positioning over both planes, and GLONASS assistance.
f=/etc/gps.conf
get vendor.img $f t/old
[ "$(grep -cxE 'LPP_PROFILE = 2|A_GLONASS_POS_PROTOCOL_SELECT = 0' t/old)" = 2 ] || die "unexpected gps.conf"
sed -e 's/^LPP_PROFILE = 2$/LPP_PROFILE = 3/' -e 's/^A_GLONASS_POS_PROTOCOL_SELECT = 0$/A_GLONASS_POS_PROTOCOL_SELECT = 7/' t/old > t/new
same_size vendor.img $f t/new vendor_configs_file

# Mobile data abroad stays off until the user turns it on.
f=/build.prop
get vendor.img $f t/old
[ "$(grep -cx 'ro.com.android.dataroaming=true' t/old)" = 1 ] || die "unexpected build.prop"
sed 's/^ro.com.android.dataroaming=true$/ro.com.android.dataroaming=false/' t/old > t/new
edit vendor.img "rm $f" "write t/new $f" "$(meta vendor_file $f 0100600)"
check vendor.img $f t/new vendor_file 0600

# Wi-Fi: Android rejects two overlay packages in one folder.
apk=WifiOverlay_5GHz.apk
get vendor.img /overlay/WifiOverlay/$apk t/overlay
f=/etc/init/init.vince.power.rc
edit vendor.img \
    "ln /overlay/WifiOverlay/$apk /overlay/$apk" \
    "unlink /overlay/WifiOverlay/$apk" \
    "write in/init.vince.power.rc $f" \
    "$(meta vendor_configs_file $f 0100644)"
check vendor.img /overlay/$apk t/overlay vendor_overlay_file
check vendor.img $f in/init.vince.power.rc vendor_configs_file

# Headset microphone in internet calls.
f=/etc/audio_policy_configuration.xml
get vendor.img $f t/old
sed '/sink="voip_tx"/{n;s/"Built-In Mic,Built-In Back Mic"/"Built-In Mic,Built-In Back Mic,Wired Headset Mic"/}' t/old > t/new
[ "$(($(stat -c %s t/new) - $(stat -c %s t/old)))" = 18 ] || die "unexpected audio policy"
edit vendor.img "rm $f" "write t/new $f" "$(meta vendor_configs_file $f 0100644)"
check vendor.img $f t/new vendor_configs_file

# VP9 in hardware. The device tree removed it in 2023; with this kernel its output matches libvpx.
# The syntax reference in the first comment goes, because vendor is full.
f=/etc/media_codecs_vendor.xml
get vendor.img $f t/old
hevc='        <MediaCodec name="OMX.qcom.video.decoder.hevc" type="video/hevc" >'
[ "$(grep -cxF "$hevc" t/old)" = 1 ] && ! grep -q 'decoder\.vp9' t/old || die "unexpected codec list"
awk -v hevc="$hevc" -v vp9="$(cat "$here"/../vendor/vp9.xml)" '
    /^<!--$/ { getline next_line
        if (next_line ~ /^<!DOCTYPE/) { skip = 1 } else { print; $0 = next_line } }
    skip { if (/-->/) skip = 0; next }
    $0 == hevc { print vp9 }
    { print }' t/old > t/new
[ "$(stat -c %s t/new)" -lt "$(stat -c %s t/old)" ] && grep -q 'decoder\.vp9' t/new || die "codec list was not changed"
edit vendor.img "rm $f" "write t/new $f" "$(meta vendor_configs_file $f 0100644)"
check vendor.img $f t/new vendor_configs_file

# Boot: label /sys in parallel. init waits for this.
f=/etc/ueventd.rc
get vendor.img $f t/old
! grep -q parallel_restorecon t/old || die "unexpected ueventd.rc"
# This line overrides the one in /system, and Android's random seed service (prng_seeder) cannot open the device.
[ "$(grep -cE '^/dev/hw_random +0600 +root +root$' t/old)" = 1 ] || die "unexpected ueventd.rc"
grep -vE '^/dev/hw_random ' t/old | cat - "$here/../vendor/ueventd.rc" > t/new
edit vendor.img "rm $f" "write t/new $f" "$(meta vendor_configs_file $f 0100644)"
check vendor.img $f t/new vendor_configs_file

# SELinux: let the audio service read the speaker calibration and the camera service its settings.
# The phone loads the compiled policy in odm. The ROM's own compiler has to reproduce it first.
echo "Compiling the SELinux policy"
mkdir se
for f in bin/secilc bin/bootstrap/linker64 lib64/bootstrap/{libc,libdl,libm}.so \
    etc/selinux/{plat_sepolicy,plat_sepolicy_genfs_202504}.cil; do
    get system.img /system/$f se/${f##*/}
done
get system.img /system/etc/selinux/mapping/202504.cil se/system.map.cil
get system_ext.img /etc/selinux/system_ext_sepolicy.cil se/system_ext_sepolicy.cil
get system_ext.img /etc/selinux/mapping/202504.cil se/system_ext.map.cil
get product.img /etc/selinux/product_sepolicy.cil se/product_sepolicy.cil
get product.img /etc/selinux/mapping/202504.cil se/product.map.cil
get vendor.img /etc/selinux/plat_pub_versioned.cil se/plat_pub_versioned.cil
get vendor.img /etc/selinux/vendor_sepolicy.cil se/vendor_sepolicy.cil
get odm.img /etc/selinux/odm_sepolicy.cil se/odm_sepolicy.cil
get odm.img /etc/selinux/precompiled_sepolicy se/old
chmod +x se/linker64 se/secilc

# vendor_policy output
compile_policy() {
    (cd se && qemu-aarch64-static -E LD_LIBRARY_PATH="$PWD" "$PWD/linker64" "$PWD/secilc" -m -M true -G -N -c 30 \
        plat_sepolicy.cil system.map.cil plat_sepolicy_genfs_202504.cil system_ext_sepolicy.cil system_ext.map.cil \
        product_sepolicy.cil product.map.cil plat_pub_versioned.cil "$1" odm_sepolicy.cil -o "$2" -f /dev/null) \
        > t/secilc 2>&1 && [ -s "se/$2" ] || { cat t/secilc; die "the SELinux policy does not compile"; }
}
compile_policy vendor_sepolicy.cil same
cmp -s se/same se/old || die "the unchanged SELinux policy compiles differently"
cat se/vendor_sepolicy.cil "$here/../vendor/sepolicy.cil" > se/vendor_new.cil
compile_policy vendor_new.cil new
! cmp -s se/new se/old || die "the SELinux rules changed nothing"

f=/etc/selinux/vendor_sepolicy.cil
edit vendor.img "rm $f" "write se/vendor_new.cil $f" "$(meta vendor_configs_file $f 0100644)"
check vendor.img $f se/vendor_new.cil vendor_configs_file
f=/etc/selinux/precompiled_sepolicy
edit odm.img "rm $f" "write se/new $f" "$(meta sepolicy_file $f 0100644)"
check odm.img $f se/new sepolicy_file

# Android rereads a system app's manifest only if its folder is newer than the cached copy.
now=$(date +%s)

if [ -n "$december" ]; then
    echo "Adding the December files"
    # The policy was compiled above with the tools of the original system.
    mkdir dec
    # file: sets img and path. The root of system.img holds the folder "system".
    place() {
        case $1 in
            system/*) img=system.img path=/$1 ;;
            system_ext/*) img=system_ext.img path=/${1#system_ext/} ;;
            product/*) img=product.img path=/${1#product/} ;;
            *) die "unexpected file $1" ;;
        esac
    }
    # image path: mode, owner and extended attributes, as text
    metadata() {
        debugfs -R "stat $2" "$1" 2>/dev/null | grep -E '^Inode:|^User:|^  [a-z]+\.[a-z_]+ \(' |
            sed 's/^Inode: [0-9]*//; s/Generation.*//; s/Size:.*//' || true
    }
    while read -r f; do
        place "$f"
        edit $img "rm $path"
        echo "removed  /${img%.img}$path" >> changed.txt
    done < "$december/remove.txt"
    # Files that get smaller go first and make room.
    while read -r _ f; do
        place "$f"
        old=$(debugfs -R "stat $path" $img 2>/dev/null | sed -n 's/.*Size: \([0-9]*\).*/\1/p' | head -n 1)
        echo "$(($(stat -c %s "$december/files/$f") - ${old:-0})) $f"
    done < "$december/changed.txt" | sort -n > dec/list
    while read -r _ f; do
        place "$f"
        new=$december/files/$f
        metadata $img $path > dec/before
        if [ ! -s dec/before ] && [[ $f = system/etc/security/cacerts/* ]]; then
            edit $img "write \"$new\" $path" "$(meta system_security_cacerts_file $path 0100644)"
            check $img $path "$new" system_security_cacerts_file
            continue
        fi
        grep -q 'Type: regular' dec/before || die "$path is not a file in $img"
        [ "$(debugfs -R "stat $path" $img 2>/dev/null | grep -oE 'Links: [0-9]+')" = 'Links: 1' ] || die "$path has more than one name"
        put "$PWD/$img" "$path" "$new" grow || die "no room for $f in $img"
        metadata $img $path > dec/after
        cmp -s dec/before dec/after || die "$path has other metadata"
        get $img $path t/back
        cmp -s t/back "$new" || die "$path is wrong after writing"
        [[ $f != *.apk ]] || edit $img "set_inode_field ${path%/*} mtime @$now"
        echo "$(sha "$new")  /${img%.img}$path" >> changed.txt
    done < dec/list
fi
[ -n "$sign_keys" ] || rm system.img system_ext.img

echo "Patching product"
d=/priv-app/Dialer
edit product.img \
    "rm $d/oat/arm64/Dialer.odex" "rm $d/oat/arm64/Dialer.vdex" "rmdir $d/oat/arm64" "rmdir $d/oat" \
    "rm $d/Dialer.apk" "write in/Dialer.apk $d/Dialer.apk" "$(meta system_file $d/Dialer.apk 0100644)" \
    "set_inode_field $d mtime @$now" \
    "write in/init.vince.rc /etc/init/init.vince.rc" "$(meta system_file /etc/init/init.vince.rc 0100644)" \
    "mkdir /etc/vince" "$(meta system_file /etc/vince 040755)" \
    "write in/shizuku.sh /etc/vince/shizuku.sh" "$(meta system_file /etc/vince/shizuku.sh 0100644)" \
    "write in/compile.sh /etc/vince/compile.sh" "$(meta system_file /etc/vince/compile.sh 0100644)" \
    "write in/disable-receiver.sh /etc/vince/disable-receiver.sh" \
    "$(meta system_file /etc/vince/disable-receiver.sh 0100644)"
check product.img $d/Dialer.apk in/Dialer.apk system_file
check product.img /etc/init/init.vince.rc in/init.vince.rc system_file
check product.img /etc/vince/shizuku.sh in/shizuku.sh system_file
check product.img /etc/vince/compile.sh in/compile.sh system_file
check product.img /etc/vince/disable-receiver.sh in/disable-receiver.sh system_file

v=/priv-app/Vince
perm=/etc/permissions/privapp-permissions-vince.hub.xml sys=/etc/sysconfig/sysconfig-vince.hub.xml
edit product.img \
    "mkdir $v" "$(meta system_file $v 040755)" \
    "write in/Vince.apk $v/Vince.apk" "$(meta system_file $v/Vince.apk 0100644)" \
    "set_inode_field $v mtime @$now" \
    "write in/${perm##*/} $perm" "$(meta system_file $perm 0100644)" \
    "write in/${sys##*/} $sys" "$(meta system_file $sys 0100644)"
check product.img $v/Vince.apk in/Vince.apk system_file
check product.img $perm "in/${perm##*/}" system_file
check product.img $sys "in/${sys##*/}" system_file

if [ -n "$folders" ]; then
    f=/priv-app/VinceFolders
    cp "$folders" in/VinceFolders.apk
    edit product.img "mkdir $f" "$(meta system_file $f 040755)" \
        "write in/VinceFolders.apk $f/VinceFolders.apk" "$(meta system_file $f/VinceFolders.apk 0100644)" \
        "set_inode_field $f mtime @$now"
    check product.img $f/VinceFolders.apk in/VinceFolders.apk system_file
fi

# Boot animation. The loop ends as soon as the phone is ready ("p" in desc.txt).
f=/media/bootanimation.zip
cp -r "$here"/../vendor/bootanimation t/boot
find t/boot -exec touch -d @$EPOCH {} +
(cd t/boot && TZ=UTC zip -q -0 -X -D ../anim.zip desc.txt part*/*.png)
edit product.img "rm $f" "write t/anim.zip $f" "$(meta system_file $f 0100644)"
check product.img $f t/anim.zip system_file

# Texts the ROM's apps lack in Turkish.
for text in in/*.turkish.apk; do
    f=/overlay/${text##*/}
    edit product.img "write $text $f" "$(meta system_file $f 0100644)"
    check product.img $f $text system_file
done

# Wi-Fi: random MAC address.
if [ -n "$wifi_overlay" ]; then
    f=/overlay/vince.wifi.mac.apk
    edit product.img "write in/vince.wifi.mac.apk $f" "$(meta system_file $f 0100644)"
    check product.img $f in/vince.wifi.mac.apk system_file
fi

if [ -n "$wallpaper" ]; then
    f=/overlay/vince.wallpaper.apk
    edit product.img "write in/vince.wallpaper.apk $f" "$(meta system_file $f 0100644)"
    check product.img $f in/vince.wallpaper.apk system_file
fi

if [ -n "$material" ]; then
    for text in in/vince.material.*.apk; do
        f=/overlay/${text##*/}
        edit product.img "write $text $f" "$(meta system_file $f 0100644)"
        check product.img $f $text system_file
    done
fi

# Apps from their authors, unchanged. Android reads the libraries of a system app from its folder or from the APK.
if [ -n "$apps" ]; then
    cp "$launcher_overlay" in/vince.launcher.hide.apk
    chmod 644 in/vince.launcher.hide.apk
    f=/overlay/vince.launcher.hide.apk
    edit product.img "write in/vince.launcher.hide.apk $f" "$(meta system_file $f 0100644)"
    check product.img $f in/vince.launcher.hide.apk system_file
    while read -r src; do
        f=/app/$src
        if [ -d "$apps/$src" ]; then
            edit product.img "mkdir $f" "$(meta system_file $f 040755)" "set_inode_field $f mtime @$now"
        else
            mode=0100644
            # Shizuqu starts one of its libraries as a program.
            [[ $src != *.so ]] || mode=0100755
            edit product.img "write \"$apps/$src\" $f" "$(meta system_file $f $mode)"
            check product.img $f "$apps/$src" system_file ${mode#010}
        fi
    done < <(cd "$apps" && find ./* \( -type d -o -name '*.apk' -o -name '*.so' \) | cut -c3- | sort)
fi

# Patched apps of the ROM. Their compiled code belongs to the original.
if [ -n "$patched" ]; then
    while read -r n p d _; do
        [ -f "$patched/$n.apk" ] || continue
        f=$d/$n.apk
        cp "$patched/$n.apk" "in/$n.apk"
        chmod 644 "in/$n.apk"
        get $p.img "$f" t/old.apk
        # The patches leave the manifest alone, so another one means another version.
        cmp -s <(unzip -p t/old.apk AndroidManifest.xml) <(unzip -p "in/$n.apk" AndroidManifest.xml) ||
            die "$n.apk was made from another version than the one in the ROM"
        rm t/old.apk
        cmd=()
        for o in odex vdex art; do
            ! debugfs -R "stat $d/oat/arm64/$n.$o" $p.img 2>/dev/null | grep -q '^Inode' || cmd+=("rm $d/oat/arm64/$n.$o")
        done
        [ ${#cmd[@]} = 0 ] || cmd+=("rmdir $d/oat/arm64" "rmdir $d/oat")
        # DECEMBER has listed the files that are replaced or removed here.
        awk -v d="/$p$d/" 'index($2, d) != 1' changed.txt > t/changed
        mv t/changed changed.txt
        edit $p.img "${cmd[@]}" "rm $f" "write in/$n.apk $f" "$(meta system_file "$f" 0100644)" "set_inode_field $d mtime @$now"
        check $p.img "$f" "in/$n.apk" system_file
    done <<< "$patched_apps"
fi

# WebView, last because it is the biggest file in product. Its compiled code belongs to the old version.
if [ -n "$webview" ]; then
    d=/app/webview
    f=$d/webview.apk
    get product.img $f t/old.apk
    webview_old=$(webview_version t/old.apk)
    [ -n "$webview_old" ] && ((webview_new > webview_old)) ||
        die "the WebView APK ($webview_new) is not newer than the one in the ROM ($webview_old)"
    # The space of the old file counts too. 8 MB stay free for signatures.
    room=$(($(dumpe2fs -h product.img 2>/dev/null | awk '/^Free blocks:/ {print $3}') * 4096 + $(stat -c %s t/old.apk) - 8388608))
    (($(stat -c %s "$webview") <= room)) || die "product has room for a WebView of $((room / 1048576)) MB only"
    rm t/old.apk
    cp "$webview" in/webview.apk
    edit product.img \
        "rm $d/oat/arm64/webview.odex" "rm $d/oat/arm64/webview.vdex" "rmdir $d/oat/arm64" "rmdir $d/oat" \
        "rm $f" "write in/webview.apk $f" "$(meta system_file $f 0100644)" "set_inode_field $d mtime @$now"
    check product.img $f in/webview.apk system_file
fi

for p in vendor product odm ${sign_keys:+system system_ext}; do
    e2fsck -fn $p.img > t/fsck 2>&1 || { cat t/fsck; die "$p.img is damaged"; }
done

parts='vendor product odm'
if [ -n "$sign_keys" ]; then
    parts="$parts system system_ext"
    "$here/sign.sh" . "$sign_keys"
    # signed.txt replaces the hashes of the files that have changed again.
    awk 'NR == FNR {if ($1 == "signed") signed["/" $3]; next} !($2 in signed)' signed.txt changed.txt > t/changed
    mv t/changed changed.txt
fi

echo "Packing"
for p in $parts; do pack $p; done
cp "$boot" zip/boot.img
cp "$here/check_data.sh" zip/install/bin/
s=zip/META-INF/com/google/android/updater-script
[ "$(tail -n 1 $s)" = 'set_progress(1.000000);' ] || die "unexpected updater-script"
cat >> $s <<'EOF'
run_program("/tmp/install/bin/check_data.sh", "encrypt") == "0" ||
  ui_print("Data is NOT encrypted. Format Data before the first boot.");
run_program("/tmp/install/bin/check_data.sh", "verity") == "0" ||
  ui_print("fs-verity is off on Data. See docs/INSTALL.md.");
EOF
{
    echo "$(sha zip/boot.img)  /boot"
    echo "moved    /vendor/overlay/WifiOverlay/$apk -> /vendor/overlay/$apk"
    echo "removed  /product/priv-app/Dialer/oat"
    [ -z "$webview" ] || echo "removed  /product/app/webview/oat"
    for p in $parts; do echo "$(sha $p.img)  whole $p partition"; done
} >> changed.txt
# The original signature no longer applies; .br files do not compress further.
rm zip/META-INF/com/android/otacert
find zip -exec touch -d @$EPOCH {} +
(cd zip && find . -type f | sed 's|^\./||' | sort | zip -qX -n .br "../$NAME" -@)
unzip -tqq "$NAME" || die "broken output zip"
mv "$NAME" changed.txt "$out/"
[ -z "$sign_keys" ] || mv signed.txt "$out/"
cd "$out"
sha256sum "$NAME" | tee "$NAME.sha256"
cat changed.txt
