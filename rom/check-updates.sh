#!/bin/bash
# Tells which outside parts of the ROM have a newer release. Downloads and changes nothing.
# Usage: rom/check-updates.sh
# Needs curl and git. Exit code 1 if something could not be looked up.
set -uo pipefail

here=$(cd "$(dirname "$0")" && pwd)
failed=0
get() { curl -fsSL --retry 2 --max-time 30 "$@"; }
# name, ours, newest
line() {
    local state=
    if [ -z "$2" ] || [ -z "$3" ]; then state='COULD NOT CHECK' failed=1
    elif [ "$2" != "$3" ] && [ "$(printf '%s\n' "$2" "$3" | sort -V | tail -n 1)" = "$3" ]; then state=NEWER
    fi
    printf '%-16s %-20s %-20s %s\n' "$1" "${2:-?}" "${3:-?}" "$state"
}

printf '%-16s %-20s %s\n' part 'in the ROM' newest
while read -r name sum path; do
    [[ $sum =~ ^[0-9a-f]{64}$ ]] || continue
    case $path in
    https://get.videolan.org/vlc-android/*)
        ours=${path#https://get.videolan.org/vlc-android/} ours=${ours%%/*}
        new=$(get https://get.videolan.org/vlc-android/ | grep -oE 'href="[0-9]+(\.[0-9]+)+/"' | grep -oE '[0-9.]+' | sort -V | tail -n 1) ;;
    */releases/download/*)
        ours=${path#*/releases/download/} ours=${ours%%/*}
        # This address leads to the newest release that is not a test version.
        new=$(get -o /dev/null -w '%{url_effective}' "https://github.com/${path%%/releases/*}/releases/latest")
        case $new in */releases/tag/*) new=${new##*/} ;; *) new= ;; esac ;;
    *) ours='' new='' ;;
    esac
    line "$name" "$ours" "$new"
done < "$here/apps.sh"

web=LineageOS/android_external_chromium-webview_prebuilt_arm64
ours=$(grep -oE '^# WebView [0-9.]+[0-9]' "$here/build.sh" | cut -d' ' -f3)
line WebView "$ours" "$(get "https://github.com/$web/commits.atom" | grep -oE '[0-9]{3}\.0\.[0-9]+\.[0-9]+' | sort -V | tail -n 1)"

# The newest CIP release whose fixes were looked through, not the version of our kernel.
ours=$(grep -oE 'cip[0-9]+' "$here/../kernel/README.md" | sort -V | tail -n 1)
line 'CIP 4.19 fixes' "$ours" "$(git ls-remote --tags https://git.kernel.org/pub/scm/linux/kernel/git/cip/linux-cip.git 'v4.19.*-cip*' |
    grep -oE 'v4\.19\.[0-9]+-cip[0-9]+' | grep -oE 'cip[0-9]+' | sort -V | tail -n 1)"
exit $failed
