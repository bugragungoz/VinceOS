#!/bin/bash
# Runs rom/source/apply.sh twice on small made-up projects and apps, and looks at the vendor/vince it makes.
# The patches are made up as well; rom/source/check.sh tries the real ones. Needs git, unzip and zip.
set -euo pipefail
repo=$(cd "$(dirname "$0")/../.." && pwd)
t=$(mktemp -d); trap 'rm -rf "$t"' EXIT
fail() { echo "failed: $*" >&2; exit 1; }

# A copy of this repository with the made-up patches and commits.
r=$t/repo tree=$t/tree
mkdir -p "$r/kernel/patches" "$r/rom" "$r/notes/source" "$tree/.repo" "$tree/vendor"
cp -r "$repo/vendor" "$repo/system" "$repo/folders" "$repo/translations" "$r/"
cp -r "$repo/rom/source" "$r/rom/"
cp "$repo/kernel/vince.config" "$r/kernel/"
cp "$repo/notes/source/vince.xml" "$r/notes/source/"
p=$r/rom/source/patches
rm -rf "$p"; mkdir "$p"

# project, folder of its patches
project() {
    local d=$tree/$1 commit
    mkdir -p "$d" "$2"
    seq 9 > "$d/file"
    git -C "$d" init -q
    git -C "$d" config core.autocrlf false
    git -C "$d" add file
    git -C "$d" -c user.name=test -c user.email=test@localhost commit -q -m test
    commit=$(git -C "$d" rev-parse HEAD)
    # The second patch needs the first.
    printf -- '--- a/file\n+++ b/file\n@@ -1,3 +1,3 @@\n-1\n+one\n 2\n 3\n' > "$2/0001-one.patch"
    printf -- '--- a/file\n+++ b/file\n@@ -1,3 +1,3 @@\n one\n-2\n+two\n 3\n' > "$2/0002-two.patch"
    grep -q " path=\"$1\" .* revision=\"" "$r/notes/source/vince.xml" "$r/rom/source/pins.xml" || fail "no pinned commit for $1"
    sed -i "s|\( path=\"$1\" .* revision=\"\)[0-9a-f]*|\1$commit|" "$r/notes/source/vince.xml" "$r/rom/source/pins.xml"
}
project build/make "$tree/vince-manifesto/build/make"
project device/xiaomi/mithorium-common "$p/mithorium-common"
project device/xiaomi/vince "$p/vince"
project frameworks/av "$p/fixes-av"
project frameworks/base "$p/systemui"
# A second folder for the same project: its patch needs the ones of the first.
mkdir "$p/fixes-base"
printf -- '--- a/file\n+++ b/file\n@@ -1,4 +1,4 @@\n one\n two\n-3\n+three\n 4\n' > "$p/fixes-base/0001-three.patch"
project frameworks/native "$p/fixes-native"
project packages/apps/Launcher3 "$p/launcher3"
project kernel/xiaomi/msm8953 "$r/kernel/patches"

apps=(Shizuqu SDMaid MaterialFiles GrapheneCamera IRBlaster VLC LocalSend)
libraries=(Shizuqu MaterialFiles VLC)
for a in "${apps[@]}"; do mkdir -p "$t/apps/$a"; echo "$a" > "$t/apps/$a/$a.apk"; done
for a in "${libraries[@]}"; do mkdir -p "$t/apps/$a/lib/arm64"; echo "$a" > "$t/apps/$a/lib/arm64/lib$a.so"; done
echo vince.hub.MainActivity > "$t/AndroidManifest.xml"
(cd "$t" && zip -q Vince.apk AndroidManifest.xml && cp Vince.apk unsigned.apk && echo 'APK Sig Block 42' >> Vince.apk)

run() { bash "$r/rom/source/apply.sh" "$tree" "$t/apps" "${1:-$t/Vince.apk}" > "$t/log" 2>&1; }
# what is wrong, the error that must come
refused() {
    ! run "${3:-}" || fail "$1 was taken"
    grep -q "$2" "$t/log" || fail "$1, another error: $(cat "$t/log")"
}
out=$tree/vendor/vince

