#!/usr/bin/env bash
# Signs a finished build with your own keys and makes the flashable zip and its recovery. Runs at home, not on the build machine.
# Usage: rom/source/sign-build.sh TARGET_FILES.zip OTATOOLS_DIR KEYS_DIR OUT.zip
# OTATOOLS_DIR is the unpacked otatools.zip of the same build. KEYS_DIR is the one of rom/sign.sh.
# Next to OUT.zip it leaves OUT-recovery.img and OUT-signed.zip, which add-list.sh needs.
# PATCHED=folder puts patched apps in: Dialer.apk, ExactCalculator.apk, Etar.apk, any of them.
# Needs Java, openssl, unzip, zip and about 25 GB in the folder of OUT.zip.
set -euo pipefail

die() { echo "error: $*" >&2; exit 1; }
[ $# = 4 ] || { sed -n '3,7s/^# //p' "$0"; exit 2; }
for t in java openssl unzip zip; do command -v $t > /dev/null || die "$t is missing"; done
[ -f "$1" ] || die "no such file: $1"
in=$(realpath "$1") tools=$(realpath "$2") keys=$(realpath "$3")
mkdir -p "$(dirname "$4")"
out=$(realpath "$4") patched=
if [ -n "${PATCHED:-}" ]; then
    patched=$(realpath "$PATCHED")
    [ -n "$(ls "$patched")" ] || die "$PATCHED is empty"
    for f in "$patched"/*; do
        case ${f##*/} in Dialer.apk | ExactCalculator.apk | Etar.apk) ;; *) die "unknown file in $PATCHED: ${f##*/}" ;; esac
        # The patches add a second dex file; the apps of the build have one.
        unzip -tqq "$f" && unzip -l "$f" classes2.dex > /dev/null || die "$f is not a patched app"
    done
fi
recovery=${out%.zip}-recovery.img signed=${out%.zip}-signed.zip
for f in "$out" "$recovery" "$signed"; do [ ! -e "$f" ] || die "$f exists already"; done
for t in sign_target_files_apks ota_from_target_files; do [ -x "$tools/bin/$t" ] || die "$t is missing in $2/bin"; done
[ -f "$tools/build/make/target/product/security/platform.x509.pem" ] || die "the old certificates are missing in $2/build"
roles='release platform media shared networkstack bluetooth sdk_sandbox nfc apex'
for r in $roles; do
    for f in "$keys/$r.pk8" "$keys/$r.x509.pem"; do [ -s "$f" ] || die "$f is missing"; done
    pub=$(openssl pkey -inform DER -in "$keys/$r.pk8" -pubout) || die "$r.pk8 is not a key in DER format"
    [ "$pub" = "$(openssl x509 -in "$keys/$r.x509.pem" -noout -pubkey)" ] ||
        die "$r.pk8 and $r.x509.pem do not belong together"
done

umask 077
work=$(mktemp -d "$(dirname "$out")/work.XXXXXX")
trap 'rm -rf "${work:?}"' EXIT
cd "$work"
# TMPDIR: the Android tools unpack the whole build, which can be too much for /tmp.
mkdir tmp
export PATH="$tools/bin:$PATH" TMPDIR="$work/tmp"

# The tools want the key inside APEX modules as PEM and take the name of the others without an ending.
openssl pkcs8 -inform DER -nocrypt -in "$keys/apex.pk8" -out apex.pem
openssl rsa -in apex.pem -noout -text 2> /dev/null | grep '(4096 bit' > /dev/null || die "the apex key is not RSA 4096"

cp "$in" files.zip
files=$work/files.zip
# The build names avbtool only for phones with verified boot, but the signing tool needs it for every module.
mkdir META
unzip -p "$in" META/misc_info.txt > META/misc_info.txt || die "no META/misc_info.txt in $1"
if ! grep -q '^avb_avbtool=' META/misc_info.txt; then
    echo 'avb_avbtool=avbtool' >> META/misc_info.txt
    zip -q files.zip META/misc_info.txt
