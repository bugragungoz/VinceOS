#!/usr/bin/env bash
# Builds the overlay that turns on random MAC addresses for Wi-Fi connections.
# Usage: vendor/wifi-overlay/build.sh android.jar OUT_DIR
# Needs aapt2 in PATH. The APK comes out unsigned.
set -euo pipefail
[ $# = 2 ] || { sed -n '2,4s/^# //p' "$0"; exit 2; }
here=$(cd "$(dirname "$0")" && pwd)
jar=$1
mkdir -p "$2"; out=$(cd "$2" && pwd)
work=$(mktemp -d); trap 'rm -rf "$work"' EXIT

mkdir -p "$work/res/values"
cp "$here/config.xml" "$work/res/values/"
cat > "$work/AndroidManifest.xml" <<EOF
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="vince.wifi.mac"
    android:versionCode="1" android:versionName="1">
    <uses-sdk android:minSdkVersion="36" android:targetSdkVersion="36" />
    <application android:hasCode="false" />
    <overlay android:targetPackage="com.android.wifi.resources" android:targetName="WifiCustomization"
        android:isStatic="true" android:priority="10" />
</manifest>
EOF
aapt2 compile --dir "$work/res" -o "$work/res.zip"
aapt2 link -I "$jar" --manifest "$work/AndroidManifest.xml" -o "$out/vince.wifi.mac.apk" "$work/res.zip"
aapt2 dump resources "$out/vince.wifi.mac.apk" | grep -A1 connected_mac_randomization | grep -q true
echo "$out/vince.wifi.mac.apk"
