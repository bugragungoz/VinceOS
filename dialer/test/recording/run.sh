#!/usr/bin/env bash
# Plays calls against AutoRecord on the computer, with small stand-ins for Android and the Dialer.
# Usage: test/recording/run.sh
set -euo pipefail
here=$(cd "$(dirname "$0")" && pwd)
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
javac -nowarn -encoding UTF-8 --release 17 -d "$work" "$here"/fakes/*.java "$here/RecordingTest.java" \
    "$here/../../src/vince/dialer/AutoRecord.java"
java -cp "$work" vince.dialer.RecordingTest
