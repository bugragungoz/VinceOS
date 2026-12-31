#!/usr/bin/env bash
# Writes pins.xml: every LineageOS project at the commit of an official build.
# Usage: rom/source/pins.sh ANDROID_TREE BUILD_MANIFEST.xml > pins.xml
# BUILD_MANIFEST.xml is /product/etc/build-manifest.xml of the build. ANDROID_TREE needs "repo init" only,
# without local manifests.
set -euo pipefail

die() { echo "error: $*" >&2; exit 1; }
[ $# = 2 ] || { sed -n '2,5s/^# //p' "$0" >&2; exit 2; }
manifest=$(cd "$1" && repo manifest --suppress-upstream-revision --suppress-dest-branch 2>/dev/null) || die "repo manifest failed in $1"

# file: "path name remote revision upstream" of every project
projects() {
    awk '/<project / {
        split("", a)
        for (s = $0; match(s, /[a-z-]+="[^"]*"/); s = substr(s, RSTART + RLENGTH)) {
            split(substr(s, RSTART, RLENGTH - 1), kv, "=\""); a[kv[1]] = kv[2]
        }
        print (a["path"] ? a["path"] : a["name"]), a["name"], (a["remote"] ? a["remote"] : "-"), \
            (a["revision"] ? a["revision"] : "-"), (a["upstream"] ? a["upstream"] : "-")
    }'
}

echo '<?xml version="1.0" encoding="UTF-8"?>'
echo "<!-- Made by pins.sh. The projects from android.googlesource.com are on a tag already. -->"
echo '<manifest>'
awk '
    NR == FNR { rev[$1 " " $2] = $4; up[$1 " " $2] = $5; next }
    $3 == "aosp" { next }
    !(($1 " " $2) in rev) || length(rev[$1 " " $2]) != 40 { print "no commit for " $1 > "/dev/stderr"; bad = 1; next }
    { k = $1 " " $2; printf "  <extend-project path=\"%s\" name=\"%s\" revision=\"%s\" upstream=\"%s\" />\n", $1, $2, rev[k], up[k]; n++ }
    END { if (bad || !n) exit 1 }
' <(projects < "$2") <(projects <<< "$manifest") || die "the build does not fit this tree"
cat <<'EOF'

  <!-- Holds the patch for build/make that lets old Qualcomm modules find the kernel headers. -->
  <remote name="vince-project-nightcord" fetch="https://github.com/Project-Nightcord" />
  <project path="vince-manifesto" name="manifesto" remote="vince-project-nightcord" revision="c0db5b0b0c9152306ab396e58b6e13c1b16812b8" upstream="refs/heads/lineage-23.2" clone-depth="1" />
</manifest>
EOF
