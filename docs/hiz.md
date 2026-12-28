# Hız

Kazancın çoğu temiz kurulumdan ve az arka plan uygulamasından gelir. ROM zaten zram, governor ve I/O ayarlarını yapıyor; root'suz bunların üstüne yazılamaz, gerekli tek fark kernele konur.

## Uygulanacaklar

1. Ölç: `python tools/vince.py olc --uygulama com.android.settings`
2. `python tools/vince.py debloat --uygula`, gerekiyorsa `--istege-bagli`
3. `python tools/vince.py ayar --uygula`: animasyon 0,5, bulanıklık kapalı, uygulamalar kullanım profiline göre derlenir
4. Yeniden ölç. `Janky frames` ve `90th percentile` düşmeli.
5. Profiller kullanımla oluşur, bu yüzden 3. adımı üç gün sonra bir kez daha çalıştır.

Bankaları denemeden önce USB hata ayıklamayı yeniden kapat.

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

## Şüpheli iki ayar

İkisini de ROM açılışta yazıyor. Telefonda ölçülmeden dokunulmadı.

- **`watermark_scale_factor` = 1:** Kernel boş belleği en son anda toplar. 3 GB RAM'de uygulama açarken takılmaya yol açabilir; kernelin normal değeri 10.
- **Yazma önbelleği:** `dirty_ratio` 99, diske yazma gecikmesi 10 dakika, `/data` ise `fsync_mode=nobarrier` ile bağlı. Pil aniden biterse ya da telefon kilitlenirse son dakikaların verisi kaybolabilir, büyük yazmalarda takılma olabilir.

`olc` bu değerleri doğrularsa çözüm geliştiriciye bildirmek ya da kernelde sınır koymak.
