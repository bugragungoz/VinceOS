# Boştaki vince'e kurulum

Bu adımlar telefondaki her şeyi siler. Yalnız boştaki vince içindir.

Telefonda LunarisAOSP 3.12, KernelSU ve Play Integrity modülleri var. Banka denemesinin anlamlı olması için veri tamamen silinir ve bu modüller geri kurulmaz.

## Hazırlık

- [ ] LineageOS 23.2 zip'i (18 Ağustos), NikGapps Core (Android 16, arm64), TWRP 3.7.1 (16 Ağustos)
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

1. `fastboot flash recovery twrp.img`, ardından tuşlarla doğrudan recovery'ye gir.
2. Format Data.
3. Recovery'yi yeniden başlat.
4. ROM ve NikGapps zip'lerini `adb push` ile at, SHA-256 değerlerini karşılaştır:
   `adb shell sha256sum /sdcard/*.zip`
5. Önce LineageOS, hemen ardından NikGapps. İlk açılıştan sonra NikGapps eklenmez.
6. Yeniden başlat. İlk açılış birkaç dakika sürebilir.

Kernel 4.9 kullanan bir ROM'un üstüne veri silmeden kurulmaz.

## İlk açılış

Geliştirici seçeneklerinden yalnız USB hata ayıklamayı aç, "Root yetkili hata ayıklama" kapalı kalsın.

```
python tools/vince.py kontrol
```

| Satır | Beklenen |
|---|---|
| SELinux | GEÇTİ, `Enforcing` |
| veri şifreleme | KALDI, `unencrypted` (bilinen sorun, [açıklaması](sifreleme.md)) |
| root izi | GEÇTİ |
| güvenlik yaması | UYARI, Ağustos 2026 |
| yapı parmak izi | UYARI, Pixel 2'ye ait olabilir ([açıklaması](bankalar.md#romun-kendi-parmak-izi)) |
| kernel | `4.19.325` ile başlar |

Sonra elle: arama (iki SIM), VoLTE, SMS, mobil veri, Wi-Fi, Bluetooth, GPS, iki kamera, parmak izi, hoparlör, şarj.

## Yeni ROM yapısı çıkarsa

Aynı geliştiricinin Kasım'daki kernel dalına KernelSU ve onu gizleyen SUSFS eklenmiş. Yeni yapıyı kurmadan önce `boot.img` dosyasını denetle:

```
kernel/build.sh --kaynak msm-4.19 --rom-boot boot.img --mkbootimg mkbootimg --yalniz-ayar
```

`root kodu açık` hatası verirse o yapı kullanılmaz.
