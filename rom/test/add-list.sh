#!/usr/bin/env bash
# Test for rom/source/add-list.sh with a small made-up build and stand-ins for Android's tools and apksigner.
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
add=$here/../source/add-list.sh
die() { echo "FAILED: $*" >&2; exit 1; }
work=$(mktemp -d)
trap 'rm -rf "${work:?}"' EXIT
cd "$work"
mkdir -p tools/bin keys bin list build/{SYSTEM/bin,PRODUCT/etc/permissions,PRODUCT/priv-app/Vince,VENDOR/bin/hw,META,IMAGES}
for k in vince release other; do MSYS_NO_PATHCONV=1 openssl req -x509 -newkey rsa:2048 -nodes -keyout $k.key -out $k.pem -days 9 -subj "/CN=$k" 2> /dev/null; done
openssl pkcs8 -topk8 -nocrypt -outform DER -in release.key -out keys/release.pk8
cp release.pem keys/release.x509.pem
# Android's tool makes an image only if it is missing, and appends to the zip.
cat > tools/bin/add_img_to_target_files <<'EOF'
#!/bin/sh
[ "$1" = -a ] || exit 1
unzip -l "$2" IMAGES/product.img > /dev/null && exit 0
mkdir -p IMAGES; unzip -p "$2" 'PRODUCT/*' > IMAGES/product.img; zip -q "$2" IMAGES/product.img
[ ! -e "$T/touch-system" ] || { echo x > IMAGES/system.img; zip -q "$2" IMAGES/system.img; }
EOF
cat > tools/bin/ota_from_target_files <<'EOF'
#!/bin/sh
mkdir -p META-INF/com/android; cp "$T/keys/release.x509.pem" META-INF/com/android/otacert
unzip -p "$4" IMAGES/product.img > product.img; cp "$4" "$T/last.zip"; zip -q -r "$5" META-INF product.img
EOF
printf '#!/bin/sh\necho "Signer #1"; cat "$T/vince.pem"\n' > bin/apksigner
[ -n "$(command -v java)" ] || printf '#!/bin/sh\n' > bin/java
chmod +x tools/bin/* bin/*
export PATH=$work/bin:$PATH T=$work

echo sh > build/SYSTEM/bin/sh
echo app > build/PRODUCT/priv-app/Vince/Vince.apk
echo xml > build/PRODUCT/etc/permissions/a.xml
echo hal > build/VENDOR/bin/hw/hal
echo secret > build/VENDOR/secret
for i in system product vendor; do echo $i > build/IMAGES/$i.img; done
echo map > build/IMAGES/product.map
printf '%s\n' 'product/etc 0 0 755 selabel=u:object_r:system_file:s0 capabilities=0x0' 'product/etc/permissions 0 0 755 selabel=u:object_r:system_file:s0 capabilities=0x0' \
    'product/etc/permissions/a.xml 0 0 644 selabel=u:object_r:system_file:s0 capabilities=0x0' > build/META/product_filesystem_config.txt
(cd build && zip -q -r ../signed.zip .)

# What the phone says: one folder and one file are closed to the shell user.
fresh() {
    (cd build && sha256sum SYSTEM/bin/sh PRODUCT/priv-app/Vince/Vince.apk PRODUCT/etc/permissions/a.xml) |
        sed 's/  SYSTEM/  \/system/; s/  PRODUCT/  \/product/' > list/system.sum
    printf 'closed  /vendor/bin/hw\nclosed  /vendor/secret\nlink  /system/etc -> /x\n' >> list/system.sum
}
run() {
    openssl dgst -sha256 -sign "${1:-vince}.key" -out list/system.sig list/system.sum
    rm -f out.zip
    "$add" signed.zip tools keys list out.zip > log 2>&1
}
refused() { local m=$1; shift; ! run "$@" || die "accepted: $m"; grep -q "$m" log || { cat log; die "other error: $m"; }; [ ! -e out.zip ] || die "zip in spite of: $m"; fresh; }

fresh
run || { cat log; die "a good list"; }
unzip -p out.zip product.img | grep -aq 'closed  /vendor/secret' || die "the list is not in the image"
unzip -p last.zip META/product_filesystem_config.txt > config
[ "$(grep -c '^product/etc/vince' config)" = 3 ] || die "owner and mode are not noted"
grep -q '^product/etc/vince/system.sig 0 0 644 selabel=u:object_r:system_file:s0' config || die "wrong mode"
grep -q '^product/etc/vince 0 0 755 ' config || die "wrong mode of the folder"
[ -z "$(find . -maxdepth 1 -name 'work.*')" ] || die "files left over"

# Not every build has the map.
cp signed.zip full.zip; zip -q -d signed.zip IMAGES/product.map
run || { cat log; die "a build without product.map"; }
mv full.zip signed.zip

refused "not signed with the key of Vince" other
echo "$(printf 'a%.0s' {1..64})  /product/priv-app/Phonesky/Phonesky.apk" >> list/system.sum
refused "only on the phone: /product/priv-app/Phonesky/Phonesky.apk"
sed -i '/a\.xml/d' list/system.sum
refused "only in the build: /product/etc/permissions/a.xml"
sed -i '/bin\/sh/s/^.\{8\}/00000000/' list/system.sum
refused "exactly this build"
touch touch-system
refused "another image changed too"
rm touch-system
echo old > out.zip
! "$add" signed.zip tools keys list out.zip > log 2>&1 && grep -q "exists already" log && [ "$(cat out.zip)" = old ] || die "an old zip was overwritten"
echo ok
