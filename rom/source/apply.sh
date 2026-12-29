#!/usr/bin/env bash
# Puts this repo's fixes into a synced LineageOS tree.
# Usage: rom/source/apply.sh ANDROID_TREE
set -euo pipefail

die() { echo "error: $*" >&2; exit 1; }
[ $# = 1 ] || { sed -n '2,3s/^# //p' "$0"; exit 2; }
top=$(cd "$1" && pwd)
here=$(cd "$(dirname "$0")" && pwd)
repo=$here/../..

# project folder, pinned commit, patches...
# git apply is all or nothing: a patch that does not fit leaves the project unchanged.
apply() {
    local dir=$top/$1 commit=$2
    shift 2
    [ -d "$dir" ] || die "$dir is missing, run repo sync"
    [ "$(git -C "$dir" rev-parse HEAD)" = "$commit" ] || die "$dir is not at $commit"
    [ -z "$(git -C "$dir" status --porcelain)" ] || die "$dir has local changes"
    cat "$@" | git -C "$dir" apply --index || die "a patch does not fit $dir"
    echo "$(($#)) patches  $dir"
}

p=$here/patches
apply device/xiaomi/mithorium-common 5ae527184706e0b504fc65a12e7252a677ffb193 "$p"/mithorium-common/*.patch
apply device/xiaomi/vince bf39b257df93b366fc9ed8b9b439bc40fb4de112 "$p"/vince/*.patch
apply kernel/xiaomi/msm8953 dd9b202f76c4ab65193125bcb330267e4a70ef11 "$repo"/kernel/patches/*.patch
cp "$repo"/vendor/init.vince.power.rc "$repo"/system/{init.vince.rc,shizuku.sh,disable-receiver.sh} \
    "$top/device/xiaomi/vince/rootdir/etc/"
echo "done"
