#!/usr/bin/env bash
# Puts everything from this repo into a synced LineageOS tree. Safe to run again.
# Usage: rom/source/apply.sh ANDROID_TREE APPS_DIR VINCE_APK
# APPS_DIR is the output of rom/apps.sh. VINCE_APK is app/ built and signed with your key.
set -euo pipefail

die() { echo "error: $*" >&2; exit 1; }
command -v zip > /dev/null || die "zip is missing"
[ $# = 3 ] || { sed -n '3,4s/^# //p' "$0"; exit 2; }
[ -d "$1/.repo" ] || die "$1 is not an Android tree"
top=$(cd "$1" && pwd)
here=$(cd "$(dirname "$0")" && pwd)
repo=$(cd "$here/../.." && pwd)
apps=$(cd "$2" && pwd)
[ -f "$3" ] || die "no such file: $3"
vince=$(cd "$(dirname "$3")" && pwd)/$(basename "$3")

for a in Shizuqu SDMaid MaterialFiles GrapheneCamera IRBlaster VLC LocalSend; do
    [ -s "$apps/$a/$a.apk" ] || die "$a is missing in $2, run rom/apps.sh"
done
for a in Shizuqu MaterialFiles VLC; do
    [ -n "$(ls "$apps/$a/lib/arm64")" ] || die "the libraries of $a are missing in $2, run rom/apps.sh"
done
unzip -p "$vince" AndroidManifest.xml | tr -d '\0' | grep -aF vince.hub.MainActivity > /dev/null || die "$3 is not Vince"
grep -aqF 'APK Sig Block 42' "$vince" || die "$3 is not signed"

# project folder: its pinned commit
pinned() { cat "$repo/notes/source/vince.xml" "$here/pins.xml" | sed -n "s|.* path=\"$1\" .* revision=\"\([0-9a-f]*\)\".*|\1|p"; }

# project folder, patches...
# git apply is all or nothing: a patch that does not fit leaves the project unchanged.
apply() {
    local dir=$top/$1 commit sum p
    commit=$(pinned "$1")
    shift
    [ ${#commit} = 40 ] || die "no pinned commit for $dir"
    [ -d "$dir" ] || die "$dir is missing, run repo sync"
    for p; do [ -s "$p" ] || die "no such patch: $p"; done
    sum=$(cat "$@" | sha256sum | cut -d ' ' -f 1)
    [ "$(git -C "$dir" rev-parse HEAD)" = "$commit" ] || die "$dir is not at $commit"
    git -C "$dir" diff --quiet || die "$dir has local changes"
    if ! git -C "$dir" diff --cached --quiet; then
        [ "$(git -C "$dir" config vince.applied || true)" = "$sum $(git -C "$dir" write-tree)" ] ||
            die "$dir has other changes. To drop them: git -C '$dir' reset --hard"
        echo "$# patches already in $dir"
        return
    fi
    cat "$@" | git -C "$dir" apply --index || die "a patch does not fit $dir"
    git -C "$dir" config vince.applied "$sum $(git -C "$dir" write-tree)"
    echo "$# patches  $dir"
}

p=$here/patches
apply build/make "$top"/vince-manifesto/build/make/*.patch
apply device/xiaomi/mithorium-common "$p"/mithorium-common/*.patch
apply device/xiaomi/vince "$p"/vince/*.patch
apply frameworks/av "$p"/fixes-av/*.patch
apply frameworks/base "$p"/systemui/*.patch "$p"/fixes-base/*.patch
apply frameworks/native "$p"/fixes-native/*.patch
apply packages/apps/Launcher3 "$p"/launcher3/*.patch
apply kernel/xiaomi/msm8953 "$repo"/kernel/patches/*.patch

# vendor/vince is made new every time.
new=$top/vendor/vince.new
rm -rf "$new"
cp -r "$here/vendor-vince" "$new"
cp "$repo/kernel/vince.config" "$repo/vendor/init.vince.power.rc" "$repo"/system/* "$new/"
mkdir -p "$new/apps/Vince"
for a in Shizuqu SDMaid MaterialFiles GrapheneCamera IRBlaster VLC LocalSend; do cp -r "$apps/$a" "$new/apps/"; done
cp "$vince" "$new/apps/Vince/Vince.apk"
cp -r "$repo/folders" "$new/folders"
rm -r "$new/folders/test" "$new/folders/build.sh"

# package, minimum and target SDK, attributes of <overlay>, resource file, folder and name for it
overlay() {
    local d=$new/overlays/$1
    mkdir -p "$d/res/$5"
    cp "$4" "$d/res/$5/$6"
    cat > "$d/AndroidManifest.xml" <<EOF
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="$1"
    android:versionCode="1" android:versionName="1">
    <uses-sdk android:minSdkVersion="$2" android:targetSdkVersion="$2" />
    <application android:hasCode="false" />
    <overlay $3 android:isStatic="true" android:priority="10" />
</manifest>
EOF
}
# Fixed times, so the file is the same every time.
cp -r "$repo/vendor/bootanimation" "$new/bootanimation"
find "$new/bootanimation" -exec touch -d @1230768000 {} +
(cd "$new/bootanimation" && TZ=UTC zip -q -0 -X -D ../bootanimation.zip desc.txt part*/*.png)
rm -r "$new/bootanimation"
overlay vince.launcher.hide 36 'android:targetPackage="com.android.launcher3"' \
    "$repo/vendor/launcher-overlay/config.xml" values config.xml
mkdir -p "$new/overlays/vince.launcher.hide/res/xml"
cp "$repo/vendor/launcher-overlay/home.xml" "$new/overlays/vince.launcher.hide/res/xml/default_workspace_5x5.xml"
overlay vince.wallpaper 36 'android:targetPackage="android"' \
    "$repo/vendor/wallpaper-overlay/default_wallpaper.jpg" drawable-xxhdpi default_wallpaper.jpg
overlay vince.wifi.mac 36 'android:targetPackage="com.android.wifi.resources" android:targetName="WifiCustomization"' \
    "$repo/vendor/wifi-overlay/config.xml" values config.xml
while read -r dirs pkg extra; do
    n=vince.material.${dirs%%,*}
    for d in ${dirs//,/ }; do
        [ ! -d "$repo/vendor/material-overlays/$d" ] || (cd "$repo/vendor/material-overlays/$d" && find . -type f) |
            while read -r f; do
                overlay "$n" 36 "android:targetPackage=\"$pkg\" $extra" \
                    "$repo/vendor/material-overlays/$d/$f" "$(dirname "$f")" "$(basename "$f")"
            done
    done
    cat >> "$new/Android.bp" <<EOF

runtime_resource_overlay {
    name: "$n",
    manifest: "overlays/$n/AndroidManifest.xml",
    resource_dirs: ["overlays/$n/res"],
    sdk_version: "current",
    product_specific: true,
}
EOF
done < <(grep -v '^#' "$repo/vendor/material-overlays/list")
for f in "$repo"/translations/*.xml; do
    pkg=$(basename "$f" .xml)
    # Below target 29 Android lets a preinstalled overlay replace any text, not only those the app marked.
    overlay "$pkg.turkish" 28 "android:targetPackage=\"$pkg\"" "$f" values-tr strings.xml
    cat >> "$new/Android.bp" <<EOF

runtime_resource_overlay {
    name: "$pkg.turkish",
    manifest: "overlays/$pkg.turkish/AndroidManifest.xml",
    resource_dirs: ["overlays/$pkg.turkish/res"],
    sdk_version: "current",
    min_sdk_version: "28",
    product_specific: true,
}
EOF
done
rm -rf "$top/vendor/vince"
mv "$new" "$top/vendor/vince"
echo "done"
