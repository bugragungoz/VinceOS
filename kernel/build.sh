#!/usr/bin/env bash
# Builds the kernel and puts it into the ROM's own boot.img. Linux or WSL2.
#
#   kernel/build.sh --source msm-4.19 --rom-boot boot.img --mkbootimg mkbootimg \
#                   [--hz250] [--config-only] [--out out]
set -euo pipefail

BASE=dd9b202f76c4ab65193125bcb330267e4a70ef11
BOOT_LIMIT=67108864 # BOARD_BOOTIMAGE_PARTITION_SIZE
HERE=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)

die() { echo "ERROR: $*" >&2; exit 1; }

source='' rom_boot='' mkbootimg='' out=out hz250=0 config_only=0
while [ $# -gt 0 ]; do
	case $1 in
	--source | --rom-boot | --mkbootimg | --out)
		[ $# -ge 2 ] || die "$1 needs a value"
		case $1 in
		--source) source=$2 ;;
		--rom-boot) rom_boot=$2 ;;
		--mkbootimg) mkbootimg=$2 ;;
		--out) out=$2 ;;
		esac
		shift 2
		;;
	--hz250) hz250=1; shift ;;
	--config-only) config_only=1; shift ;;
	*) sed -n '2,5p' "$0"; exit 2 ;;
	esac
done
[ -n "$source" ] && [ -n "$rom_boot" ] && [ -n "$mkbootimg" ] ||
	die "--source, --rom-boot and --mkbootimg are required"
[ -f "$rom_boot" ] || die "no boot.img: $rom_boot"
[ -f "$mkbootimg/unpack_bootimg.py" ] || die "no unpack_bootimg.py in $mkbootimg"
git -C "$source" cat-file -e "$BASE^{commit}" 2>/dev/null || die "commit $BASE is not in $source"
[ ! -e "$out" ] || die "output folder exists: $out"

source=$(cd "$source" && pwd)
mkbootimg=$(cd "$mkbootimg" && pwd)
rom_boot=$(readlink -f "$rom_boot")
mkdir -p "$out"
out=$(cd "$out" && pwd)

echo "== Unpacking the ROM's boot.img"
python3 "$mkbootimg/unpack_bootimg.py" --boot_img "$rom_boot" --out "$out/rom" \
	--format=mkbootimg -0 >"$out/mkbootimg.args"

echo "== Patching the source"
mkdir "$out/src" "$out/obj"
git -C "$source" archive "$BASE" | tar -x -C "$out/src"
for p in "$HERE"/patches/*.patch; do
	patch -d "$out/src" -p1 --fuzz=0 <"$p"
done

echo "== Reading the ROM kernel's config"
"$out/src/scripts/extract-ikconfig" "$out/rom/kernel" >"$out/rom.config" ||
	die "the ROM kernel has no embedded config"

check_config() {
	local o
	for o in SECURITY_SELINUX ZRAM IKCONFIG MACH_XIAOMI_VINCE F2FS_FS FS_ENCRYPTION; do
		grep -qx "CONFIG_$o=y" "$1" || die "$2: CONFIG_$o is off"
	done
	if grep -E '^CONFIG_(KSU|KERNELSU|SUSFS)[A-Z0-9_]*=' "$1"; then
		die "$2: root code is on"
	fi
}
check_config "$out/rom.config" "ROM kernel"

fragments=("$HERE/vince.config")
[ $hz250 = 0 ] || fragments+=("$HERE/hz250.config")
cp "$out/rom.config" "$out/obj/.config"
cat "${fragments[@]}" | while IFS= read -r line; do
	name=$(sed -nE 's/^(# )?(CONFIG_[A-Za-z0-9_]+)( is not set|=.*)$/\2/p' <<<"$line")
	[ -n "$name" ] || continue
	sed -i -E "/^(# )?$name(=| is not set)/d" "$out/obj/.config"
	printf '%s\n' "$line" >>"$out/obj/.config"
done

if [ $config_only = 1 ]; then
	check_config "$out/obj/.config" "merged config"
	diff <(sort "$out/rom.config") <(sort "$out/obj/.config") || true
	echo "Config only: $out/obj/.config"
	exit 0
fi

echo "== Building"
export KBUILD_BUILD_USER=vince KBUILD_BUILD_HOST=local
mk() { make -C "$out/src" O="$out/obj" ARCH=arm64 LLVM=1 LLVM_IAS=1 -j"$(nproc)" "$@"; }
mk olddefconfig
check_config "$out/obj/.config" "final config"
if [ $hz250 = 1 ]; then hz=250; else hz=$(sed -n 's/^CONFIG_HZ=//p' "$out/rom.config"); fi
grep -qx "CONFIG_HZ=$hz" "$out/obj/.config" || die "CONFIG_HZ is not $hz"
diff <(sort "$out/rom.config") <(sort "$out/obj/.config") >"$out/config.diff" || true
mk Image.gz-dtb

echo "== Packing boot.img"
cp "$out/obj/arch/arm64/boot/Image.gz-dtb" "$out/rom/kernel"
xargs -0 python3 "$mkbootimg/mkbootimg.py" --output "$out/boot-vince.img" <"$out/mkbootimg.args"
size=$(stat -c %s "$out/boot-vince.img")
[ "$size" -le "$BOOT_LIMIT" ] || die "boot-vince.img does not fit ($size bytes)"
cat "$out/config.diff"
sha256sum "$out/boot-vince.img"
