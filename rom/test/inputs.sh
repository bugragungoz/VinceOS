#!/bin/bash
# Tests that rom/build.sh refuses wrong patched apps and a wrong folder picker before it does any work.
# Runs only that step, on small files. Needs openssl, unzip and zip.
# shellcheck disable=SC2034 # the steps of build.sh use these variables
set -euo pipefail
here=$(cd "$(dirname "$0")/.." && pwd)
t=$(mktemp -d); trap 'rm -rf "$t"' EXIT
die() { echo "error: $*" >&2; exit 1; }
fail() { echo "failed: $*" >&2; exit 1; }
export LC_ALL=C
part() { sed -n "/$1/,/$2/p" "$here/build.sh"; }
step=$(part '^# file name: how often' '^names() '; part '^# file, partition, folder, key$' '^webview_version() ' | grep -v '^if \[ -n "\$apps" \]' | sed '/^    \[ -n "\$launcher_overlay" \]/,$d')
for x in 'names()' 'patched_apps=' 'signed_as()' 'FOLDERS needs' 'PATCHED needs'; do [[ $step = *"$x"* ]] || fail "the step has no $x any more"; done

cd "$t"
mkdir bin keys apps none
for k in release platform; do
    openssl req -x509 -newkey rsa:2048 -nodes -keyout "$k.pem" -subj "/CN=$k" -out "keys/$k.x509.pem" 2>/dev/null
    openssl x509 -in "keys/$k.x509.pem" -outform DER | sha256sum | cut -d' ' -f1 > "$k.sum"
done
# The signer of a test app is the key named in its file "key".
cat > bin/apksigner <<'X'
#!/bin/bash
k=$(unzip -p "${!#}" key) && [ "$k" != none ] && echo "Signer #1 certificate SHA-256 digest: $(cat "$k.sum")"
X
chmod +x bin/apksigner
export PATH=$t/bin:$PATH
# file key class
app() { rm -f "$1"; mkdir -p new; printf %s "$2" > new/key; echo "$3" > new/AndroidManifest.xml; (cd new && zip -q - key AndroidManifest.xml) > "$1"; }

# text variables...: the step must end with this error, or without one if the text is empty.
expect() {
    local want=$1 got; shift
    got=$( (sign_keys='' folders='' patched=''; for v in "$@"; do eval "$v"; done; FOLDERS=$folders; eval "$step") 2>&1) && [ -n "$want" ] && fail "no error, expected: $want"
    [[ $got = *"$want"* ]] && { [ -n "$want" ] || [ -z "$got" ]; } || fail "expected '$want', got '$got'"
}
keys=sign_keys=$t/keys

app picker.apk platform vince.folders.PickFolderActivity
expect '' folders=picker.apk "$keys"
expect 'FOLDERS needs SIGN_KEYS' folders=picker.apk
app other.apk platform com.example.Main
expect 'is not the folder picker' folders=other.apk "$keys"
app picker.apk release vince.folders.PickFolderActivity
expect 'is not signed with the platform key' folders=picker.apk "$keys"
app picker.apk none vince.folders.PickFolderActivity
expect 'is not signed' folders=picker.apk "$keys"

app apps/Etar.apk release x; app apps/SystemUI.apk platform x
expect '' patched=apps "$keys"
expect 'PATCHED needs SIGN_KEYS' patched=apps
expect 'no apps in none' patched=none "$keys"
app apps/SystemUI.apk release x
expect 'is not signed with the platform key' patched=apps "$keys"
rm apps/SystemUI.apk; app apps/Dialer2.apk release x
expect 'is not one of the patched apps' patched=apps "$keys"
echo ok
