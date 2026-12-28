#!/usr/bin/env bash
# Yalnız kerneli derler ve ROM'un kendi boot.img dosyasına yerleştirir.
# Telefona hiçbir şey yazmaz. Linux ya da WSL2 içinde çalışır.
#
#   kernel/build.sh --kaynak msm-4.19 --rom-boot boot.img --mkbootimg mkbootimg \
#                   [--hz250] [--yalniz-ayar] [--cikti out]
set -euo pipefail

TEMEL=dd9b202f76c4ab65193125bcb330267e4a70ef11
BOOT_SINIRI=67108864 # BOARD_BOOTIMAGE_PARTITION_SIZE
BURASI=$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)

dur() { echo "HATA: $*" >&2; exit 1; }

kaynak='' rom_boot='' mkbootimg='' cikti=out hz250=0 yalniz_ayar=0
while [ $# -gt 0 ]; do
	case $1 in
	--kaynak | --rom-boot | --mkbootimg | --cikti)
		[ $# -ge 2 ] || dur "$1 bir değer ister"
		case $1 in
		--kaynak) kaynak=$2 ;;
		--rom-boot) rom_boot=$2 ;;
		--mkbootimg) mkbootimg=$2 ;;
		--cikti) cikti=$2 ;;
		esac
		shift 2
		;;
	--hz250) hz250=1; shift ;;
	--yalniz-ayar) yalniz_ayar=1; shift ;;
	*) sed -n '2,6p' "$0"; exit 2 ;;
	esac
done
[ -n "$kaynak" ] && [ -n "$rom_boot" ] && [ -n "$mkbootimg" ] ||
	dur "--kaynak, --rom-boot ve --mkbootimg gerekli"
[ -f "$rom_boot" ] || dur "boot.img yok: $rom_boot"
[ -f "$mkbootimg/unpack_bootimg.py" ] || dur "unpack_bootimg.py yok: $mkbootimg"
git -C "$kaynak" cat-file -e "$TEMEL^{commit}" 2>/dev/null ||
	dur "kaynakta $TEMEL kaydı yok"
[ ! -e "$cikti" ] || dur "çıktı klasörü zaten var: $cikti"

kaynak=$(cd "$kaynak" && pwd)
mkbootimg=$(cd "$mkbootimg" && pwd)
rom_boot=$(readlink -f "$rom_boot")
mkdir -p "$cikti"
cikti=$(cd "$cikti" && pwd)

echo "== ROM boot.img açılıyor"
python3 "$mkbootimg/unpack_bootimg.py" --boot_img "$rom_boot" --out "$cikti/rom" \
	--format=mkbootimg -0 >"$cikti/mkbootimg.args"

echo "== Kaynak kopyalanıyor ve yamalanıyor"
mkdir "$cikti/src" "$cikti/obj"
git -C "$kaynak" archive "$TEMEL" | tar -x -C "$cikti/src"
for y in "$BURASI"/patches/*.patch; do
	patch -d "$cikti/src" -p1 --fuzz=0 <"$y"
done

echo "== ROM kernelinin ayarı çıkarılıyor"
"$cikti/src/scripts/extract-ikconfig" "$cikti/rom/kernel" >"$cikti/rom.config" ||
	dur "ROM kernelinde gömülü ayar bulunamadı"

# Kernelin sağlaması gerekenler; birleştirmeden önce ROM'da, sonra bizim ayarda aranır.
ayar_denetle() {
	local s
	for s in SECURITY_SELINUX ZRAM IKCONFIG MACH_XIAOMI_VINCE F2FS_FS FS_ENCRYPTION; do
		grep -qx "CONFIG_$s=y" "$1" || dur "$2: CONFIG_$s açık değil"
	done
	if grep -E '^CONFIG_(KSU|KERNELSU|SUSFS)[A-Z0-9_]*=' "$1"; then
		dur "$2: root kodu açık, bu temel kullanılamaz"
	fi
}
ayar_denetle "$cikti/rom.config" "ROM kerneli"

parcalar=("$BURASI/vince.config")
[ $hz250 = 0 ] || parcalar+=("$BURASI/hz250.config")
cp "$cikti/rom.config" "$cikti/obj/.config"
cat "${parcalar[@]}" | while IFS= read -r satir; do
	ad=$(sed -nE 's/^(# )?(CONFIG_[A-Za-z0-9_]+)( is not set|=.*)$/\2/p' <<<"$satir")
	[ -n "$ad" ] || continue
	sed -i -E "/^(# )?$ad(=| is not set)/d" "$cikti/obj/.config"
	printf '%s\n' "$satir" >>"$cikti/obj/.config"
done

if [ $yalniz_ayar = 1 ]; then
	ayar_denetle "$cikti/obj/.config" "Birleşik ayar"
	diff <(sort "$cikti/rom.config") <(sort "$cikti/obj/.config") || true
	echo "Ayar hazır, derleme yapılmadı: $cikti/obj/.config"
	exit 0
fi

echo "== Derleniyor"
export KBUILD_BUILD_USER=vince KBUILD_BUILD_HOST=local
yap() { make -C "$cikti/src" O="$cikti/obj" ARCH=arm64 LLVM=1 LLVM_IAS=1 -j"$(nproc)" "$@"; }
yap olddefconfig
ayar_denetle "$cikti/obj/.config" "Son ayar"
if [ $hz250 = 1 ]; then beklenen=250; else beklenen=$(sed -n 's/^CONFIG_HZ=//p' "$cikti/rom.config"); fi
grep -qx "CONFIG_HZ=$beklenen" "$cikti/obj/.config" || dur "CONFIG_HZ $beklenen olmadı"
diff <(sort "$cikti/rom.config") <(sort "$cikti/obj/.config") >"$cikti/ayar-farki.txt" || true
yap Image.gz-dtb

echo "== boot.img paketleniyor"
cp "$cikti/obj/arch/arm64/boot/Image.gz-dtb" "$cikti/rom/kernel"
xargs -0 python3 "$mkbootimg/mkbootimg.py" --output "$cikti/boot-vince.img" <"$cikti/mkbootimg.args"
boyut=$(stat -c %s "$cikti/boot-vince.img")
[ "$boyut" -le "$BOOT_SINIRI" ] || dur "boot-vince.img bölüme sığmıyor ($boyut bayt)"
sha256sum "$cikti/boot-vince.img"
echo "Ayar farkını oku: $cikti/ayar-farki.txt"
