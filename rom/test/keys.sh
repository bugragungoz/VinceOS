#!/bin/bash
# Tests rom/make-keys.sh: rom/sign.sh can read the keys, and nothing is overwritten or written into a repository.
set -euo pipefail
here=$(cd "$(dirname "$0")/.." && pwd)
t=$(mktemp -d); trap 'rm -rf "$t"' EXIT
fail() { echo "failed: $*" >&2; exit 1; }

bash "$here/make-keys.sh" "$t/keys" > /dev/null
roles=$(sed -n "s/^ROLES='\(.*\)'/\1/p" "$here/sign.sh")
[ "$(wc -w <<< "$roles")" = 9 ] || fail "sign.sh has other roles"
for r in $roles; do
    pub=$(openssl pkcs8 -inform DER -nocrypt -in "$t/keys/$r.pk8" 2>/dev/null | openssl pkey -pubout 2>/dev/null) || fail "$r.pk8 is not PKCS#8"
    [ "$pub" = "$(openssl x509 -in "$t/keys/$r.x509.pem" -noout -pubkey)" ] || fail "$r: key and certificate do not match"
done
openssl x509 -in "$t/keys/apex.x509.pem" -noout -text | grep -q '(4096 bit)' || fail "the apex key is not RSA 4096"
[ -z "$(find "$t/keys" -perm /077)" ] || fail "others can read the keys"

before=$(cat "$t"/keys/* | sha256sum)
! bash "$here/make-keys.sh" "$t/keys" 2> /dev/null || fail "existing keys were accepted"
[ "$before" = "$(cat "$t"/keys/* | sha256sum)" ] || fail "existing keys were changed"
git init -q "$t/repo"
! bash "$here/make-keys.sh" "$t/repo/keys" 2> /dev/null || fail "keys were written into a repository"
[ ! -e "$t/repo/keys" ] || fail "a folder is left in the repository"
echo "ok: 9 keys"
