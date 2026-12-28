# vince-lineage

**Xiaomi Redmi 5 Plus / Redmi Note 5 (`vince`) için LineageOS 23.2 (Android 16) tabanlı bir topluluk ROM'una yamalar, araçlar ve belgeler.** Hatalar düzeltilir; şifreleme, kernel ve günlük kullanım araçları eklenir. Bu repo ROM dosyası dağıtmaz. Her değişikliğin nedeni, ölçümü ve geri dönüşü yazılıdır.

*English: patches, tools and documentation for a community LineageOS 23.2 build for the Xiaomi Redmi 5 Plus / Redmi Note 5 (`vince`): real data encryption, fixed hardware keystore, 4.19 kernel patches, automatic call recording and a small companion app. Documentation is in Turkish.*

> [!WARNING]
> Kurulum telefondaki bütün veriyi siler ve açık bootloader gerektirir. Topluluk projesidir; LineageOS ya da Xiaomi ile bağı yoktur. Sorumluluk kurana aittir.

## Durum

Geliştirme aşamasında. 28 Aralık 2026'da tek bir test telefonunda (4 GB RAM) denendi.

| Çalışıyor | Denenmedi | Bilinen sınır |
|---|---|---|
| Şifreleme, donanım anahtar deposu, Wi-Fi 5 GHz, Bluetooth'un açılması, iki kamera, 4K video, algılayıcılar, [11 banka uygulamasından 8'inin giriş formu](docs/bankalar.md#banka-banka) | SIM: arama, SMS, mobil veri. Parmak izi, GPS, uzun süreli pil | Play Integrity geçmiyor, Google Cüzdan'la temassız ödeme beklenmez. Güvenlik yaması Ağustos 2026 |

## Neler farklı

| Özellik | Açıklama |
|---|---|
| [Veri şifreleme](docs/sifreleme.md) | ROM'da kapalı gelen dosya şifrelemesi açılır |
| [Donanım anahtar deposu](docs/anahtar-deposu.md) | Yanlış Keymaster kaydı düzeltilir; bazı bankalar bunsuz açılmıyor |
| [Kernel](kernel/README.md) | Bellek, ekran, USB, GPU ve kamera düzeltmeleri |
| [Vince uygulaması](uygulama/README.md) | Güç modları, pil koruması, arama süzgeci, üç parmakla ekran görüntüsü, uygulama kilidi, SMS kodu kopyalama, açık kaynak araçlar |
| [Görüşme kaydı](telefon/README.md) | Telefon uygulamasının içinde, otomatik ve kapatılabilir. SIM'le gerçek görüşmede denenmedi |
| [Wi-Fi ve açılış servisleri](sistem/README.md) | Yüklenmeyen Wi-Fi ayarları, açılışta Shizuku |

Görüşme kaydının yasal koşulları ülkeye göre değişir; kullanan sorumludur.

## Temel

| Parça | Seçim |
|---|---|
| ROM | LineageOS 23.2, topluluk yapısı, 19 Ağustos 2026 |
| Cihaz ağacı | [Project-Nightcord](https://github.com/Project-Nightcord/android_device_xiaomi_vince), [Mi-Thorium](https://github.com/Mi-Thorium) |
| Kernel | [imren0x/msm-4.19](https://github.com/imren0x/msm-4.19) `dd9b202f7` ve [yamalar](kernel/patches) |
| Google paketi | NikGapps Core, Android 16, arm64 (isteğe bağlı) |
| Root | Gerekmez. İsteğe bağlı KernelSU ileride ayrı seçenek olarak düşünülüyor |

Play Integrity'yi atlatan ya da telefonu başka model gibi tanıtan araçlar projeye alınmaz.

## Başlangıç

1. [Kurulum](docs/kurulum.md): yedek, kurulum, ilk açılış
2. `python tools/vince.py kontrol`: SELinux, şifreleme, root izi, yama tarihi
3. İsteğe bağlı parçalar: [güç modları](docs/hiz.md), [açılış servisleri ve görüşme kaydı](sistem/README.md), [Vince uygulaması](uygulama/README.md), [kernel](kernel/README.md)
4. [Bankalar](docs/bankalar.md)
5. Sorun çıkarsa [bilinen hatalar](docs/hatalar.md) ve [geri dönüş](docs/geri-donus.md)

## Bakım aracı

`tools/vince.py` bilgisayarda Python 3.7+ ve adb ile çalışır. Root istemez, bölüm yazmaz, varsayılan olarak vince dışındaki telefonu reddeder.

```
python tools/vince.py kontrol
python tools/vince.py olc
python tools/vince.py debloat                  # yalnız listeler
python tools/vince.py debloat --uygula         # kapatır
python tools/vince.py debloat --uygula --geri-al
python tools/vince.py ayar --uygula
python tools/vince.py guc tasarruf             # ya da dengeli, performans
```

Uygulamalar silinmez, kapatılır. `lists/korunan.txt` içindeki paketler listeye yanlışlıkla eklenirse araç durur.

## Klasörler

| Klasör | İçerik |
|---|---|
| `docs/` | Kurulum, hatalar, ölçümler, [öbür vince ROM'ları](docs/diger-romlar.md) |
| `kernel/` | Yamalar, ayar parçaları, derleme betiği |
| `vendor/`, `sistem/` | Bölümlere eklenen dosyalar ve kurulumları |
| `telefon/`, `uygulama/` | Görüşme kaydı yaması, Vince uygulaması |
| `tools/`, `lists/`, `tests/` | Bilgisayar araçları, uygulama listeleri, testler |

Testler: `python -m unittest discover -s tests`

ROM, kernel çıktısı, bölüm yedeği ve imza anahtarı repoya konmaz. Bölüm yedekleri IMEI taşır; hata bildirirken paylaşma.

## Kararlı sürüm ölçütleri

- [ ] İki SIM'de arama, SMS ve mobil veri
- [ ] Parmak izi, GPS ve ekran kilidiyle yeniden başlatma
- [ ] En az bir bankada hesapla giriş ve küçük bir işlem
- [ ] İki hafta günlük kullanımda kendiliğinden yeniden başlama olmaması

## Lisans

Projenin kendi kodu [Apache 2.0](LICENSE). `kernel/` altındaki yamalar ve betikler Linux kerneli gibi [GPL-2.0](kernel/COPYING). Vince uygulamasının taşıdığı uygulamalar [kendi lisanslarıyla](uygulama/README.md) dağıtılır.

LineageOS, Project-Nightcord, Mi-Thorium, imren0x ve adı belgelerde geçen bütün geliştiricilere teşekkürler.
