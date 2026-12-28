# Kernel (isteğe bağlı)

İlk kurulum ROM'un kendi kerneliyle yapılır. Telefon sorunsuz açılınca bu kernel denenir; ROM'un iki riskli bellek ayarını düzeltir.

**Durum:** İki yamayla hatasız derlendi (28 Aralık 2026, Ubuntu 24.04, clang 18, 4 çekirdekte yaklaşık 11 dakika). Derlemede ROM'un gömülü ayarı yerine geliştiricinin `msm8953-perf_defconfig` + `akari.config` tarifi kullanıldı, çünkü ROM dosyası o ortamda yoktu. Ardından gerçek ROM `boot.img` dosyasıyla GitHub Actions'ta yeniden derlendi (`kernel` işi, elle başlatılır). Ayar farkı yalnız kernel adı ve derleyici sürümü. Telefonda henüz çalıştırılmadı.

| Dosya | Ne yapar |
|---|---|
| `patches/0001-mm-swap-page-cluster-0.patch` | Takas zram'da olduğu için komşu sayfaları boşuna okumayı kapatır |
| `patches/0002-sysctl-bellek-yazma-sinirlari.patch` | ROM'un belleği ve diske yazmayı aşırı geciktiren değerlerini reddeder |
| `vince.config` | Kernel adına `-vince1` ekler, `uname -r` ile ayırt edilir |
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

ROM'un cihaz ağacı Android'in clang `r563880c` sürümünü seçiyor. Ubuntu 24.04'ün clang 18'i de derliyor; telefonda sorun çıkarsa önce ROM'un sürümüyle yeniden derle.

Derlemeden sonra `out/ayar-farki.txt` okunur: yalnız kernel adı (ve `--hz250` ile zamanlayıcı) değişmiş olmalı. Derleyici sürümüyle ilgili satırlar normaldir.

## Deneme

Önce kalıcı yazmadan: `fastboot boot out/boot-vince.img`. Yeniden başlatınca ROM'un kerneli geri gelir. Arama, Wi-Fi, kamera, parmak izi ve ses sorunsuzsa ve `olc` sonucu iyileştiyse `fastboot flash boot out/boot-vince.img`.

250 Hz yalnız akıcılık ölçülebilir biçimde artar ve pil belirgin azalmazsa kalır.
