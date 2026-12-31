#!/usr/bin/env bash
# Builds the folder picker. Usage: folders/build.sh OUT.apk
# Needs ANDROID_HOME with platform 36 and build tools, and Java 17 or later. The APK comes out aligned and unsigned;
# it works only with the platform key of the ROM.
set -euo pipefail
export LC_ALL=C

die() { echo "error: $*" >&2; exit 1; }
[ $# = 1 ] || { sed -n '2,4s/^# //p' "$0"; exit 2; }
here=$(cd "$(dirname "$0")" && pwd)
mkdir -p "$(dirname "$1")"; out=$(cd "$(dirname "$1")" && pwd)/$(basename "$1")
sdk=${ANDROID_HOME:?set ANDROID_HOME}
tools=$(ls -d "$sdk"/build-tools/3[6-9]* | sort -V | tail -1)
android=$sdk/platforms/android-36/android.jar
[ -f "$android" ] || die "platform 36 is missing"

work=$(mktemp -d)
trap 'cd / && rm -rf "$work"' EXIT
cp -r "$here/src" "$here/res" "$here/test" "$here/AndroidManifest.xml" "$work"
cp "$android" "$work/android.jar"
cd "$work"

mkdir test-classes classes dex gen
javac -encoding UTF-8 --release 17 -d test-classes src/vince/folders/FolderId.java test/FolderIdTest.java
java -cp test-classes vince.folders.FolderIdTest

"$tools/aapt2" compile --dir res -o res.zip
"$tools/aapt2" link -I android.jar --manifest AndroidManifest.xml --java gen -o raw.apk res.zip
find src gen -name '*.java' > sources.txt
javac -nowarn -encoding UTF-8 --release 17 -cp android.jar -d classes @sources.txt
find classes -name '*.class' > classes.txt
java -cp "$tools/lib/d8.jar" com.android.tools.r8.D8 --release --min-api 36 --lib android.jar --output dex @classes.txt
touch -d @1230768000 dex/classes.dex
(cd dex && TZ=UTC zip -q -X ../raw.apk classes.dex) 2>/dev/null || jar uf raw.apk -C dex classes.dex
"$tools/zipalign" -f -p 4 raw.apk aligned.apk
cp aligned.apk "$out"
echo "$out"
