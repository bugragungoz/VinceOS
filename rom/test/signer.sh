#!/bin/bash
# Tests that an app without any certificate is an error for rom/sign.sh and rom/build.sh, also if it is the patched dialer.
# shellcheck disable=SC2034 # the functions use these variables
set -euo pipefail
here=$(cd "$(dirname "$0")/.." && pwd)
t=$(mktemp -d); trap 'rm -rf "$t"' EXIT
die() { echo "error: $*" >&2; exit 1; }
fail() { echo "failed: $*" >&2; exit 1; }
eval "$(sed -n '/^signer() {/,/^}/p' "$here/sign.sh")"
eval "$(grep '^signed() {' "$here/build.sh")"
grep -qx 'signed "$dialer"' "$here/build.sh" || fail "build.sh does not check the dialer"
apksigner() { return 1; } # the content does not match the signature
role_of() { :; }
declare -A ours=([shared]=x)
work=$t; d=$t/product/priv-app/Dialer; mkdir -p "$d/META-INF"; cd "$d"
openssl req -x509 -newkey rsa:2048 -nodes -keyout "$t/key" -subj /CN=test -out "$t/cert" 2>/dev/null
openssl crl2pkcs7 -nocrl -certfile "$t/cert" -outform DER -out META-INF/CERT.RSA
echo x > classes2.dex
zip -q Dialer.apk classes2.dex META-INF/CERT.RSA
[ "$(signer "$d/Dialer.apk")" = "$(openssl x509 -in "$t/cert" -outform DER | sha256sum | cut -d' ' -f1)" ] || fail "another certificate"
(signed Dialer.apk) || fail "a signed dialer is refused"
zip -qd Dialer.apk META-INF/CERT.RSA
got=$( (signer "$d/Dialer.apk") 2>&1) && fail "sign.sh takes a dialer without a certificate: $got"
[[ $got = *"no certificate"* ]] || fail "another error: $got"
! (signed Dialer.apk) 2>/dev/null || fail "build.sh takes a dialer without a certificate"
echo ok
