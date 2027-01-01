#!/usr/bin/env bash
# Usage: build.sh STOCK_DIALER.apk SMALI_DIR OUT.apk
# SMALI_DIR holds smali.jar and baksmali.jar (3.0.10, fat-release).
set -euo pipefail
export LC_ALL=C

die() { echo "error: $*" >&2; exit 1; }
[ $# = 3 ] || die "usage: build.sh STOCK_DIALER.apk SMALI_DIR OUT.apk"

here=$(cd "$(dirname "$0")" && pwd)
[ -f "$1" ] || die "no such file: $1"
stock=$(cd "$(dirname "$1")" && pwd)/$(basename "$1")
smali=$(cd "$2" && pwd)
out=$(cd "$(dirname "$3")" && pwd)/$(basename "$3")

sdk=${ANDROID_HOME:-${LOCALAPPDATA:+$LOCALAPPDATA/Android/Sdk}}
sdk=${sdk:-$HOME/Android/Sdk}
[ -d "$sdk" ] || die "Android SDK not found, set ANDROID_HOME"
sdk=$(cd "$sdk" && pwd)
tools=$(ls -d "$sdk"/build-tools/3[5-9]* | sort -V | tail -1)
android=$(ls "$sdk"/platforms/android-3[6-9]*/android.jar | sort -V | head -1)

work=$(mktemp -d)
trap 'cd / && rm -rf "$work"' EXIT
cp -r "$here/src" "$here/stubs" "$here/tools" "$here/test/unit" "$work"
cp "$stock" "$work/stock.apk"
cp "$android" "$work/android.jar"
cd "$work"

unzip -l stock.apk classes2.dex > /dev/null && die "already patched, or more than one dex"
unzip -q stock.apk classes.dex AndroidManifest.xml

# The added code names resources of the app by number. Another build of the app can have other numbers.
"$tools/aapt2" dump resources stock.apk > resources.txt
while read -r id name; do
    grep -qE "resource $id $name( |\$)" resources.txt || die "$id is not $name in this app, correct the numbers in src"
done <<'EOF'
0x7f090089 id/bottom_nav_bar
0x7f09019f id/fragment_container
0x7f090404 id/voicemail_tab
0x7f09008b id/bottom_nav_item_text
0x7f0c0028 layout/bottom_nav_item
0x7f110386 string/tab_title_call_history
0x7f08015d drawable/quantum_ic_mic_vd_theme_24
0x7f08016a drawable/quantum_ic_play_arrow_vd_theme_24
0x7f080160 drawable/quantum_ic_pause_vd_theme_24
0x7f08004f drawable/abc_ic_menu_share_mtrl_alpha
EOF

echo "patching"
java -Dline.separator=$'\n' -jar "$smali/baksmali.jar" d classes.dex -a 36 -o smali
for p in "$here"/patches/*.patch; do
    patch -d smali -p1 --forward --fuzz=0 --no-backup-if-mismatch -s < "$p" ||
        die "$(basename "$p") does not apply, the ROM's Dialer has changed"
done
java tools/AddQueries.java AndroidManifest.xml vince.hub
java -jar "$smali/smali.jar" a smali -a 29 -o classes.dex

echo "compiling"
case $(uname -s) in MINGW*|MSYS*|CYGWIN*) sep=";" ;; *) sep=":" ;; esac
mkdir stub-classes classes test-classes dex
find stubs -name '*.java' > stubs.txt
find src -name '*.java' > src.txt
javac -nowarn -encoding UTF-8 --release 17 -cp android.jar -d stub-classes @stubs.txt
javac -nowarn -encoding UTF-8 --release 17 -cp "android.jar${sep}stub-classes" -d classes @src.txt
javac -nowarn -encoding UTF-8 --release 17 -cp "android.jar${sep}classes" -d test-classes unit/RecordingTest.java
java -cp "test-classes${sep}classes${sep}android.jar" vince.dialer.RecordingTest
find classes -name '*.class' > classes.txt
java -cp "$tools/lib/d8.jar" com.android.tools.r8.D8 --release --min-api 36 --lib android.jar \
    --classpath stub-classes --output dex @classes.txt
mv dex/classes.dex classes2.dex

echo "packaging"
cp stock.apk raw.apk
touch -d '2009-01-01 00:00:00' classes.dex classes2.dex AndroidManifest.xml
"$tools/aapt" remove raw.apk classes.dex AndroidManifest.xml
"$tools/aapt" add -0 "" raw.apk AndroidManifest.xml classes.dex classes2.dex > /dev/null
"$tools/zipalign" -f -P 16 4 raw.apk aligned.apk

# Move the stock signing block over: package identity comes from its certificate.
u32() { od -An -tu4 -j "$2" -N4 "$1" | tr -d ' '; }
directory() { # offset of the zip central directory; neither file has a zip comment
    [ "$(tail -c 22 "$1" | od -An -tx1 -N4 | tr -d ' ')" = 504b0506 ] || die "unexpected zip layout: $1"
    u32 "$1" $(($(wc -c < "$1") - 6))
}
at=$(directory stock.apk)
[ "$(head -c "$at" stock.apk | tail -c 16)" = "APK Sig Block 42" ] || die "stock APK has no signing block"
size=$(($(u32 stock.apk $((at - 24))) + 8))
head -c "$at" stock.apk | tail -c "$size" > block
at=$(directory aligned.apk)
moved=$((at + size))
{
    head -c "$at" aligned.apk
    cat block
    tail -c +$((at + 1)) aligned.apk | head -c -6
    printf "$(printf '\\x%02x\\x%02x\\x%02x\\x%02x' $((moved & 255)) $((moved >> 8 & 255)) $((moved >> 16 & 255)) $((moved >> 24 & 255)))"
    printf '\0\0'
} > out.apk
unzip -tq out.apk > /dev/null
cp out.apk "$out"
sha256sum "$out"
