#!/usr/bin/env bash
# Keeps a copy of every source that only the makers of the base ROM publish, at the commits we build from.
# If one of their repositories disappears, the ROM can still be built.
# Usage: rom/source/save.sh DIR
# To build from the copy, for every OWNER folder in DIR:
#   git config --global url."file://DIR/OWNER/".insteadOf https://github.com/OWNER/
# The copy holds files of Xiaomi and Qualcomm: keep it, do not publish it.
set -euo pipefail

die() { echo "error: $*" >&2; exit 1; }
[ $# = 1 ] || { sed -n '4s/^# //p' "$0"; exit 2; }
here=$(cd "$(dirname "$0")" && pwd)
mkdir -p "$1"
dir=$(cd "$1" && pwd)

# owner, repository, commit, branch. LineageOS and AOSP are not at risk.
list=$(sed -n 's|.*<project .* name="\([^"]*\)" remote="vince-\([^"]*\)" revision="\([^"]*\)" upstream="\([^"]*\)".*|\2 \1 \3 \4|p' \
    "$here/../../notes/source/vince.xml" "$here/pins.xml" | grep -v '^lineageos ' | sort -u)
[ "$(wc -l <<< "$list")" -ge 15 ] || die "the lists of sources could not be read"
while read -r owner name commit branch; do
    url=$(sed -n "s|.*<remote name=\"vince-$owner\" fetch=\"\([^\"]*\)\".*|\1|p" "$here/../../notes/source/vince.xml" | head -n 1)
    [ -n "$url" ] || die "unknown owner $owner"
    repo=$dir/${url##*/}/$name
    if [ "$(git -C "$repo" rev-parse -q --verify "$branch^{commit}" 2>/dev/null)" != "$commit" ]; then
        git init -q --bare "$repo"
        git -C "$repo" fetch -q --depth 1 "$url/$name" "+$commit:$branch"
        # repo asks for a commit and not for a branch.
        git -C "$repo" config uploadpack.allowAnySHA1InWant true
    fi
    git -C "$repo" fsck --no-dangling >/dev/null 2>&1 || die "$repo is damaged"
    echo "$commit  ${url##*/}/$name"
done <<< "$list"
