#!/bin/bash
# Makes the signed list of system files that Vince compares the phone with, see README.md#list-of-system-files.
# Usage: rom/filelist.sh OUT_DIR KEY.p12 PASSWORD_FILE
# Needs a started phone with USB debugging, adb and openssl. KEY must be the key Vince is signed with.
# If OUT_DIR has the list of the last write, everything that changed since then is shown. Read it before writing the new one.
set -euo pipefail
export MSYS_NO_PATHCONV=1

[ $# = 3 ] || { sed -n '3s/^# //p' "$0"; exit 2; }
die() { echo "error: $*" >&2; exit 1; }
out=$1 key=$2 pass=$3
code=$(dirname "$0")/../app/src/main/java/vince/hub/FileCheck.java

# The same command as in the app, so the two can never differ.
read_files=$(sed -n '/READ = """/,/""";/p' "$code" | sed '1d;$d')
[ -n "$read_files" ] || die "command not found in $code"

mkdir -p "$out"
adb shell "$(printf '%s\necho @end' "$read_files")" | tr -d '\r' > "$out/new"
[ "$(tail -n 1 "$out/new")" = @end ] || die "the phone did not answer completely"
sed -i '$d' "$out/new"
[ "$(wc -l < "$out/new")" -gt 1000 ] || die "too few files"
if [ -f "$out/system.sum" ]; then
    { diff "$out/system.sum" "$out/new" || true; } | grep '^[<>]' || echo "no changes"
fi

# Sign first: if this fails, the old list stays, and the next run shows the same changes again.
openssl dgst -sha256 -sign "$key" -passin "file:$pass" -out "$out/new.sig" "$out/new"
mv "$out/new.sig" "$out/system.sig"
mv "$out/new" "$out/system.sum"
openssl dgst -sha256 -prverify "$key" -passin "file:$pass" -signature "$out/system.sig" "$out/system.sum"
wc -l < "$out/system.sum"
