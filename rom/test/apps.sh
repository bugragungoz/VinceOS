#!/bin/bash
# Tests that rom/apps.sh refuses a folder with an app that is no longer in its list, and that the full build
# treats the same apps as having compressed libraries. No download.
set -euo pipefail
here=$(cd "$(dirname "$0")/.." && pwd)
t=$(mktemp -d); trap 'rm -rf "$t"' EXIT
die() { echo "failed: $*" >&2; exit 1; }
mkdir -p "$t/bin" "$t/out"
for f in curl unzip sha256sum; do printf '#!/bin/sh\nexit 0\n' > "$t/bin/$f"; done
# It reads to the end: otherwise echo sometimes writes to a closed pipe, and that counts as a wrong sum.
printf '#!/bin/sh\ncat > /dev/null\n' > "$t/bin/sha256sum"
chmod +x "$t"/bin/*
export PATH=$t/bin:$PATH
"$here/apps.sh" "$t/out" > /dev/null || die "the apps of the list"
mkdir "$t/out/Shizuku"
! "$here/apps.sh" "$t/out" > /dev/null 2>&1 || die "an old app stays in the folder"

s=$here/source/vendor-vince
unpacked=$(sed -n 's/^ *case \$name in \(.*\))$/\1/p' "$here/apps.sh" | tr -d ' ' | tr '|' '\n' | sort)
[ -n "$unpacked" ] || die "no list of unpacked apps in apps.sh"
skipped=$(awk '/^ *name:/ {gsub(/[",]/, "", $2); n = $2} /skip_preprocessed_apk_checks: true/ {print n}' "$s/Android.bp" | sort)
copied=$(sed -n 's|.*vendor/vince/apps/\([^/]*\)/lib/arm64,.*|\1|p' "$s/vince.mk" | sort)
[ "$unpacked" = "$skipped" ] || die "Android.bp skips the check for other apps than apps.sh unpacks"
[ "$unpacked" = "$copied" ] || die "vince.mk copies the libraries of other apps than apps.sh unpacks"
echo ok
