#!/bin/bash
# Builds one resource overlay per app from PACKAGE.xml, with the Turkish texts the app lacks.
# Usage: translations/build.sh android.jar OUT_DIR
# Needs aapt2 in PATH. The APKs come out unsigned.
set -euo pipefail
jar=$(realpath "$1"); mkdir -p "$2"; out=$(cd "$2" && pwd); cd "$(dirname "$0")"
work=$(mktemp -d "$out/work.XXXXXX"); trap 'rm -rf "$work"' EXIT

build() {
    local pkg=$1 d=$work/$1
    mkdir -p "$d/res/values-tr"
    cp "$pkg.xml" "$d/res/values-tr/strings.xml"
    # Below target 29 Android lets a preinstalled overlay replace any text, not only those the app marked.
    cat > "$d/AndroidManifest.xml" <<EOF
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="$pkg.turkish"
    android:versionCode="1" android:versionName="1">
    <uses-sdk android:minSdkVersion="28" android:targetSdkVersion="28" />
    <application android:hasCode="false" />
    <overlay android:targetPackage="$pkg" android:isStatic="true" android:priority="10" />
</manifest>
EOF
    aapt2 compile --dir "$d/res" -o "$d/res.zip"
    # Without --no-resource-removal aapt2 drops every text that has no default language.
    aapt2 link --auto-add-overlay --no-resource-removal -I "$jar" --manifest "$d/AndroidManifest.xml" \
        -o "$out/$pkg.turkish.apk" "$d/res.zip"
    [ "$(aapt2 dump resources "$out/$pkg.turkish.apk" | grep -c '^ *(tr) ')" = "$(grep -cE '<(string|plurals) ' "$pkg.xml")" ] ||
        { echo "$pkg: texts are missing from the APK" >&2; return 1; }
}

# By process id: "jobs -p" leaves out a build that already failed.
builds=()
for f in *.xml; do build "${f%.xml}" & builds+=($!); done
for b in "${builds[@]}"; do wait "$b"; done
