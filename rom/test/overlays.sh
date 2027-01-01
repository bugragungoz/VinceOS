#!/bin/bash
# An overlay is made in two ways: by vendor/*-overlay*/build.sh and translations/build.sh for the patched ROM, and by
# rom/source/apply.sh for a build from source. Compares what both would build. Needs unzip and zip, not aapt2.
set -euo pipefail
export LC_ALL=C
repo=$(cd "$(dirname "$0")/../.." && pwd)
t=$(mktemp -d); trap 'rm -rf "$t"' EXIT
fail() { echo "failed: $*" >&2; exit 1; }

# An aapt2 that keeps what it is given: the resources go into a zip, and with the manifest into the folder of the package.
mkdir "$t/bin" "$t/built"
cat > "$t/bin/aapt2" <<'EOF'
#!/bin/bash
set -euo pipefail
case $1 in
compile) shift; while [ $# -gt 0 ]; do case $1 in --dir) dir=$2 ;; -o) out=$2 ;; *) echo "unknown: $1" >&2; exit 1 ;; esac; shift 2; done
    cd "$dir"; zip -qr "$out" . ;;
link) shift; zips=()
    while [ $# -gt 0 ]; do case $1 in --manifest) manifest=$2; shift ;; -o) out=$2; shift ;; -I) shift ;; *.zip) zips+=("$1") ;; esac; shift; done
    mkdir -p "$KEEP/$(basename "$out" .apk)/res"; cp "$manifest" "$KEEP/$(basename "$out" .apk)/AndroidManifest.xml"
    for z in "${zips[@]}"; do unzip -qo "$z" -d "$KEEP/$(basename "$out" .apk)/res"; done ;;
# The scripts look for a few things in the finished APK; these are its answers.
dump) printf 'resource filtered_components\nsdmse\nresource drawable/default_wallpaper\nxxhdpi\nresource connected_mac_randomization\ntrue\n'
    p=$KEEP/$(basename "$3" .apk)/res/values-tr/strings.xml; [ ! -f "$p" ] || grep -E '<(string|plurals) ' "$p" | sed 's/.*/  (tr) /' ;;
esac
EOF
chmod +x "$t/bin/aapt2"
touch "$t/android.jar"
for d in "$repo"/vendor/*-overlay*/ "$repo/translations/"; do
    PATH=$t/bin:$PATH KEEP=$t/built "$d/build.sh" "$t/android.jar" "$t/out" > "$t/log" 2>&1 || fail "$d/build.sh: $(cat "$t/log")"
done

# The part of apply.sh that makes the overlays, in a folder of its own.
new=$t/vince
mkdir "$new"; : > "$new/Android.bp"
step=$(sed -n '/^overlay() {/,/^}/p; /^overlay vince.launcher.hide/,/^rm -rf "\$top/p' "$repo/rom/source/apply.sh" | sed '$d')
[[ $step = *vince.wifi.mac*material-overlays/list*.turkish* ]] || fail "apply.sh makes the overlays in another way now, correct this test"
(set -e; eval "$step") || fail "the overlays of apply.sh"

# A manifest without what may differ: line breaks and the version.
plain() { tr -s ' \r\n' ' ' < "$1" | sed -E 's/ android:version(Code|Name)="[^"]*"//g; s/ *(\/?>)/\1/g'; }
n=0
diff <(ls "$t/built") <(ls "$new/overlays") || fail "one way makes an overlay that the other does not"
for d in "$t"/built/*/; do
    o=$(basename "$d")
    diff <(plain "$d/AndroidManifest.xml") <(plain "$new/overlays/$o/AndroidManifest.xml") || fail "the manifests of $o differ"
    diff -r "$d/res" "$new/overlays/$o/res" || fail "the resources of $o differ"
    grep -q 'android:isStatic="true"' "$d/AndroidManifest.xml" || fail "$o is not on from the start"
    n=$((n + 1))
done
echo "ok: $n overlays are the same both ways"
