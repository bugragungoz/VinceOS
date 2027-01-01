#!/usr/bin/env bash
# Builds the kernel the way a full ROM build does: settings from the device tree, old GNU tools next to clang.
# Compares its settings with those of build.sh, which made the tested kernel. Makes no boot image.
#
#   kernel/rom-build.sh SOURCE BUILD_SH_OUT GCC64_BIN GCC32_BIN OUT
set -euo pipefail

die() { echo "ERROR: $*" >&2; exit 1; }
[ $# = 5 ] || { sed -n '5p' "$0"; exit 2; }
here=$(cd "$(dirname "$0")" && pwd)
source=$(cd "$1" && pwd) tested=$(cd "$2" && pwd) gcc64=$(cd "$3" && pwd) gcc32=$(cd "$4" && pwd)
[ ! -e "$5" ] || die "output folder exists: $5"
mkdir -p "$5/src" "$5/obj"
out=$(cd "$5" && pwd)
base=$(sed -n 's/^BASE=//p' "$here/build.sh")

git -C "$source" archive "$base" | tar -x -C "$out/src"
cat "$here"/patches/*.patch | patch -s -d "$out/src" -p1 --fuzz=0

# From kernel.mk and BoardConfigKernel.mk of vendor/lineage
export PATH=$PATH:$gcc32:$gcc64 KBUILD_BUILD_USER=vince KBUILD_BUILD_HOST=local
mk() {
	make -C "$out/src" O="$out/obj" -j"$(nproc)" LD=ld.lld AR=llvm-ar LLVM=1 ARCH=arm64 \
		CROSS_COMPILE="$gcc64/aarch64-linux-android-" \
		CROSS_COMPILE_ARM32="$gcc32/arm-linux-androidkernel-" CROSS_COMPILE_COMPAT="$gcc32/arm-linux-androidkernel-" \
		CLANG_TRIPLE=aarch64-linux-gnu- CC=clang "$@"
}
# TARGET_KERNEL_CONFIG of device/xiaomi/vince, then TARGET_KERNEL_CONFIG_EXT of vendor/vince
configs=$out/src/arch/arm64/configs/vendor
cp "$configs/msm8953-perf_defconfig" "$out/obj/.config"
mk olddefconfig >/dev/null
for c in "$configs/akari.config" "$here/vince.config"; do
	"$out/src/scripts/kconfig/merge_config.sh" -m -O "$out/obj" "$out/obj/.config" "$c" >/dev/null
	mk olddefconfig >/dev/null
done

echo "== Settings: < tested kernel, > ROM build"
diff <(grep CONFIG_ "$tested/obj/.config" | sort) <(grep CONFIG_ "$out/obj/.config" | sort) | tee "$out/settings.diff" || true
mk Image.gz-dtb
ls -l "$tested/obj/arch/arm64/boot/Image.gz-dtb" "$out/obj/arch/arm64/boot/Image.gz-dtb"
echo "$(wc -l <"$out/settings.diff") lines of settings differ"
