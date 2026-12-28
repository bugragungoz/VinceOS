# vince-lineage

Redmi 5 Plus (vince) için root'suz, sade ve akıcı bir kurulum: hazır LineageOS 23.2 yapısı, kapatılacak uygulama listesi, ölçülebilir hız ayarları ve isteğe bağlı kernel.

**Durum:** Hiçbir şey telefonda denenmedi, kernel henüz derlenmedi. İlk deneme boştaki vince'te yapılacak.

**Şu hâliyle babanın telefonuna kurulmamalı:** ROM'un kaynağında telefon verisinin şifrelemesi kapalı ve Yapı Kredi'nin kilidi açık telefonda girişi engellediğine dair bildirim var.

## Temel

| Parça | Seçim |
|---|---|
| ROM | LineageOS 23.2, Android 16, 18 Ağustos 2026 yapısı (RenzAlt, topluluk sürümü) |
| Google paketi | NikGapps Core, Android 16, arm64 |
| Kernel | ROM'un kendi kerneli; istenirse `imren0x/msm-4.19` `dd9b202f7` üstüne [kernel/](kernel/README.md) |
| Root | Yok. Root ya da Play Integrity atlatma aracı bu repoya girmez. |

Seçimin gerekçesi, ROM karşılaştırması ve banka kanıtları [araştırma belgesinde](https://claude.ai/artifact/PNZwmBGD53Gim2QgCBd3Kc).

## Sıra

1. [Kurulum](docs/kurulum.md): yedek, kurulum, ilk açılış
2. `python tools/vince.py kontrol`: SELinux, şifreleme, root izi, yama tarihi
3. [Bankalar](docs/bankalar.md): hangi banka ne istiyor, nasıl denenecek
4. [Hız](docs/hiz.md): önce ölç, sonra uygulamaları kapat ve ayarla
5. Sorun çıkarsa [geri dönüş](docs/geri-donus.md)

## Araç

`tools/vince.py` bilgisayarda Python 3.7+ ve adb ile çalışır. Root istemez, bölüm yazmaz, vince dışındaki telefonu reddeder.

```
python tools/vince.py kontrol
python tools/vince.py olc
python tools/vince.py debloat                  # yalnız listeler
python tools/vince.py debloat --uygula         # kapatır
python tools/vince.py debloat --uygula --geri-al
python tools/vince.py ayar --uygula
```

Uygulamalar silinmez, kapatılır. Listeler [lists/](lists) altında; `korunan.txt` içindeki paketler yanlışlıkla eklenirse araç durur.

Testler: `python -m unittest discover -s tests`

## Babanın telefonuna geçme koşulları

Beşi de boştaki vince'te sağlanmalı:

- [ ] Kullandığı her banka açılıyor, giriş ve küçük bir işlem yapılabiliyor.
- [ ] `ro.crypto.state` değeri `encrypted`. Bugünkü ROM'da sağlanmıyor, bkz. [şifreleme](docs/sifreleme.md).
- [ ] SELinux enforcing, root yok.
- [ ] Arama, SMS, mobil veri, parmak izi, kamera ve şarj iki hafta sorunsuz.
- [ ] MIUI'den belirgin biçimde akıcı.
