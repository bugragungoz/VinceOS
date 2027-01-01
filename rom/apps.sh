#!/bin/bash
# Downloads the apps the ROM carries, checks them and lays them out for rom/build.sh.
# Usage: rom/apps.sh OUT_DIR
# The files stay exactly as their authors released them, so updates from the same source install normally.
# Needs curl and unzip.
set -euo pipefail

[ $# = 1 ] || { sed -n '3s/^# //p' "$0"; exit 2; }
die() { echo "error: $*" >&2; exit 1; }
mkdir -p "$1"; cd "$1"

# folder, SHA-256, address; a short one is at https://github.com/
list='
Shizuqu 34d65c6af8152be327f218edec49fc9d1f6fb390f542274e6eb2a576099a62c9 bugragungoz/shizuqu/releases/download/v13.7.0/Shizuqu-v13.7.0.apk
SDMaid 547dc9a0d4c03c83a7d2e62eaa8e537338858c9e76cbf69715b3ad811ddaaf39 d4rken-org/sdmaid-se/releases/download/v2.3.0-rc0/eu.darken.sdmse-v2.3.0-rc0-20300000-FOSS-RELEASE.apk
MaterialFiles 2fe900bf43d725b655008d438f5ca46d0da0f301e3784403b5b96c3fc2df6e8a zhanghai/MaterialFiles/releases/download/v1.7.5/app-release-fdroid.apk
GrapheneCamera 7fe4c474a1ce162f0d508191d359e77ec7d18fa435fd6976f65363343e3611ef GrapheneOS/Camera/releases/download/95/Camera-95.apk
IRBlaster 4485db6f8f9aa7b38463336afd0291880efdcfb1be592807d4f3e27d0a7e38dd iodn/android-ir-blaster/releases/download/v3.5.0/irblaster-arm64-v8a-release.apk
VLC bea9ea0cdecfd8f461ef305d2afe5d1ac1459cfb9156acce2f615788a486de74 https://get.videolan.org/vlc-android/3.7.1/VLC-Android-3.7.1-arm64-v8a.apk
LocalSend 9e392521bab55d38a893b506da66700a5712b874fea63182932ed0b8aa8ccf2d localsend/localsend/releases/download/v1.19.1/LocalSend-1.19.1-android-arm64v8.apk
'
# build.sh takes every folder it finds. An app that has left the list or has a new name would stay in the ROM.
for d in */; do
    [ ! -d "$d" ] || grep -q "^${d%/} " <<< "$list" || die "$1/${d%/} is not in the list of apps, remove it"
done
while read -r name sum path; do
    [ -n "$name" ] || continue
    apk=$name/$name.apk
    mkdir -p "$name"
    [[ $path = https://* ]] || path=https://github.com/$path
    if ! echo "$sum  $apk" | sha256sum -c --status 2>/dev/null; then
        curl -fsSL --retry 3 -o "$apk.part" "$path"
        echo "$sum  $apk.part" | sha256sum -c --status || die "$name does not have the expected SHA-256"
        mv "$apk.part" "$apk"
    fi
    # Android unpacks compressed libraries only for apps outside the system. Those of these three are compressed.
    case $name in Shizuqu | MaterialFiles | VLC)
        rm -rf "${name:?}/lib"
        mkdir -p "$name/lib/arm64"
        unzip -qqj "$apk" 'lib/arm64-v8a/*.so' -d "$name/lib/arm64"
    esac
    echo "$name"
done <<< "$list"
