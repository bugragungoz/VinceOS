#!/usr/bin/env bash
# Usage: build.sh STOCK_CALCULATOR.apk SMALI_DIR OUT.apk
# SMALI_DIR holds smali.jar and baksmali.jar (3.0.10, fat-release). The APK comes out aligned and unsigned.
set -euo pipefail
export LC_ALL=C

die() { echo "error: $*" >&2; exit 1; }
[ $# = 3 ] || die "usage: build.sh STOCK_CALCULATOR.apk SMALI_DIR OUT.apk"

here=$(cd "$(dirname "$0")" && pwd)
smali=$(cd "$2" && pwd)
out=$(cd "$(dirname "$3")" && pwd)/$(basename "$3")
sdk=${ANDROID_HOME:?set ANDROID_HOME}
tools=$(ls -d "$sdk"/build-tools/3[5-9]* | sort -V | tail -1)
android=$(ls "$sdk"/platforms/android-3[6-9]*/android.jar | sort -V | head -1)

work=$(mktemp -d)
trap 'cd / && rm -rf "$work"' EXIT
cp -r "$here/src" "$here/stubs" "$work"
cp "$1" "$work/raw.apk"
cp "$android" "$work/android.jar"
cd "$work"

unzip -l raw.apk | grep -q ' classes2\.dex$' && die "already patched, or more than one dex"
unzip -q raw.apk classes.dex
java -Dline.separator=$'\n' -jar "$smali/baksmali.jar" d classes.dex -a 36 -o smali
for p in "$here"/patches/*.patch; do
    patch -d smali -p1 --forward --fuzz=0 --no-backup-if-mismatch -s < "$p" || die "$(basename "$p") does not apply"
done
java -jar "$smali/smali.jar" a smali -a 29 -o classes.dex

case $(uname -s) in MINGW*|MSYS*|CYGWIN*) sep=";" ;; *) sep=":" ;; esac
mkdir stub-classes classes dex
find stubs -name '*.java' > stubs.txt
find src -name '*.java' > src.txt
javac -nowarn -encoding UTF-8 --release 17 -cp android.jar -d stub-classes @stubs.txt
javac -nowarn -encoding UTF-8 --release 17 -cp "android.jar${sep}stub-classes" -d classes @src.txt
find classes -name '*.class' > classes.txt
java -cp "$tools/lib/d8.jar" com.android.tools.r8.D8 --release --min-api 36 --lib android.jar \
    --classpath stub-classes --output dex @classes.txt
mv dex/classes.dex classes2.dex

touch -d '2009-01-01 00:00:00' classes.dex classes2.dex
"$tools/aapt" remove raw.apk classes.dex
"$tools/aapt" add -0 "" raw.apk classes.dex classes2.dex > /dev/null
"$tools/zipalign" -f -P 16 4 raw.apk "$out"
