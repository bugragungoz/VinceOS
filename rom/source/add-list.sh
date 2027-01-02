#!/usr/bin/env bash
# Puts the signed list of system files into a signed build and makes its flashable zip again.
# Usage: rom/source/add-list.sh SIGNED.zip OTATOOLS_DIR KEYS_DIR LIST_DIR OUT.zip
# SIGNED.zip is the one sign-build.sh left. LIST_DIR has system.sum and system.sig of rom/filelist.sh, made on a phone
# that runs the zip of exactly this build, without Google apps.
# Needs Java, apksigner, openssl, unzip, zip and about 25 GB in the folder of OUT.zip.
set -euo pipefail
export LC_ALL=C

die() { echo "error: $*" >&2; exit 1; }
[ $# = 5 ] || { sed -n '3,6s/^# //p' "$0"; exit 2; }
for t in java apksigner openssl unzip zip; do command -v $t > /dev/null || die "$t is missing"; done
for f in "$1" "$4/system.sum" "$4/system.sig" "$3/release.pk8" "$3/release.x509.pem"; do [ -s "$f" ] || die "no such file: $f"; done
in=$(realpath "$1") tools=$(realpath "$2") keys=$(realpath "$3") list=$(realpath "$4")
for t in add_img_to_target_files ota_from_target_files; do [ -x "$tools/bin/$t" ] || die "$t is missing in $2/bin"; done
mkdir -p "$(dirname "$5")"
out=$(realpath "$5")
[ ! -e "$out" ] || die "$out exists already"

umask 077
work=$(mktemp -d "$(dirname "$out")/work.XXXXXX")
trap 'rm -rf "${work:?}"' EXIT
cd "$work"
mkdir tmp files
export PATH="$tools/bin:$PATH" TMPDIR="$work/tmp"

# Vince accepts only its own key, so the key is taken from the app in this build.
unzip -p "$in" PRODUCT/priv-app/Vince/Vince.apk > Vince.apk || die "the build has no Vince"
apksigner verify --print-certs-pem Vince.apk > certs.txt || die "Vince has no valid signature"
openssl x509 -in certs.txt -noout -pubkey > vince.pem || die "could not read the certificate of Vince"
openssl dgst -sha256 -verify vince.pem -signature "$list/system.sig" "$list/system.sum" > /dev/null ||
    die "the list is not signed with the key of Vince"

# The list must describe this build and nothing else. Links and special rights are not compared.
echo "Comparing the list with the build"
for p in system system_ext product vendor odm; do
    d=${p^^}
    if unzip -l "$in" "$d/*" > /dev/null; then unzip -qo "$in" "$d/*" -d files; mv "files/$d" "files/$p"; fi
done
(cd files && find . -type f -print0 | xargs -0 -r sha256sum) | sed 's|  \./|  /|' |
    grep -vE '  /product/etc/vince/system\.(sum|sig)$' | sort > build.txt
grep -E '^[0-9a-f]{64}  /' "$list/system.sum" | sort > phone.txt
# What the shell user cannot read has only a name in the list.
sed -n 's/^closed  //p' "$list/system.sum" | sort -u > closed.txt
comm -13 build.txt phone.txt > wrong.txt
comm -23 build.txt phone.txt | cut -c67- | while read -r path; do
    f=$path
    while [ "$f" != / ] && ! grep -qxF "$f" closed.txt; do f=$(dirname "$f"); done
    [ "$f" != / ] || echo "$path"
done > missing.txt
if [ -s missing.txt ] || [ -s wrong.txt ]; then
    { cut -c67- wrong.txt | sed 's/^/only on the phone: /'; sed 's/^/only in the build: /' missing.txt; } | sed -n 1,20p >&2
    die "the list was not made on a phone with exactly this build"
fi
wc -l < phone.txt | sed 's/$/ files are the same/'
rm -rf files

echo "Putting the list in"
cp "$in" signed.zip
mkdir -p PRODUCT/etc/vince META
cp "$list/system.sum" "$list/system.sig" PRODUCT/etc/vince/
touch -d @1230768000 PRODUCT/etc/vince/system.*
# Owner, mode and label as for other settings in the same image.
config=META/product_filesystem_config.txt
unzip -p "$in" $config > $config || die "no $config in $1"
dir=$(grep -m1 '^product/etc/permissions ' $config) && file=$(grep -m1 '^product/etc/permissions/[^ ]*\.xml ' $config) ||
    die "no /product/etc/permissions in $config"
for line in "product/etc/vince ${dir#* }" "product/etc/vince/system.sum ${file#* }" "product/etc/vince/system.sig ${file#* }"; do
    grep -q "^${line%% *} " $config || echo "$line" >> $config
done
zip -q -d signed.zip IMAGES/product.img IMAGES/product.map > /dev/null || die "no image of /product in $1"
zip -q signed.zip PRODUCT/etc/vince/system.sum PRODUCT/etc/vince/system.sig $config

# With -a only the missing image is made.
add_img_to_target_files -a signed.zip
sums() { unzip -v "$1" 'IMAGES/*' | awk '/ IMAGES\// && !/ IMAGES\/product\.(img|map)$/ {print $7, $8}' | sort; }
diff <(sums "$in") <(sums signed.zip) >&2 || die "another image changed too"
unzip -l signed.zip IMAGES/product.img > /dev/null || die "the image of /product was not made"

echo "Making the flashable zip"
ota_from_target_files -k "$keys/release" --block signed.zip ota.zip
unzip -p ota.zip META-INF/com/android/otacert | openssl x509 -outform DER | cmp -s - \
    <(openssl x509 -in "$keys/release.x509.pem" -outform DER) || die "the zip has another certificate"
mv ota.zip "$out"
sha256sum "$out"
