# Öbür vince ROM'ları

28 Aralık 2026'da kaynak depolarının son değişiklikleri okundu; ROM'lar telefona kurulmadı. Bugün düzenli güncellenen resmî vince ROM'u yok. Evolution X'in son yapısı Ekim 2025 (Android 15).

| Kaynak | Bulunan | Karar |
|---|---|---|
| [rayrzy-labs](https://github.com/rayrzy-labs/android_device_xiaomi_vince) | Görüşmede ahize ve mikrofon seviyesi 92-96; bizde 84 | **Aday.** Yankı ve cızırtı yapabilir, SIM'le denenecek |
| [Nightcord kamera](https://github.com/Project-Nightcord/android_device_xiaomi_vince_camera) | Açık kaynak kamera sürücüsü: odak durumu ve çekim düzeltmeleri | **Aday, büyük iş.** Sürücünün derlenmesi gerekir; mevcut kamera çalışıyor |
| [Evolution X](https://github.com/Evolution-X-Devices/device_xiaomi_vince) | Hızlı animasyonlar, şarj denetimi, FM radyo | Bizde var |
| Evolution X | Hotspot'ta WPA3, Dolby | Alınmadı: WPA3 denenmedi, Dolby kapalı kaynak |
| Evolution X | `spoof encryption` | Alınmaz: şifreliymiş gibi gösterir. Bizde gerçekten şifreli |
| Eternyxprjkt, neophyteprjkt | Qualcomm ısı servislerini kaldırma | Alınmaz: ısınma korumasını azaltır |
