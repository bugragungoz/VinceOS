#!/bin/bash
# Looks for broken placeholders and quotes in translations/. translations/build.sh finds broken XML.
# Usage: rom/test/translations.sh            the texts alone
#        rom/test/translations.sh APK_DIR    also against the English texts of the apps, named PACKAGE.apk; needs aapt2
set -euo pipefail
apks=''; [ $# = 0 ] || apks=$(cd "$1" && pwd)
cd "$(dirname "$0")/../../translations"
t=$(mktemp -d); trap 'rm -rf "$t"' EXIT
failed=0
bad() { echo "WRONG $*"; failed=1; }
valid='%%|%([0-9]+[$])?[-,+0.]*[0-9]*([.][0-9]+)?[sdf]'

for f in *.xml; do
    # One text per line: name, for plurals also the quantity, then the text.
    tr -d '\r' < "$f" | tr '\n' ' ' | sed -E 's/<!--([^-]|-[^-])*-->//g; s/<(string|plurals|item|string-array) /\n&/g' | awk '
        function attribute(a) { return match($0, a "=\"[^\"]*\"") ? substr($0, RSTART + length(a) + 2, RLENGTH - length(a) - 3) : "" }
        /^<(plurals|string-array) / { group = attribute("name"); next }
        /^<(string|item) / { name = /^<string / ? attribute("name") : group "/" attribute("quantity")
            sub(/^<[^>]*>/, ""); sub(/<\/(string|item)>.*/, ""); print name "\t" $0 }' > "$t/texts"
    [ -s "$t/texts" ] || bad "$f: no texts found"
    twice=$(cut -f 1 "$t/texts" | grep -v '/$' | sort | uniq -d)
    [ -z "$twice" ] || bad "$f: twice: $twice"
    wrong=$(awk -F '\t' -v valid="$valid" '
        { text = $2; sub(/ +$/, "", text); rest = text; gsub(valid, "", rest); plain = text; n = gsub(/%[-,+0.]*[0-9]*[sdf]/, "", plain) }
        # Without a backslash or quotes around the text Android drops an apostrophe.
        text !~ /^".*"$/ && text ~ /(^|[^\\])\047/ { print $1 ": apostrophe without a backslash" }
        # What is left after the valid placeholders. A lone % is fine in a text without any, like %100.
        rest ~ /%[0-9]*[$]|%[0-9]* [sd]( |$)/ { print $1 ": broken placeholder" }
        n > 1 { print $1 ": placeholders without a number" }' "$t/texts")
    [ -z "$wrong" ] || bad "$f $wrong"
done

if [ -n "$apks" ]; then
    # APK, language: name of each text with its placeholders. "%s" counts as "%1$s".
    places() {
        aapt2 dump resources "$1" | awk -v want="($2)" -v valid="$valid" '
            function out() { if (name != "" && seen) print name "\t" list(); split("", set) }
            function list(  i, k, s) { s = ""; for (i = 1; i <= 9; i++) for (k in kinds) if ((i k) in set) s = s " " i k; return s }
            function scan(x,  m) { while (match(x, valid)) { m = substr(x, RSTART, RLENGTH); x = substr(x, RSTART + RLENGTH)
                if (m != "%%") set[(m ~ /[$]/ ? substr(m, 2, 1) : 1) substr(m, length(m))] = 1 } }
            BEGIN { kinds["s"]; kinds["d"]; kinds["f"] }
            /^ *resource 0x/ { out(); name = $3 ~ /^(string|plurals)\// ? $3 : ""; seen = on = 0; next }
            /^ *\([a-zA-Z0-9+-]*\) / { on = $1 == want; if (on) seen = 1 }
            on { scan($0) }
            END { out() }' | sort
    }
    compared=0
    ./build.sh "${ANDROID_JAR:?set ANDROID_JAR}" "$t/out" > /dev/null
    for f in *.xml; do
        pkg=${f%.xml}
        [ -f "$apks/$pkg.apk" ] || { echo "no $pkg.apk, left out"; continue; }
        places "$t/out/$pkg.turkish.apk" tr > "$t/tr"
        places "$apks/$pkg.apk" '' > "$t/en"
        join -t $'\t' -v 1 "$t/tr" "$t/en" | sed "s/^/note  $pkg: the app has no English text for /"
        while IFS=$'\t' read -r name a b; do
            [ "$a" = "$b" ] || bad "$pkg $name: placeholders '$a', in English '$b'"
        done < <(join -t $'\t' -o 0,1.2,2.2 -e - "$t/tr" "$t/en")
        compared=$((compared + $(join -t $'\t' "$t/tr" "$t/en" | wc -l)))
    done
fi
[ $failed = 0 ] || exit 1
echo "ok${apks:+, $compared texts compared with English}"
