#!/bin/bash
# Tests put() of rom/ext4.sh on a small image in a folder with a space in its name. Needs e2fsprogs.
set -euo pipefail
here=$(cd "$(dirname "$0")/.." && pwd)
t=$(mktemp -d); trap 'rm -rf "$t"' EXIT
die() { echo "failed: $*" >&2; exit 1; }
. "$here/ext4.sh"
export PATH=$PATH:/sbin:/usr/sbin
mkdir "$t/with space"; cd "$t/with space"
head -c 9000 /dev/urandom > old; head -c 30000 /dev/urandom > new
mke2fs -q -t ext4 -O ^has_journal x.img 4M
debugfs -w -R 'write old a.apk' x.img > /dev/null 2>&1
! put "$PWD/x.img" /a.apk "$PWD/new" || die "a larger file without permission to grow"
put "$PWD/x.img" /a.apk "$PWD/new" grow
debugfs -R 'dump /a.apk back' x.img 2>/dev/null
cmp back new || die "other content"
e2fsck -fn x.img > /dev/null 2>&1 || die "the image is damaged"
echo ok
