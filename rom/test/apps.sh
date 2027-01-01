#!/bin/bash
# Tests that rom/apps.sh refuses a folder with an app that is no longer in its list. No download.
set -euo pipefail
here=$(cd "$(dirname "$0")/.." && pwd)
t=$(mktemp -d); trap 'rm -rf "$t"' EXIT
die() { echo "failed: $*" >&2; exit 1; }
mkdir -p "$t/bin" "$t/out"
for f in curl unzip sha256sum; do printf '#!/bin/sh\nexit 0\n' > "$t/bin/$f"; chmod +x "$t/bin/$f"; done
export PATH=$t/bin:$PATH
"$here/apps.sh" "$t/out" > /dev/null || die "the apps of the list"
mkdir "$t/out/Shizuku"
! "$here/apps.sh" "$t/out" > /dev/null 2>&1 || die "an old app stays in the folder"
echo ok
