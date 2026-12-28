# Hız

Kazancın çoğu temiz kurulumdan ve az arka plan uygulamasından gelir. ROM zaten zram, governor ve I/O ayarlarını yapıyor; root'suz bunların üstüne yazılamaz, gerekli tek fark kernele konur.

## Uygulanacaklar

1. Ölç: `python tools/vince.py olc --uygulama com.android.settings`
2. `python tools/vince.py debloat --uygula`, gerekiyorsa `--istege-bagli`
3. `python tools/vince.py ayar --uygula`: animasyon 0,5, bulanıklık kapalı, uygulamalar kullanım profiline göre derlenir
4. Yeniden ölç. `Janky frames` ve `90th percentile` düşmeli.
5. Profiller kullanımla oluşur, bu yüzden 3. adımı üç gün sonra bir kez daha çalıştır.

Bankaları denemeden önce USB hata ayıklamayı yeniden kapat.

## Güç modları

`python tools/vince.py guc tasarruf` işlemci sınırını değiştirir. Telefon yeniden başlayınca `dengeli` geçerlidir. Bir kez [vendor/](../vendor/README.md) dosyasının kurulması gerekir.

| Mod | En düşük | En yüksek |
|---|---|---|
| `tasarruf` | 652 MHz | 1401 MHz |
| `dengeli` | 652 MHz | 2016 MHz |
| `performans` | 1401 MHz | 2016 MHz |

Sınırların değiştiği telefonda okundu; pil ve hız etkisi ölçülmedi. `performans` pili daha hızlı bitirir ve telefonu ısıtır. Android'in kendi Pil Tasarrufu bu sınırları değiştirmez, ikisi birlikte kullanılabilir.

## Ölçüm, 28 Aralık 2026

Güvenli liste ve `ayar` uygulandı. Soğuk açılış, üç denemenin ortancası; telefon sakinken:

| | Önce | Sonra |
|---|---|---|
| Ayarlar | 792 ms | 621 ms |
| Kamera | 681 ms | 633 ms |
| Play Store | 834 ms | 654 ms |
| Ayarlar'da kaydırma, `Janky frames` | %2,28 | %1,98 |

Kaydırma farkı ölçüm oynaması kadar küçük. Yeniden başlatmadan bir dakika sonra ölçülen değerler daha yavaştı (Ayarlar 994 ms); karşılaştırma için birkaç dakika bekle.

## ROM'un kaynağındaki ayarlar

Kaynaklar: `mithorium-common` `lineage-23.2` (`5ae527184`) ve kernel `dd9b202f7`. Telefondaki gerçek değeri `olc` gösterir; root'suz okunamayanları "okunamadı" yazar.

| Ayar | Kaynakta | Karar |
|---|---|---|
| zram | RAM'in %100'ü, lz4 | Kalsın |
| swappiness | 100 | Kalsın |
| CPU governor | schedutil, dokunuşta 40 ms 1,4 GHz | Kalsın |
| I/O zamanlayıcı | blk-mq'da kernel bfq'yu kendisi seçiyor | Kalsın |
| read-ahead | 3 GB'ta 128 KB, 4 GB'ta 512 KB | Kalsın |
| page-cluster | 3. ROM bunu yalnız başka çiplerde 0 yapıyor | [Kernelde 0](../kernel/README.md) |
| Zamanlayıcı frekansı | 100 Hz | 250 Hz'i ayrı kernelle dene |
| Hız aşırtma | Yok | Eklenmeyecek |

## Kernelde düzeltilen iki ayar

İkisini de ROM açılışta yazıyor. Kendi kernelimiz bu aşırı değerleri reddeder ([yama 0002](../kernel/README.md)), ROM'a dokunmak ya da root gerekmez.

| Ayar | ROM | Kendi kernelimiz | Neden |
|---|---|---|---|
| `watermark_scale_factor` | 1 | 20 (kernelin varsayılanı) | 1 iken boş bellek en son anda toplanır, uygulama açarken takılabilir |
| `dirty_ratio` / `dirty_background_ratio` | 99 / 50 | 20 / en çok 20 | RAM'in çoğu diske yazılmamış veriyle dolabilir, sonra toplu yazma takılma yapar |
| Diske yazma gecikmesi | 10 dakika | en çok 30 saniye | Pil aniden biterse kaybolacak veri azalır |

`olc` ile iki kernelde de karşılaştır; root'suz okunamayan değer varsa ölçüt `Janky frames` olur.
