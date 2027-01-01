#!/bin/bash
# Checks that every link between the documents leads to a file and a heading that exist.
set -euo pipefail
cd "$(dirname "$0")/../.."

# Headings as GitHub names them: small letters, no punctuation, "-" for spaces; the second equal one gets "-1".
anchors() {
    awk '/^```/ { code = !code } !code && /^#+ / { sub(/^#+ +/, ""); print }' "$1" | sed -E 's/\[([^]]*)\]\([^)]*\)/\1/g' |
        tr '[:upper:]' '[:lower:]' | sed -E 's/[^[:alnum:] _-]//g; s/ /-/g' | awk '{ n = seen[$0]++; print n ? $0 "-" n : $0 }'
}

files=$(git ls-files '*.md')
[ -n "$files" ] || { echo "error: no documents found" >&2; exit 1; }
bad=0
while IFS= read -r file; do
    while IFS= read -r link; do
        path=${link%%#*} target=$file
        [ -z "$path" ] || target=$(dirname "$file")/$path
        if [ ! -e "$target" ]; then echo "$file: $link: no such file"; bad=1; continue; fi
        case $link in *.md\#* | \#*)
            anchors "$target" | grep -xF -- "${link#*#}" >/dev/null || { echo "$file: $link: no such heading"; bad=1; }
        esac
    done < <(awk '/^```/ { code = !code } !code' "$file" | sed -E 's/`[^`]*`//g' | grep -oE '(\]\(|(src|href)=")[^)" ]+' | sed -E 's/^(\]\(|(src|href)=")//' | grep -vE '^(https?|mailto):' || true)
done <<< "$files"
[ $bad = 0 ] && echo "all links lead somewhere" || exit 1
