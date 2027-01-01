#!/usr/bin/env bash
# Runs the recording test, then builds the fake call app.
# Usage: test/build.sh OUT.apk   (signed with a throwaway key)
set -euo pipefail
[ $# = 1 ] || { echo "usage: test/build.sh OUT.apk" >&2; exit 1; }

here=$(cd "$(dirname "$0")" && pwd)
out=$(cd "$(dirname "$1")" && pwd)/$(basename "$1")
sdk=${ANDROID_HOME:-${LOCALAPPDATA:+$LOCALAPPDATA/Android/Sdk}}
sdk=$(cd "${sdk:-$HOME/Android/Sdk}" && pwd)
tools=$(ls -d "$sdk"/build-tools/3[5-9]* | sort -V | tail -1)
android=$(ls "$sdk"/platforms/android-3[6-9]*/android.jar | sort -V | head -1)

"$here/recording/run.sh" "$android"

work=$(mktemp -d)
trap 'cd / && rm -rf "$work"' EXIT
cp -r "$here/src" "$here/AndroidManifest.xml" "$work"
cp "$android" "$work/android.jar"
cd "$work"

find src -name '*.java' > sources.txt
javac -nowarn -encoding UTF-8 --release 17 -cp android.jar -d classes @sources.txt
find classes -name '*.class' > classes.txt
java -cp "$tools/lib/d8.jar" com.android.tools.r8.D8 --release --min-api 36 --lib android.jar --output . @classes.txt
"$tools/aapt2" link -I android.jar --manifest AndroidManifest.xml -o test.apk
"$tools/aapt" add test.apk classes.dex > /dev/null
"$tools/zipalign" -f 4 test.apk aligned.apk
jdk=$(java -XshowSettings:properties -version 2>&1 | sed -n 's/^ *java\.home = //p' | tr -d '\r')
"$jdk/bin/keytool" -genkeypair -keystore key.p12 -storetype PKCS12 -storepass android -alias test -keyalg RSA -dname CN=test > /dev/null 2>&1
java -jar "$tools/lib/apksigner.jar" sign --ks key.p12 --ks-pass pass:android --out signed.apk aligned.apk 2> /dev/null
cp signed.apk "$out"
