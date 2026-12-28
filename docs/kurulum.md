# Boştaki vince'e kurulum

Bu adımlar telefondaki her şeyi siler. Yalnız boştaki vince içindir.

Kurulumdan önce telefonda LunarisAOSP 3.12, KernelSU ve Play Integrity modülleri vardı. Banka denemesinin anlamlı olması için veri tamamen silinir ve bu modüller geri kurulmaz.

## Hazırlık

- [ ] LineageOS 23.2 zip'i (19 Ağustos), NikGapps Core (Android 16, arm64), OrangeFox R12.0 ya da TWRP 3.7.1 (16 Ağustos)
- [ ] MIUI geri dönüş paketi: V11.0.2.0.OEGMIXM, fastboot sürümü
- [ ] Lunaris 3.12 zip'i (ilk geri dönüş yolu)
- [ ] LineageOS zip'inin içindeki `boot.img` ayrı bir yere çıkarılmış
- [ ] `persist`, `modemst1`, `modemst2`, `fsg`, `boot` yedekleri var ve boyutları sıfırdan büyük (`persist` 33.554.432 bayt)
- [ ] Pil en az %60, telefondaki dosyalar bilgisayarda

Eksik yedek varsa recovery'de her bölüm için:

```
adb shell dd if=/dev/block/bootdevice/by-name/persist of=/sdcard/persist.img
adb pull /sdcard/persist.img
```

`persist`, `modemst1`, `modemst2` ve `fsg` telefona özeldir, IMEI bilgisi taşır. Bir telefonun yedeği öbürüne yazılmaz ve repoya konmaz (`.gitignore` engeller).

## Kurulum

1. Recovery'ye gir. OrangeFox kuruluysa yeterli; yoksa `fastboot flash recovery twrp.img`.
2. ROM ve NikGapps zip'lerini `adb push` ile at, SHA-256 değerlerini karşılaştır:
   `adb shell sha256sum /sdcard/*.zip`
3. Önce LineageOS, hemen ardından NikGapps. İlk açılıştan sonra NikGapps eklenmez.
4. [Şifreleme bloğunu yaz ve veriyi biçimlendir](sifreleme.md#uygulama).
5. Yeniden başlat. İlk açılış 28 Aralık denemesinde yaklaşık 85 saniye sürdü.

Kernel 4.9 kullanan bir ROM'un üstüne veri silmeden kurulmaz.

## İlk açılış

Geliştirici seçeneklerinden yalnız USB hata ayıklamayı aç, "Root yetkili hata ayıklama" kapalı kalsın.

```
python tools/vince.py kontrol
```

| Satır | Beklenen |
|---|---|
| SELinux | GEÇTİ, `Enforcing` |
| veri şifreleme | GEÇTİ, `encrypted`. KALDI ise [şifreleme bloğu](sifreleme.md) yazılmamıştır. |
| donanım anahtarı | GEÇTİ. KALDI ise [anahtar deposu blokları](anahtar-deposu.md) yazılmamıştır. |
| root izi | GEÇTİ |
| güvenlik yaması | UYARI, Ağustos 2026 |
| yapı parmak izi | UYARI, Pixel 2'ye ait olabilir ([açıklaması](bankalar.md#romun-kendi-parmak-izi)) |
| kernel | `4.19.325` ile başlar |

Sonra elle: arama (iki SIM), VoLTE, SMS, mobil veri, Wi-Fi, Bluetooth, GPS, iki kamera, parmak izi, hoparlör, şarj.

## Sonuç, 28 Aralık 2026

Boştaki vince, arka kamera algılayıcısı `ov12a10`.

| Denenen | Sonuç |
|---|---|
| `kontrol` | SELinux, şifreleme ve root izi GEÇTİ |
| Yeniden başlatma | 57 saniye, veriler yerinde |
| Arka kamera | 4000×3000 fotoğraf düzgün; bilinen çift görüntü hatası görülmedi |
| Ön kamera, video | 2592×1944 fotoğraf; 1080p sesli video |
| Hoparlör | Ses çıkışı hoparlöre gidiyor; kulakla dinlenmedi |
| Wi-Fi, Bluetooth | Açılıyor; bağlantı denenmedi |
| Bankalar, gündelik uygulamalar | [Banka tablosu](bankalar.md#banka-banka) |
| Parmak izi, SIM, GPS konumu | Denenmedi |

Açılıştan hemen sonra bir `rm` komutu bir kez `Bad address` verdi. Ardından 10 dosyalık yazma, kopyalama ve silme denemesi hatasız geçti.

Geliştirici, bu yapıda Goodix parmak izi okuyucusunun çalışmadığını bildirdi. Bu telefonda eski ROM `fpc` bildiriyordu.

## Yeni ROM yapısı çıkarsa

Önce [şifreleme uyarısını](sifreleme.md#rom-güncellemesi) oku.

Aynı geliştiricinin Kasım'daki kernel dalına KernelSU ve onu gizleyen SUSFS eklenmiş. Yeni yapıyı kurmadan önce `boot.img` dosyasını denetle:

```
kernel/build.sh --kaynak msm-4.19 --rom-boot boot.img --mkbootimg mkbootimg --yalniz-ayar
```

`root kodu açık` hatası verirse o yapı kullanılmaz.
