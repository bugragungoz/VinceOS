#!/bin/bash
# The patches of the calculator, the calendar and the phone app call code from src/ by name and type. A call that does
# not match ends the app when it gets there, and no compiler sees it. This compiles src/ and looks up every call.
# Usage: rom/test/added-code.sh                     the sources
#        rom/test/added-code.sh APP PATCHED.apk     also a finished APK: all calls are in it, and the code for them
# Needs a JDK, and ANDROID_HOME with platform 36, for an APK also build tools.
set -euo pipefail
export LC_ALL=C
[ $# = 0 ] || [ $# = 2 ] || { sed -n '4,6s/^# //p' "$0"; exit 2; }
apk=''; [ $# = 0 ] || apk=$(cd "$(dirname "$2")" && pwd)/$(basename "$2")
cd "$(dirname "$0")/../.."
jar=${ANDROID_HOME:-}/platforms/android-36/android.jar
command -v javac > /dev/null && [ -f "$jar" ] || { [ -z "${CI:-}$apk" ] || { echo "error: no JDK or platform 36" >&2; exit 1; }; echo "skipped: no JDK or platform 36"; exit 0; }
t=$(mktemp -d); trap 'rm -rf "$t"' EXIT
fail() { echo "failed: $*" >&2; exit 1; }

# Every use of the added code in the patches of an app, one per line: Lvince/Pads;->setUp(Landroid/app/Activity;)V
uses() {
    grep -h '^+' "$1"/patches/*.patch | tr -d '\r' | grep -oE 'Lvince/[A-Za-z0-9_/$]+;->[A-Za-z0-9_$<>]+(\([^)]*\)|:)[^ ,}]+' | sort
}

for app in ${1:-calculator calendar dialer}; do
    uses "$app" > "$t/uses"
    [ -s "$t/uses" ] || fail "$app: no use of the added code in the patches"
    mkdir "$t/$app"
    find "$app/src" "$app/stubs" -name '*.java' 2>/dev/null > "$t/sources" || true
    javac -nowarn -encoding UTF-8 --release 17 -cp "$jar" -d "$t/$app" "@$t/sources" 2> "$t/log" || fail "$app: $(cat "$t/log")"
    # Public and static only: the calls come from another package and have no object.
    (cd "$t/$app" && find vince -name '*.class' -print0 | xargs -0 javap -public -s) | tr -d '\r' | awk '
        /^[^ ].*(class|interface) / {
            match($0, /(class|interface) [^ <{]+/); name = substr($0, RSTART, RLENGTH); sub(/.* /, "", name); gsub(/\./, "/", name)
            open = /^public /; next }
        /^  [^ ].*;$/ { member = $0; next }
        /^    descriptor: / {
            if (!open || member !~ / static /) next
            method = sub(/\(.*/, "", member); sub(/;$/, "", member); sub(/.* /, "", member)
            print "L" name ";->" member (method ? "" : ":") $2 }' | sort -u > "$t/has"
    lost=$(sort -u "$t/uses" | comm -23 - "$t/has")
    [ -z "$lost" ] || fail "$app: not in src, or not public and static: $lost"
    echo "ok: $app, $(wc -l < "$t/uses") uses of $(sort -u "$t/uses" | wc -l) members"
done
[ -n "$apk" ] || exit 0

tools=$(ls -d "$ANDROID_HOME"/build-tools/3[6-9]* | sort -V | tail -1)
mkdir "$t/apk"
unzip -q "$apk" 'classes*.dex' -d "$t/apk"
[ "$(find "$t/apk" -name '*.dex' | wc -l)" = 2 ] || fail "$2: expected the code of the app and the added code"
"$tools/dexdump" "$t/apk/classes2.dex" | tr -d '\r' | sed -n "s/^ *#[0-9]* *: (in \(Lvince\/.*;\))$/\1/p; s/^ *name *: '\(.*\)'$/\1/p; s/^ *type *: '\(.*\)'$/\1/p" |
    awk '/^Lvince\/.*;$/ && state != 2 { c = $0; state = 1; next } state == 1 { n = $0; state = 2; next } state == 2 { print c "->" n ($0 ~ /^\(/ ? "" : ":") $0; state = 0 }' | sort -u > "$t/has"
lost=$(sort -u "$t/uses" | comm -23 - "$t/has")
[ -z "$lost" ] || fail "$2: the added code lacks $lost"
# dexdump writes Lvince/Pads;.setUp:(...)V for the same thing.
"$tools/dexdump" -d "$t/apk/classes.dex" | tr -d '\r' | grep -oE 'Lvince/[A-Za-z0-9_/$]+;\.[A-Za-z0-9_$<>]+:[^ ]+' |
    sed 's/;\./;->/; s/:(/(/' | sort > "$t/calls" || true
diff "$t/uses" "$t/calls" || fail "$2: its calls are not those of the patches"
echo "ok: all calls are in $(basename "$2")"
