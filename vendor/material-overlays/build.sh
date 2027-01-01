#!/usr/bin/env bash
# Builds the overlays that give older system apps Material 3 colours from the wallpaper.
# Usage: vendor/material-overlays/build.sh android.jar OUT_DIR
# Needs aapt2 in PATH. The APKs come out unsigned.
set -euo pipefail
[ $# = 2 ] || { sed -n '2,4s/^# //p' "$0"; exit 2; }
here=$(cd "$(dirname "$0")" && pwd)
jar=$1; mkdir -p "$2"; out=$(cd "$2" && pwd)
work=$(mktemp -d); trap 'rm -rf "$work"' EXIT

while read -r dirs pkg extra; do
    name=${dirs%%,*}
    d=$work/$name; mkdir -p "$d"
    cat > "$d/AndroidManifest.xml" <<EOF
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="vince.material.$name"
    android:versionCode="5" android:versionName="5">
    <uses-sdk android:minSdkVersion="36" android:targetSdkVersion="36" />
    <application android:hasCode="false" />
    <overlay android:targetPackage="$pkg" $extra
        android:isStatic="true" android:priority="10" />
</manifest>
EOF
    zips=()
    for dir in ${dirs//,/ }; do
        [ -d "$here/$dir" ] || continue
        aapt2 compile --dir "$here/$dir" -o "$d/$dir.zip"
        zips+=("$d/$dir.zip")
    done
    aapt2 link --no-resource-removal -I "$jar" --manifest "$d/AndroidManifest.xml" -o "$out/vince.material.$name.apk" "${zips[@]}"
    echo "$out/vince.material.$name.apk"
done < <(grep -v "^#" "$here/list")