refused "an unsigned Vince" 'is not signed' "$t/unsigned.apk"
run || fail "first run: $(cat "$t/log")"
[ "$(grep -c '^[23] patches  ' "$t/log")" = 8 ] || fail "not all projects were patched: $(cat "$t/log")"
[ "$(head -3 "$tree/frameworks/base/file" | tr '\n' ' ')" = 'one two three ' ] || fail "the patches are not in the project"
cp -r "$out" "$t/first"
echo old > "$out/old"
sleep 2 # the times in a zip count in steps of two seconds
run || fail "second run: $(cat "$t/log")"
[ "$(grep -c '^[23] patches already in ' "$t/log")" = 8 ] || fail "the second run patched again: $(cat "$t/log")"
diff -r "$t/first" "$out" || fail "the second run made something else"
[ ! -e "$out.new" ] || fail "vendor/vince.new is left over"

# Boot animation: Android reads it only when it is not compressed.
unzip -v "$out/bootanimation.zip" > "$t/zip"
! grep -q ' Defl' "$t/zip" || fail "the boot animation is compressed"
[ "$(grep -c ' Stored ' "$t/zip")" = "$(find "$repo/vendor/bootanimation" -name '*.png' -o -name desc.txt | wc -l)" ] || fail "pictures of the boot animation are missing"
[ "$(unzip -Z1 "$out/bootanimation.zip" | head -1)" = desc.txt ] || fail "desc.txt is not first in the boot animation"

# Apps
for a in "${apps[@]}"; do cmp "$t/apps/$a/$a.apk" "$out/apps/$a/$a.apk" || fail "$a"; done
for a in "${libraries[@]}"; do cmp "$t/apps/$a/lib/arm64/lib$a.so" "$out/apps/$a/lib/arm64/lib$a.so" || fail "library of $a"; done
cmp "$t/Vince.apk" "$out/apps/Vince/Vince.apk" || fail "Vince"
[ -f "$out/folders/AndroidManifest.xml" ] && [ -d "$out/folders/src" ] && [ ! -e "$out/folders/test" ] || fail "the folder picker"

# Overlays: each has all its files, and a folder and a module of the same name.
materials=0
while read -r dirs pkg _; do
    d=$out/overlays/vince.material.${dirs%%,*}
    n=0
    for s in ${dirs//,/ }; do
        [ ! -d "$repo/vendor/material-overlays/$s" ] || n=$((n + $(find "$repo/vendor/material-overlays/$s" -type f | wc -l)))
    done
    # Two folders with a file of the same name would overwrite each other.
    [ "$n" -gt 0 ] && [ "$(find "$d/res" -type f | wc -l)" = "$n" ] || fail "$d does not have its $n files"
    grep -q "targetPackage=\"$pkg\"" "$d/AndroidManifest.xml" || fail "$d is not for $pkg"
    materials=$((materials + 1))
done < <(grep -v '^#' "$repo/vendor/material-overlays/list")
texts=0
for f in "$repo"/translations/*.xml; do
    cmp "$f" "$out/overlays/$(basename "$f" .xml).turkish/res/values-tr/strings.xml" || fail "$f"
    texts=$((texts + 1))
done
[ -f "$out/overlays/vince.launcher.hide/res/xml/default_workspace_5x5.xml" ] || fail "the first home screen"
find "$out/overlays" -mindepth 1 -maxdepth 1 -type d -printf '%f\n' | sort > "$t/folders"
sed -n '/^runtime_resource_overlay {/,/^}/s/^ *name: "\(.*\)",/\1/p' "$out/Android.bp" | sort > "$t/modules"
diff "$t/folders" "$t/modules" || fail "overlay folders and modules differ"
[ "$(wc -l < "$t/folders")" = $((materials + texts + 3)) ] || fail "an overlay more or less"

# Every file named in Android.bp is there.
grep -oE '(src|apk|manifest): "[^"]*"|resource_dirs: \["[^"]*"' "$out/Android.bp" | sed 's/.*"\([^"]*\)"$/\1/' | while read -r f; do
    [ -e "$out/$f" ] || fail "Android.bp names $f, which is not there"
done

# Work of someone else stays.
echo mine >> "$tree/frameworks/base/file"
refused "a project with local changes" 'has local changes'
git -C "$tree/frameworks/base" add file
refused "a project with other changes" 'has other changes'
tail -1 "$tree/frameworks/base/file" | grep -q mine || fail "the change of someone else is gone"
echo "ok: $materials material and $texts text overlays"
