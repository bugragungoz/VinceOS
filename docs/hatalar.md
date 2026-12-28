# ROM hataları

19 Ağustos 2026 yapısında, 28 Aralık 2026'da boştaki vince'te bulunanlar.

## Düzeltilenler

| Hata | Etkisi | Düzeltme |
|---|---|---|
| Keymaster kaydı 4.0, donanım 3.0 | Garanti açılmıyor, servis 5 saniyede bir çöküyor | [Anahtar deposu](anahtar-deposu.md) |
| `/data` şifresiz | Telefonu bulan dosyaları okur | [Şifreleme](sifreleme.md) |
| İki Wi-Fi ayar paketi aynı klasörde | 5 GHz ve hotspot ayarları dahil 13 ayar yüklenmiyor | [vendor](../vendor/README.md#yüklenmeyen-wi-fi-ayarları) |
| `/data` üzerinde `verity` özelliği yok | Android izin ve kısayol dosyalarını koruyamıyor, her yazışta hata basıyor | Aşağıda |
| Bellek ve disk yazma sınırları aşırı | Bellek geç boşalıyor; ani kapanışta daha çok veri kaybı riski | [Kernel](../kernel/README.md) |

`verity` OrangeFox'ta açılır, veri silmez:

```
adb shell "umount /sdcard; umount /data; e2fsck -fp /dev/block/by-name/userdata; tune2fs -O verity /dev/block/by-name/userdata; e2fsck -fn /dev/block/by-name/userdata"
```

## Bilinen, düzeltilmeyenler

- Qualcomm performans servisi uygulama açılışında görev almıyor (`Failed to perform launch boost`). İşlemci yine 2 GHz'e çıkıyor, bu yüzden etkisi küçük görünüyor. Nedeni bulunmadı.
- Wi-Fi ağları telefonun gerçek MAC adresini görüyor. Gizleme bu telefonda bağlantıyı bozuyor.
- Güvenlik yaması Ağustos 2026'da. Yenisi ancak yeni ROM yapısıyla gelir.
- `ss` komutu çöküyor; günlük kullanımı etkilemez.

## Güvenilirlik denetimi

| Denetlenen | Sonuç |
|---|---|
| İmza | Geliştiricinin özel anahtarı; herkese açık AOSP test anahtarı değil |
| Kök sertifikalar | 143 sertifikanın adları Google'ın Android 16 listesiyle aynı |
| `hosts` dosyası, cihaz yöneticisi, erişilebilirlik servisi | Temiz |
| Sistem paketleri | Tanınmayan uygulama yok |
| SELinux, `ro.debuggable` | `Enforcing`, 0 |

Bu denetim kötü niyetli bir şey bulmadı ama yokluğunu kanıtlamaz: hazır yapının kaynaktan aynen üretildiği doğrulanamadı. Bootloader açık olduğu için telefonu eline geçiren biri sistemi değiştirebilir.

## Görüşme kaydı

ROM'un Telefon uygulamasında vardır, eklenti gerekmez. Kod incelemesine göre:

- Türkiye için açık (`call_record_states.xml`).
- İki tarafın sesini kaydeder; ses yolları `mixer_paths_mtp.xml` içinde tanımlı.
- Karşı tarafa ses ya da bildirim göndermez.
- Görüşme ekranındaki düğmeyle başlatılır; MIUI'deki otomatik kayıt yoktur.

SIM olmadığı için gerçek görüşmede denenmedi. Google'ın Telefon uygulaması varsayılan yapılırsa bu özellik kaybolur; o uygulama kaydı karşıya duyurur.
