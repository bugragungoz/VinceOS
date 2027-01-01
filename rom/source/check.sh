#!/usr/bin/env bash
# Checks without a synced tree that the patches of apply.sh fit the pinned commits.
# The kernel is left out: its own workflow builds it.
# Usage: rom/source/check.sh EMPTY_DIR
set -euo pipefail

die() { echo "error: $*" >&2; exit 1; }
[ $# = 1 ] || { sed -n '4s/^# //p' "$0"; exit 2; }
here=$(cd "$(dirname "$0")" && pwd)
mkdir -p "$1"
work=$(cd "$1" && pwd)
xml=("$here/../../notes/source/vince.xml" "$here/pins.xml")

attribute() { sed -n "s|.*<[a-z-]*project path=\"$1\".* $2=\"\([^\"]*\)\".*|\1|p" "${xml[@]}"; }

# project folder: gets its pinned commit
get() {
    local name remote url commit
    name=$(attribute "$1" name) remote=$(attribute "$1" remote) commit=$(attribute "$1" revision)
    [ ${#commit} = 40 ] || die "no pinned commit for $1"
    if [ -n "$remote" ]; then
        url=$(sed -n "s|.*<remote name=\"$remote\" .*fetch=\"\([^\"]*\)\".*|\1|p" "${xml[@]}" | head -1)
        [ -n "$url" ] || die "unknown remote $remote"
    else
        url=https://github.com
    fi
    git init -q "$work/$1"
    git -C "$work/$1" fetch -q --depth 1 "$url/$name" "$commit"
    git -C "$work/$1" checkout -q FETCH_HEAD
}

# project folder, patches...
try() {
    local dir=$1 p
    shift
    get "$dir"
    for p; do [ -s "$p" ] || die "no such patch: $p"; done
    cat "$@" | git -C "$work/$dir" apply --check || die "a patch does not fit $dir"
    echo "$# patches fit $dir"
}

get vince-manifesto
try build/make "$work"/vince-manifesto/build/make/*.patch
try device/xiaomi/mithorium-common "$here"/patches/mithorium-common/*.patch
try device/xiaomi/vince "$here"/patches/vince/*.patch
try packages/apps/Launcher3 "$here"/patches/launcher3/*.patch

# frameworks/base is too big to fetch for one patch: only the files it changes.
dir=frameworks/base p=("$here"/patches/systemui/*.patch)
mkdir -p "$work/$dir"
git init -q "$work/$dir"
sed -n 's|^--- a/||p' "${p[@]}" | sort -u | while read -r f; do
    curl -fsSL --retry 3 --create-dirs -o "$work/$dir/$f" \
        "https://raw.githubusercontent.com/$(attribute "$dir" name)/$(attribute "$dir" revision)/$f"
done
git -C "$work/$dir" apply --check "${p[@]}" || die "a patch does not fit $dir"
echo "${#p[@]} patches fit $dir"
