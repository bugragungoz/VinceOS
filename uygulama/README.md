# Vince

Tek APK: güç modları, hızlı ayarlar düğmesi, uygulamaları hızlandırma ve dört açık kaynak uygulama.

| İçindeki uygulama | Sürüm | Lisans |
|---|---|---|
| Shizuku | 13.6.0 | Apache 2.0 |
| SD Maid SE | 2.3.0-rc0 (FOSS) | GPL-3.0 |
| Material Files | 1.7.5 (F-Droid) | GPL-3.0 |
| GrapheneOS Kamera | 95 | MIT |

Hepsi değiştirilmeden, özgün imzalarıyla APK'nın içinde taşınır ve uygulamadan tek dokunuşla kurulur. Ayrı simgeleri olur. Aynı süreçte birleştirilmediler: Shizuku'nun lisansı kendi uygulama kimliğinin başka uygulamada kullanılmasını yasaklıyor, öbür uygulamalar da onu bu kimlikle arıyor.

## Yetki

Önce root'a, yoksa Shizuku'ya bakar. Shizuku her açılışta kendiliğinden başlar: [sistem](../sistem/README.md).

Seçilen güç modu saklanır; yetki gelince kendiliğinden geri konur.

Bazı bankalar USB ya da kablosuz hata ayıklama açıkken uyarı verebilir. Bankaya girmeden önce kapat.

## Kamera

ROM'un kamerasıyla aynı telefonda karşılaştırıldı:

| | ROM'unki (Aperture) | GrapheneOS Kamera |
|---|---|---|
| Soğuk açılış, ortanca | 637 ms | 481 ms |
| Çekim, flaş otomatik, karanlık | 2,0-2,3 sn | Flaş kapalı gelir |
| Çekim, flaş kapalı | 0,6-0,7 sn | 0,6-0,8 sn |

Asıl yavaşlık otomatik flaştandı. ROM'un kamerası silinmedi, kapatıldı; geri açmak için `adb shell pm enable org.lineageos.aperture`.

## Derleme

Android SDK (build-tools, android-36) ve JDK 17+ gerekir, Gradle gerekmez:

```
python uygulama/derle.py CALISMA_KLASORU ANAHTAR_KLASORU
```

Araç resmi APK'ları indirir ve özetlerini denetler. Anahtar klasörü repoya konmaz; kaybolursa yeni sürüm eskisinin üstüne kurulamaz.