fi
for apk in ${patched:+"$patched"/*}; do
    app=$(basename "$apk" .apk)
    case $app in Dialer) d=PRODUCT/priv-app/$app ;; *) d=PRODUCT/app/$app ;; esac
    unzip -l "$in" "$d/$app.apk" > /dev/null || die "the build has no $d/$app.apk"
    # The patches name resources by number and leave resources.arsc as it is, so another one means another build of the app.
    unzip -p "$in" "$d/$app.apk" > old.apk
    unzip -p old.apk resources.arsc > old.arsc && unzip -p "$apk" resources.arsc | cmp -s - old.arsc ||
        die "$app.apk was not made from the app of this build"
    echo "Replacing $app"
    mkdir -p "$d"
    cp "$apk" "$d/$app.apk"
    # The compiled code belongs to the old one.
    for old in "$d/oat/*" "$d/$app.dm"; do
        if unzip -l files.zip "$old" > /dev/null; then zip -q -d files.zip "$old"; fi
    done
    zip -q files.zip "$d/$app.apk"
done

unzip -p "$files" META/apkcerts.txt > apkcerts.txt || die "no META/apkcerts.txt in $1"
unzip -p "$files" META/apexkeys.txt > apexkeys.txt || die "no META/apexkeys.txt in $1"

# Every certificate of the build gets the key of the same role, all others the release key.
args=()
while read -r cert; do
    role=$(basename "$cert")
    case " $roles " in *" $role "*) ;; *) role=release ;; esac
    args+=(-k "$cert=$keys/$role")
done < <(sed -n 's/.* certificate="\([^"]*\)\.x509\.pem".*/\1/p' apkcerts.txt | sort -u)
[ ${#args[@]} != 0 ] || die "META/apkcerts.txt has no certificates"
count=$((${#args[@]} / 2))
# The key for updates is the one of the build itself.
while read -r cert; do args+=(-k "$cert=$keys/release"); done < <(
    unzip -p "$files" META/misc_info.txt | sed -n 's/^default_system_dev_certificate=//p')
n=0
while read -r name; do
    args+=(--extra_apks "$name=$keys/apex" --extra_apex_payload_key "$name=$work/apex.pem")
    n=$((n + 1))
done < <(grep -v 'private_key="PRESIGNED"' apexkeys.txt | sed -n 's/^name="\([^"]*\)".*/\1/p' | sort -u)
[ $n != 0 ] || die "META/apexkeys.txt has no modules"

echo "Signing: $count certificates, $n modules"
# It looks for the old certificates in build/make/target/product/security of the current folder. Without them
# mac_permissions.xml would keep the public ones.
(cd "$tools" && sign_target_files_apks -o "${args[@]}" "$files" "$work/signed.zip")
# The fingerprint of the device tree always says user/release-keys, so it proves nothing.
unzip -p signed.zip SYSTEM/build.prop > build.prop
for p in ro.build.type=user ro.build.tags=release-keys; do grep -qx "$p" build.prop || die "the signed build does not have $p"; done
for apk in ${patched:+"$patched"/*}; do
    app=$(basename "$apk" .apk)
    unzip -p signed.zip "PRODUCT/*/$app/$app.apk" > signed.apk && unzip -l signed.apk classes2.dex > /dev/null ||
        die "the signed build does not have the patched $app"
done
echo "Making the flashable zip"
ota_from_target_files -k "$keys/release" --block signed.zip ota.zip

# The new zip must carry our certificate.
unzip -p ota.zip META-INF/com/android/otacert | openssl x509 -outform DER | cmp -s - \
    <(openssl x509 -in "$keys/release.x509.pem" -outform DER) || die "the zip has another certificate"
unzip -p signed.zip SYSTEM/etc/selinux/plat_mac_permissions.xml > mac.xml
grep -qiF "$(openssl x509 -in "$keys/platform.x509.pem" -outform DER | od -An -v -tx1 | tr -d ' \n')" mac.xml ||
    die "mac_permissions.xml does not name your platform key"
# The recovery of the build itself accepts only zips with the public key.
unzip -p signed.zip IMAGES/recovery.img > recovery.img && [ -s recovery.img ] || die "no IMAGES/recovery.img in the signed files"
mv recovery.img "$recovery"
mv signed.zip "$signed"
mv ota.zip "$out"
sha256sum "$out" "$recovery"
