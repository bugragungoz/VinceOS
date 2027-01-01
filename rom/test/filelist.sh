#!/bin/bash
# Tests rom/filelist.sh with a stand-in for adb. Needs openssl.
set -euo pipefail
here=$(cd "$(dirname "$0")/.." && pwd)
t=$(mktemp -d); trap 'rm -rf "$t"' EXIT
die() { echo "failed: $*" >&2; exit 1; }
mkdir "$t/bin"
cat > "$t/bin/adb" <<'EOF'
#!/bin/sh
seq 1200 | awk '{printf "%064d  /system/file%d\n", $1, $1}'
[ ! -e "$MARK" ] || echo 'setuid  /system/bin/new'
echo @end
EOF
chmod +x "$t/bin/adb"
export PATH=$t/bin:$PATH MARK=$t/mark
openssl req -x509 -newkey rsa:2048 -nodes -subj /CN=test -keyout "$t/k.pem" -out "$t/c.pem" 2>/dev/null
echo right > "$t/pass"; echo wrong > "$t/wrong"
openssl pkcs12 -export -inkey "$t/k.pem" -in "$t/c.pem" -out "$t/k.p12" -passout pass:right

"$here/filelist.sh" "$t/out" "$t/k.p12" "$t/pass" > /dev/null || die "first list"
cp -r "$t/out" "$t/before"
touch "$MARK"
! "$here/filelist.sh" "$t/out" "$t/k.p12" "$t/wrong" > /dev/null 2>&1 || die "a wrong password was accepted"
cmp "$t/before/system.sum" "$t/out/system.sum" || die "the list was replaced without a signature"
cmp "$t/before/system.sig" "$t/out/system.sig" || die "the signature was replaced"
# The next run still has to show the change.
"$here/filelist.sh" "$t/out" "$t/k.p12" "$t/pass" > "$t/shown"
grep -q '^> setuid  /system/bin/new$' "$t/shown" || die "the change is not shown"
openssl dgst -sha256 -prverify "$t/k.pem" -signature "$t/out/system.sig" "$t/out/system.sum" > /dev/null || die "signature"
[ "$(ls "$t/out")" = $'system.sig\nsystem.sum' ] || die "files left over"
echo ok
