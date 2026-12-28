# Vince

Tek APK: güç modları, tek dokunuşluk ayarlar, pil koruması, arama süzgeci, üç parmakla ekran görüntüsü, uygulama kilidi, SMS kodu kopyalama ve altı açık kaynak uygulama.

| İçindeki uygulama | Sürüm | Lisans |
|---|---|---|
| Shizuku | 13.6.0 | Apache 2.0 |
| SD Maid SE | 2.3.0-rc0 (FOSS) | GPL-3.0 |
| Material Files | 1.7.5 (F-Droid) | GPL-3.0 |
| GrapheneOS Kamera | 95 | MIT |
| Hypatia (antivirüs) | 3.18 | AGPL-3.0 |
| IR Blaster (kızılötesi kumanda) | 3.5.0 | GPL-3.0 |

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

## Pil koruması ve şarj bilgisi

Uygulama başına üç seviye vardır:

| Seviye | Etki |
|---|---|
| Normal | Uygulamanın ilk ayarına döner |
| Koru | Arka plan işleri ve eşitleme seyrekleşir; anlık bildirimler gelir, öbürleri gecikebilir |
| Aşırı koru | Bildirim, eşitleme ve alarmlar durur ya da çok gecikir; arkada kalan uygulama kapatılır |

Banka ve mesajlaşma uygulamalarında aşırı koruma önerilmez. Vince'i kaldırmadan önce uygulamaları Normal'e döndür.

**Şarj bilgisi** fiş takılıyken akım, güç, ısı ve kalan süreyi bildirimde gösterir; seçilen pil ve ısı sınırında uyarır. Android'in "şarj oluyor" kararını 15 dakikadan 1 saniyeye indirir; kapatınca eski değere döner.

## Aramalar

Vince, Android'in arama tarama uygulaması seçilirse aramaları telefondaki kurallarla susturur ya da reddeder: engel listesi ve ön ek, gizli, 0850/444, yurt dışı, rehberde olmayan ve doğrulanamayan numaralar. Rehberdekiler ve acil çağrılar geçer; 112 arandıktan sonra 48 saat hiçbir arama engellenmez. Çevrimiçi spam veritabanı yoktur: Google kendi veritabanını başka uygulamalara açmıyor.

## Ekran ve gizlilik

- **Üç parmakla ekran görüntüsü:** üç parmak birlikte aşağı kaydırılır. Hareket tanınana kadar alttaki uygulama da dokunuşu görür.
- **Uygulama kilidi:** açılışta parmak izi ya da ekran kilidi sorar; telefonda ekran kilidi olmalıdır. Bu bir gizlilik perdesidir, şifreleme değildir: uygulama kısa bir an görünebilir, son uygulamalardaki küçük resim ve bildirimler gizlenmez.

İkisini de Shizuku'nun başlattığı ayrı bir süreç yürütür. Shizuku kapalıyken çalışmazlar.

## SMS kodu

Giriş kodları panoya alınır, 1 dakika sonra silinir. Ödeme, şifre değişikliği ve yeni cihaz kodlarında, bir de cep numarasından gelenlerde önce gönderen ve tutar gösterilir; kopyalamak için dokunmak gerekir. Kod bildirime ya da dosyaya yazılmaz, telefondan çıkmaz.

## Denenenler

28 Aralık 2026, test telefonu, `-vince3` kernel:

| Özellik | Sonuç |
|---|---|
| Üç parmak | Sanal dokunmatik panelde 7 hareket: yalnız iki geçerli olan görüntü aldı. Shizuku kapanınca 25 saniyede, yeniden başlatmada kendiliğinden döndü. Gerçek parmakla denenmedi |
| Pil koruması | Üç seviye de uygulandı, aşırı koruma yeniden başlatmadan sonra korundu. Bildirim gecikmesi ölçülmedi |
| Şarj bilgisi | Başlama, uyarı ve fiş çekince kapanma çalıştı. Pil %100 olduğu için akım ölçümü denenmedi |
| Arama süzgeci | Sahte aramada engelli numara çalmadı, öbürü çaldı. SIM'le denenmedi |
| SMS kodu | Örnek mesajla kopyalama, 66 saniye sonra boş pano, ödeme kodunda bekleme. Gerçek SMS'le denenmedi |
| Uygulama kilidi | Kilitleme denenmedi: test telefonunda ekran kilidi yok |
| IR Blaster | Kızılötesi verici sinyali gönderdiğini bildirdi. Gerçek televizyonla denenmedi |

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

Mantık sınamaları `deneme/` altındadır; telefon gerektirmez.

Android SDK (build-tools, android-36) ve JDK 17+ gerekir, Gradle gerekmez:

```
python uygulama/derle.py CALISMA_KLASORU ANAHTAR_KLASORU
```

Kurulum: `adb install -r CALISMA_KLASORU/vince.apk`

Araç resmi APK'ları indirir ve özetlerini denetler. Anahtar klasörü repoya konmaz; kaybolursa yeni sürüm eskisinin üstüne kurulamaz.
