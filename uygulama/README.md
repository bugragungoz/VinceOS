# Vince

Tek APK: güç modları, tek dokunuşluk sistem ayarları, uygulamaları hızlandırma ve beş açık kaynak uygulama.

| İçindeki uygulama | Sürüm | Lisans |
|---|---|---|
| Shizuku | 13.6.0 | Apache 2.0 |
| SD Maid SE | 2.3.0-rc0 (FOSS) | GPL-3.0 |
| Material Files | 1.7.5 (F-Droid) | GPL-3.0 |
| GrapheneOS Kamera | 95 | MIT |
| Hypatia (antivirüs) | 3.18 | AGPL-3.0 |

Hepsi değiştirilmeden, özgün imzalarıyla APK'nın içinde taşınır ve uygulamadan tek dokunuşla kurulur. Ayrı simgeleri olur. Aynı süreçte birleştirilmediler: Shizuku'nun lisansı kendi uygulama kimliğinin başka uygulamada kullanılmasını yasaklıyor, öbür uygulamalar da onu bu kimlikle arıyor.

## Yetki

Önce root'a, yoksa Shizuku'ya bakar. Shizuku her açılışta kendiliğinden başlar: [sistem](../sistem/README.md).

Seçilen güç modu saklanır; yetki gelince kendiliğinden geri konur.

## Hızlı ayarlar

USB ve kablosuz hata ayıklama, geliştirici seçenekleri, şarjda ekranın açık kalması, hızlı animasyon, reklam engelleyen DNS ve otomatik döndürme. Anahtarlar telefondaki gerçek değeri gösterir.

- Bazı bankalar hata ayıklama açıkken uyarı verebilir. Bankaya girmeden önce kapat; Shizuku çalışmayı sürdürür.
- Kablosuz hata ayıklamada Android, ağ için kendi onayını ister.
- Reklam engelleyen DNS açıkken bütün adres sorguları AdGuard'a gider.
- "Bilinmeyen uygulama yükleme" izni Android'de uygulama başınadır. **APK yükleyebilen uygulamalar** listesinden verilir; işin bitince kapat.

## Antivirüs

Hypatia dosyaları bilinen zararlıların özetleriyle karşılaştırır, dosya göndermez. Yeni ya da değiştirilmiş zararlıyı yakalayamaz; Play Protect'in yerine geçmez.

İlk açılışta üç nokta > **Update databases**, sonra tarama düğmesi. Telefonda denendi: üç sınama dosyasını da yakaladı, tarama 24 saniye sürdü, taramadan sonra 110 MB bellek kullanıyordu. Sürekli tarama (`Realtime Scanner`) bu yüzden kapalı bırakıldı. Veritabanının son sürümü 27 Eylül 2026 tarihliydi.

## Kamera

ROM'un kamerasıyla aynı telefonda karşılaştırıldı:

| | ROM'unki (Aperture) | GrapheneOS Kamera |
|---|---|---|
| Soğuk açılış, ortanca | 637 ms | 481 ms |
| Çekim, flaş otomatik, karanlık | 2,0-2,3 sn | Flaş kapalı gelir |
| Çekim, flaş kapalı | 0,6-0,7 sn | 0,6-0,8 sn |

Asıl yavaşlık otomatik flaştandı. 4K videonun loş ışıkta 27 fps'e düşmesi büyük olasılıkla kameranın pozlamayı uzatmasındandır. Donanım düzeyi `LEVEL_3`; arka kamera 720p 120 fps bildiriyor, denenmedi. ROM'un kamerası silinmedi, kapatıldı; geri açmak için `adb shell pm enable org.lineageos.aperture`.

## Derleme

Android SDK (build-tools, android-36) ve JDK 17+ gerekir, Gradle gerekmez:

```
python uygulama/derle.py CALISMA_KLASORU ANAHTAR_KLASORU
```

Kurulum: `adb install -r CALISMA_KLASORU/vince.apk`

Araç resmi APK'ları indirir ve özetlerini denetler. Anahtar klasörü repoya konmaz; kaybolursa yeni sürüm eskisinin üstüne kurulamaz.
