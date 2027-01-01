#!/bin/bash
# Tests how rom/december.sh compares APEX modules, on small made-up trees.
set -euo pipefail
here=$(cd "$(dirname "$0")/.." && pwd)
t=$(mktemp -d); trap 'rm -rf "$t"' EXIT
fail() { echo "failed: $*" >&2; exit 1; }
die() { echo "error: $*" >&2; exit 1; }
# The functions between these comments, without the rest of the script.
eval "$(sed -n '/^# folder zip: with the content/,/^echo "Unpacking"/p; /^# APK or JAR: entries/,/^# Stays ours/p' "$here/december.sh" | grep -v '^echo "Unpacking"')"
partitions() { :; }
unapex() { mkdir -p "$2"; cp "$1" "$2/content"; }
cd "$t"
for a in august december; do
    mkdir -p $a/{system,system_ext,product}/apex
    for p in system system_ext; do
        echo same > $a/$p/apex/com.$p.same.apex
        echo $a > $a/$p/apex/com.$p.new.apex
    done
    tree $a none
done
for p in system system_ext; do
    same august december $p/apex/com.$p.same.apex || { cmp august/$p/apex/com.$p.same.apex december/$p/apex/com.$p.same.apex; fail "$p: equal modules differ"; }
    ! same august december $p/apex/com.$p.new.apex 2>/dev/null || fail "$p: a changed module counts as unchanged"
done
rm -r december/apex/com.system.new
! (same august december system/apex/com.system.new.apex) 2>/dev/null || fail "a missing module counts as unchanged"
echo ok
