#!/usr/bin/env bash
# Plays calls against AutoRecord on the computer, with small stand-ins for Android and the Dialer.
# With android.jar it also tests the recordings page.
# Usage: test/recording/run.sh [android.jar]
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
src=$here/../../src/vince/dialer
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
javac -nowarn -encoding UTF-8 --release 17 -d "$work" "$here"/fakes/*.java "$here/RecordingTest.java" "$src/AutoRecord.java"
java -cp "$work" vince.dialer.RecordingTest
[ $# = 1 ] || exit 0

cp "$1" "$work/android.jar"
cd "$work"
case $(uname -s) in MINGW*|MSYS*|CYGWIN*) sep=";" ;; *) sep=":" ;; esac
mkdir page
javac -nowarn -encoding UTF-8 --release 17 -cp "android.jar${sep}." -d page "$src/Recording.java" "$src/Hub.java"
rm page/vince/dialer/Hub.class
javac -nowarn -encoding UTF-8 --release 17 -cp ".${sep}page" -d . "$here/PageTest.java"
java -cp ".${sep}page${sep}android.jar" vince.dialer.PageTest
