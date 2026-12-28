# Telefon uygulaması: otomatik görüşme kaydı

ROM'un kendi Telefon uygulamasına (Lineage Dialer) eklenir, ayrı uygulama yoktur. Görüşme bağlanınca kayıt başlar, kapanınca biter.

- Anahtar: Telefon > Ayarlar > **Görüşmeleri otomatik kaydet**. Açık gelir.
- Kayıtlar: `Recordings/Call recordings`, AAC, 16 kHz, 64 kbit/sn. Ayarlar'daki **Görüşme kayıtları** bu klasörü açar.
- Görüşmede kayıt düğmesiyle durdurulursa aynı görüşmede yeniden başlamaz. Beklemeye alınan görüşme devam edince yeni dosya açılır.
- Ülke izni ROM'un listesinden gelir. Türkiye'de çalışır; listede kapalı bir ülkenin şebekesindeyken ya da SIM yokken İngilizce (ABD) dilde kayıt başlamaz.

Ayarlar'daki **İstenmeyen aramalar** satırı [Vince](../uygulama/README.md#aramalar) arama süzgecini açar.

**Karşı taraf duymaz.** Uygulamanın kayıt kodunda ses çalan ya da mesaj gönderen bir çağrı yok; görüşme sesi yalnız okunur (`VOICE_CALL`). Kendi telefonunda yeşil mikrofon simgesi görünür. Google'ın Telefon uygulaması varsayılan yapılırsa bu özellik devre dışı kalır, o uygulama kaydı duyurur.

## Durum

28 Aralık 2026'da şebekeye çıkmayan sahte aramalarla denendi: numaralı ve gizli numaralı arama kaydedildi, anahtar kapalıyken kayıt olmadı, kapanınca dosya tamamlandı. **SIM'le gerçek görüşmede denenmedi**; iki tarafın sesinin dosyaya girdiği orada doğrulanmalı. Sahte aramada modem sesi olmadığı için dosyalar sessizdir.

## Derleme

ROM'un `/product/priv-app/Dialer/Dialer.apk` dosyası, `smali.jar` ve `baksmali.jar` ([3.0.10](https://github.com/baksmali/smali/releases/tag/3.0.10), `fat-release`), Android SDK ve JDK 17+ gerekir:

```
python telefon/yamala.py Dialer-asil.apk ARACLAR Dialer-vince.apk
```

Özgün imza bloğu korunur, böylece uygulama kimliğini, izinlerini ve verisini yitirmez. İçerik değiştiği için imza elle kurulumda geçmez; Android sistem bölümündeki uygulamalarda içeriği denetlemez. ROM güncellenince yeni `Dialer.apk` ile yeniden üret; beklenen kod yoksa araç durur.

Kurulum: [sistem](../sistem/README.md). `deneme/` sahte arama uygulamasıdır.
