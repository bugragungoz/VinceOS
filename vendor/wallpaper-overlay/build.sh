#!/usr/bin/env bash
# Builds the overlay with the default wallpaper. The one of the ROM is 1920 pixels high, the screen 2160.
# Usage: vendor/wallpaper-overlay/build.sh android.jar OUT_DIR
# Needs aapt2 in PATH. The APK comes out unsigned.
set -euo pipefail
[ $# = 2 ] || { sed -n '2,4s/^# //p' "$0"; exit 2; }
here=$(cd "$(dirname "$0")" && pwd)
jar=$1
mkdir -p "$2"; out=$(cd "$2" && pwd)
work=$(mktemp -d); trap 'rm -rf "$work"' EXIT

mkdir -p "$work/res/drawable-xxhdpi"
cp "$here/default_wallpaper.jpg" "$work/res/drawable-xxhdpi/"
cat > "$work/AndroidManifest.xml" <<EOF
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="vince.wallpaper"
    android:versionCode="1" android:versionName="1">
    <uses-sdk android:minSdkVersion="36" android:targetSdkVersion="36" />
    <application android:hasCode="false" />
    <overlay android:targetPackage="android"
        android:isStatic="true" android:priority="10" />
</manifest>
EOF
aapt2 compile --dir "$work/res" -o "$work/res.zip"
aapt2 link -I "$jar" --manifest "$work/AndroidManifest.xml" -o "$out/vince.wallpaper.apk" "$work/res.zip"
aapt2 dump resources "$out/vince.wallpaper.apk" | grep -A1 drawable/default_wallpaper | grep -q xxhdpi
echo "$out/vince.wallpaper.apk"
