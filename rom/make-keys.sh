#!/bin/bash
# Makes your own signing keys for rom/sign.sh, rom/build.sh and rom/source/sign-build.sh.
# Usage: rom/make-keys.sh KEYS_DIR
# The keys have no password, because the Android tools cannot ask for one. Keep the folder on an encrypted disk,
# never in a repository, and make a backup: without these keys the next system needs a full wipe of the phone.
set -euo pipefail

die() { echo "error: $*" >&2; exit 1; }
[ $# = 1 ] || { sed -n '3s/^# //p' "$0"; exit 2; }
command -v openssl >/dev/null || die "openssl is not installed"
[ ! -e "$1" ] || die "$1 exists already"
umask 077
mkdir -p "$1"
cd "$1"
! git rev-parse --is-inside-work-tree >/dev/null 2>&1 || { rmdir "$PWD"; die "$1 is inside a git repository"; }

for role in release platform media shared networkstack bluetooth sdk_sandbox nfc apex; do
    bits=2048
    [ $role != apex ] || bits=4096    # apexd takes no smaller one
    openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:$bits 2>/dev/null |
        openssl pkcs8 -topk8 -nocrypt -outform DER -out $role.pk8
    openssl req -new -x509 -sha256 -key $role.pk8 -keyform DER -days 10950 -subj "/CN=$role" -out $role.x509.pem
done
chmod 400 -- *
echo "9 keys in $PWD. Make a backup now."
