# Kernel (isteğe bağlı)

İlk kurulum ROM'un kendi kerneliyle yapılır. Telefon sorunsuz açılınca bu kernel denenir; ROM'un iki riskli bellek ayarını ve aşağıdaki sürücü hatalarını düzeltir.

**Durum:** Yalnız 0001 ve 0002'yi içeren `-vince1` test telefonunda çalışıyor. 0003-0008'i içeren `-vince2` ve 0009-0026'yı da içeren `-vince3` henüz telefonda denenmedi. `-vince1` ile Wi-Fi, Bluetooth, arka kamera, algılayıcılar, şifreleme ve Garanti denendi; arama ve pil ömrü denenmedi. Açılış ve kaydırma süreleri ROM kerneliyle aynı düzeyde. ROM ayarından tek farkı kernel adı.

Ubuntu'nun clang 18'iyle derlenen ilk kernel `init` sırasında ölüp recovery'ye düştü. ROM'un sürümü (`r563880c`) zorunlu say.

0003-0008, aynı kernelin sonraki dalından ([imren0x/msm-4.19](https://github.com/imren0x/msm-4.19)) yazar bilgileri korunarak alındı. 0009-0026, [CIP 4.19](https://git.kernel.org/pub/scm/linux/kernel/git/cip/linux-cip.git) `cip135` ile `cip137` arasındaki commit'lerdir; satırları özgünleriyle aynıdır, 0009 iki commit'i birleştirir. Aralıkta 1605 commit var; yalnız uygulamalardan ya da ağdan ulaşılabilen hatalar seçildi, ötekiler açık kalır.

| Dosya | Ne yapar |
|---|---|
| `patches/0001-mm-swap-page-cluster-0.patch` | Takas zram'da olduğu için komşu sayfaları boşuna okumayı kapatır |
| `patches/0002-sysctl-bellek-yazma-sinirlari.patch` | ROM'un belleği ve diske yazmayı aşırı geciktiren değerlerini reddeder |
| `patches/0003`, `0004` | GPU yükünün fazla sayılmasını düzeltir; frekans gerçek yüke göre seçilir |
| `patches/0005`, `0006` | Ekran sürücüsünde boş işaretçi çökmesi; ekran zaman aşımında telefonu yeniden başlatmaz |
| `patches/0007` | USB dosya aktarımının "yükleniyor"da kalması ve bir kilit sızıntısı |
| `patches/0008` | Kameranın reddedilen önbellek eşitlemeleri |
| `patches/0009`-`0026` | Güvenlik düzeltmeleri: binder, USB, FUSE, IPv4, IPv6 ve Wi-Fi taraması |
| `vince.config` | Kernel adına `-vince3` ekler, `uname -r` ile ayırt edilir |
| `hz250.config` | Deneysel: 100 Hz yerine 250 Hz (`--hz250`) |
| `build.sh` | Derler, ROM'un `boot.img` dosyasında yalnız kerneli değiştirir |

Ağustos yapısının tam derleme ayarı kaynaktan kesin bilinmiyor. Bu yüzden `build.sh` ayarı tahmin etmez, ROM'un `boot.img` dosyasındaki gömülü ayarı temel alır. Ayarda KernelSU ya da SUSFS varsa ya da SELinux kapalıysa durur.

## Derleme

Linux ya da WSL2, yaklaşık 15 GB boş disk. Ubuntu'da:

```
sudo apt install clang lld llvm flex bison bc make libssl-dev python3 patch
git clone --no-checkout --depth 1 -b mika/personal https://github.com/imren0x/msm-4.19
git clone https://github.com/LineageOS/android_system_tools_mkbootimg mkbootimg
kernel/build.sh --kaynak msm-4.19 --rom-boot boot.img --mkbootimg mkbootimg
```

`kaynakta ... kaydı yok` derse dal ilerlemiştir: `git -C msm-4.19 fetch --depth 1 origin dd9b202f76c4ab65193125bcb330267e4a70ef11`

ROM'un cihaz ağacı Android'in clang `r563880c` sürümünü seçiyor. Actions işi onu kendisi indirir; elle derlerken `PATH` başına ekle.

Derlemeden sonra `out/ayar-farki.txt` okunur: yalnız kernel adı (ve `--hz250` ile zamanlayıcı) değişmiş olmalı. Derleyici sürümüyle ilgili satırlar normaldir.

## Deneme

`adb reboot bootloader` bu telefonu bir kez kapattı; kernel OrangeFox'tan yazılır. OrangeFox ayrı bölümde olduğu için kernel açılmazsa oradan geri dönülür.

```
adb push boot-vince.img boot.img /tmp/
adb shell "dd if=/tmp/boot-vince.img of=/dev/block/by-name/boot bs=1M conv=notrunc; sync"
adb shell "dd if=/dev/block/by-name/misc bs=2048 count=1 | tr -d '\\0'"
```

Son komut boş dönmeden yeniden başlatma. `boot-recovery` yazıyorsa birkaç saniye bekleyip yinele; yoksa telefon Android'i hiç denemeden recovery'ye döner ve sağlam kernel bozuk sanılır.

Geri dönüş: aynı `dd` komutu ROM'un `boot.img` dosyasıyla.

250 Hz yalnız akıcılık ölçülebilir biçimde artar ve pil belirgin azalmazsa kalır.
