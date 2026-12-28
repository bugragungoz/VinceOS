# Kurulum

**Bu adımlar telefondaki her şeyi siler.** Bootloader açık olmalı.

Önceki ROM'dan kalan root ve Play Integrity modülleri banka uygulamalarını etkileyebilir. Veri bu yüzden tamamen silinir ve modüller geri kurulmaz.

## Hazırlık

- [ ] LineageOS 23.2 zip'i (19 Ağustos), NikGapps Core (Android 16, arm64), OrangeFox R12.0 ya da TWRP 3.7.1 (16 Ağustos)
- [ ] MIUI geri dönüş paketi: V11.0.2.0.OEGMIXM, fastboot sürümü
- [ ] Şu an kullandığın ROM'un zip'i (ilk geri dönüş yolu)
- [ ] LineageOS zip'inin içindeki `boot.img` ayrı bir yere çıkarılmış
- [ ] `persist`, `modemst1`, `modemst2`, `fsg`, `boot` yedekleri var ve boyutları sıfırdan büyük (`persist` 33.554.432 bayt)
- [ ] Pil en az %60, telefondaki dosyalar bilgisayarda

Eksik yedek varsa recovery'de her bölüm için:

```
adb shell dd if=/dev/block/bootdevice/by-name/persist of=/sdcard/persist.img
adb pull /sdcard/persist.img
```

`persist`, `modemst1`, `modemst2` ve `fsg` telefona özeldir, IMEI bilgisi taşır. Bir telefonun yedeği öbürüne yazılmaz ve repoya konmaz (`.gitignore` engeller).

Denenen dosyalar. Başka sürüm kullanılırsa belgelerdeki blok numaraları tutmayabilir:

| Dosya | SHA-256 |
|---|---|
| `lineage-23.2-20260819-UNOFFICIAL-vince.zip` | `55856f4a47d82e3f59fba5f1d15cac65ee1c3b2a48a45cfe1c5e8f8776f58e72` |
| `NikGapps-core-arm64-16-20260222-signed.zip` | `db4ee632ce0d2a1df864bdbccccd38ddd1b018ce9f4b525e9a60aff009e4fec5` |

## Kurulum

1. Recovery'ye gir: telefon kapalıyken Ses Açma + Güç. OrangeFox kuruluysa yeterli; yoksa fastboot'ta (kapalıyken Ses Kısma + Güç) `fastboot flash recovery twrp.img`.
2. ROM ve NikGapps zip'lerini `adb push` ile at, SHA-256 değerlerini yukarıdaki tabloyla karşılaştır:
   `adb shell sha256sum /sdcard/*.zip`
3. Önce LineageOS, hemen ardından NikGapps. İlk açılıştan sonra NikGapps eklenmez.
4. Önce [şifreleme](sifreleme.md#uygulama) bloğunu, sonra [anahtar deposu](anahtar-deposu.md#uygulama) bloklarını yaz. Veriyi ikisinden sonra **bir kez** biçimlendir.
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

Test telefonu, arka kamera algılayıcısı `ov12a10`.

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

Geliştirici, bu yapıda Goodix parmak izi okuyucusunun çalışmadığını bildirdi. Test telefonundaki okuyucu `fpc`.

## Yeni ROM yapısı çıkarsa

Önce [şifreleme uyarısını](sifreleme.md#rom-güncellemesi) oku.

Aynı geliştiricinin Kasım'daki kernel dalına KernelSU ve onu gizleyen SUSFS eklenmiş. Yeni yapıyı kurmadan önce `boot.img` dosyasını denetle:

```
kernel/build.sh --kaynak msm-4.19 --rom-boot boot.img --mkbootimg mkbootimg --yalniz-ayar
```

`root kodu açık` hatası verirse o yapı kullanılmaz.
