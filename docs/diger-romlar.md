# Öbür vince ROM'ları

28 Aralık 2026'da kaynak depolarının son değişiklikleri okundu; ROM'lar telefona kurulmadı. Bugün düzenli güncellenen resmî vince ROM'u yok. Evolution X'in son yapısı Ekim 2025 (Android 15).

Kurulu ROM, [Project-Nightcord](https://github.com/Project-Nightcord/android_device_xiaomi_vince) cihaz ağacı ve [imren0x/msm-4.19](https://github.com/imren0x/msm-4.19) kerneliyle örtüşüyor.

## Kernel

| Düzeltme | Durum |
|---|---|
| GPU yükü fazla sayılıyor ([f389bcfb](https://github.com/imren0x/msm-4.19/commit/f389bcfb), [1ed72c63](https://github.com/imren0x/msm-4.19/commit/1ed72c63)) | [Kernele](../kernel/README.md) alındı |
| Ekran sürücüsünde boş işaretçi; zaman aşımında telefonu yeniden başlatma ([9b33d3c9](https://github.com/imren0x/msm-4.19/commit/9b33d3c9), [c0e4bb8e](https://github.com/imren0x/msm-4.19/commit/c0e4bb8e)) | Alındı |
| USB dosya aktarımı "yükleniyor"da kalıyor ([0a49db14](https://github.com/imren0x/msm-4.19/commit/0a49db14)) | Alındı |
| Kamera arabelleğinde reddedilen önbellek eşitlemesi ([b1e8b33c](https://github.com/imren0x/msm-4.19/commit/b1e8b33c)) | Alındı |
| cip135 yerine cip137 güvenlik güncellemesi | Bekliyor: dal ayrışmış, 2331 değişiklik; ayrı iş |

## Kamera sürücüsü

Nightcord'un [kamera düzeltmeleri](https://github.com/Project-Nightcord/android_device_xiaomi_vince_camera) büyük olasılıkla ROM'da zaten var: kurulu `camera.msm8953.so` o kaynağın satır numaralarını taşıyor. Yeniden derlemenin yararı yok. `e5b7ba6db` alınmamalı: doğru bir temizlik döngüsünü bozuyor.

## Öbürleri

| Kaynak | Bulunan | Karar |
|---|---|---|
| [zrDroid](https://github.com/zrDroid/android_device_xiaomi_mithorium-common/pull/25) | Performans servisinin eksik iki kütüphanesi | **Aday.** Kardeş telefonda rastgele yeniden başlatma görülüp geri alınmış, sonra yeniden konmuş |
| [rayrzy-labs](https://github.com/rayrzy-labs/android_device_xiaomi_vince) | Görüşmede ahize ve mikrofon seviyesi 92-96; bizde 84 | **Aday.** Yankı ve cızırtı yapabilir, SIM'le denenecek |
| [Evolution X](https://github.com/Evolution-X-Devices/device_xiaomi_vince) | Hızlı animasyonlar, şarj denetimi, FM radyo | Bizde var |
| Evolution X | Hotspot'ta WPA3, Dolby | Alınmadı: WPA3 denenmedi, Dolby kapalı kaynak |
| Evolution X | `spoof encryption` | Alınmaz: şifresiz telefonu şifreli gösterir. Bizde veri gerçekten şifreli |
| Eternyxprjkt, neophyteprjkt | Qualcomm ısı servislerini kaldırma | Alınmaz: ısınma korumasını azaltır |

## Android 16'da kardeş telefonlardan gelen şikâyetler

LineageOS hata listesinden, vince'te görülmedi; SIM takılınca bakılacak: mobil veri açılmaması ([10262](https://gitlab.com/LineageOS/issues/android/-/issues/10262)), aramaların kurulamaması ([10119](https://gitlab.com/LineageOS/issues/android/-/issues/10119)), düşük mikrofon sesi ([9631](https://gitlab.com/LineageOS/issues/android/-/issues/9631)). Bu vince yapısı için herkese açık hata kaydı bulunamadı.
