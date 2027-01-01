#!/bin/bash
# Tests that rom/source/sign-build.sh takes a patched app only if it was made from the app of the same build,
# and stops if the signed build is not a user build, has test keys or lost that app.
# Runs only these steps, on small files. Needs unzip and zip.
# shellcheck disable=SC2034 # the step of sign-build.sh uses these variables
set -euo pipefail
here=$(cd "$(dirname "$0")/.." && pwd)
t=$(mktemp -d); trap 'rm -rf "$t"' EXIT
die() { echo "error: $*" >&2; exit 1; }
fail() { echo "failed: $*" >&2; exit 1; }
step=$(sed -n '/^for apk in \${patched/,/^done$/{p;/^done$/q}' "$here/source/sign-build.sh")
last=$(sed -n '/^# The fingerprint of the device tree/,/^done$/p' "$here/source/sign-build.sh")
[[ $last = *ro.build.type* && $last = *classes2.dex* ]] || fail "the checks after signing are gone"
[[ $step = *resources.arsc* ]] || fail "the step does not compare resources.arsc any more"
cd "$t"
# file resources
app() { rm -rf new; mkdir new; [ -z "$2" ] || echo "$2" > new/resources.arsc; echo code > new/classes.dex; mkdir -p "$(dirname "$1")"; rm -f "$1"; (cd new && zip -q - ./*) > "$1"; }
app PRODUCT/priv-app/Dialer/Dialer.apk december
mkdir -p PRODUCT/priv-app/Dialer/oat/arm64; echo old > PRODUCT/priv-app/Dialer/oat/arm64/Dialer.odex
zip -qr in.zip PRODUCT; rm -r PRODUCT
in=$t/in.zip patched=$t/patched
run() { rm -rf PRODUCT; cp in.zip files.zip; (set -e; eval "$step") 2>&1; }

app patched/Dialer.apk december; echo more > classes2.dex; zip -q patched/Dialer.apk classes2.dex
run > log || fail "an app of this build: $(cat log)"
unzip -p files.zip PRODUCT/priv-app/Dialer/Dialer.apk | cmp -s - patched/Dialer.apk || fail "the patched app is not in the build"
! unzip -l files.zip 'PRODUCT/priv-app/Dialer/oat/*' > /dev/null || fail "the compiled code of the old app stays"
mkdir SYSTEM
# type, tags
after() { printf 'ro.build.type=%s\nro.build.tags=%s\n' "$1" "$2" > SYSTEM/build.prop; cp "${3:-files.zip}" signed.zip; zip -q signed.zip SYSTEM/build.prop; (set -e; eval "$last") 2>&1; }
after user release-keys > log || fail "a good signed build: $(cat log)"
! after userdebug release-keys > log || fail "a userdebug build was taken"
! after user test-keys > log || fail "a build with test keys was taken"
! after user release-keys in.zip > log || fail "a build without the patched app was taken"
grep -q 'does not have the patched Dialer' log || fail "another error: $(cat log)"
for r in august ''; do
    app patched/Dialer.apk "$r"
    ! run > log || fail "an app of another build was taken"
    grep -q 'was not made from the app of this build' log || fail "another error: $(cat log)"
done
echo ok
