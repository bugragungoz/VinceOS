# Vince Merkez

Tek APK: güç modları, hızlı ayarlar düğmesi, uygulamaları hızlandırma ve üç açık kaynak uygulama.

| İçindeki uygulama | Sürüm | Lisans |
|---|---|---|
| Shizuku | 13.6.0 | Apache 2.0 |
| SD Maid SE | 2.3.0-rc0 (FOSS) | GPL-3.0 |
| Material Files | 1.7.5 (F-Droid) | GPL-3.0 |

Üçü değiştirilmeden, özgün imzalarıyla APK'nın içinde taşınır ve uygulamadan tek dokunuşla kurulur. Ayrı simgeleri olur. Aynı süreçte birleştirilmediler: Shizuku'nun lisansı kendi uygulama kimliğinin başka uygulamada kullanılmasını yasaklıyor, öbür uygulamalar da onu bu kimlikle arıyor.

## Yetki

Önce root'a, yoksa Shizuku'ya bakar. Root'suz telefonda Shizuku her yeniden başlatmadan sonra bir kez başlatılmalıdır (Shizuku içindeki kablosuz hata ayıklama adımları ya da bilgisayardan):

```
adb shell "$(adb shell pm path moe.shizuku.privileged.api | sed 's/package://;s/base.apk.*//')lib/arm64/libshizuku.so"
```

Seçilen güç modu saklanır; yetki gelince kendiliğinden geri konur.

Bazı bankalar USB ya da kablosuz hata ayıklama açıkken uyarı verebilir. Bankaya girmeden önce kapat.

## Derleme

Android SDK (build-tools, android-36) ve JDK 17+ gerekir, Gradle gerekmez:

```
python uygulama/derle.py CALISMA_KLASORU ANAHTAR_KLASORU
```

Araç resmi APK'ları indirir ve özetlerini denetler. Anahtar klasörü repoya konmaz; kaybolursa yeni sürüm eskisinin üstüne kurulamaz.
