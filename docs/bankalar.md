# Bankalar ve Play Integrity

## Ne beklenmeli

Bootloader'ı açık vince, Android 13 ve üstünde Device ve Strong düzeylerini alamaz. Device, kilitli bootloader ve sertifikalı üretici yazılımının donanımla kanıtlanmasını istiyor ([Google](https://developer.android.com/google/play/integrity/verdict)). SELinux'un enforcing olması ve root bulunmaması bunu değiştirmez.

| Düzey | Bu kurulumda |
|---|---|
| Basic | Alınamadı (28 Aralık 2026) |
| Device | Alınamadı |
| Strong | Alınamadı |

Yani bir banka Device düzeyini şart koşuyorsa bu ROM'da açılmaz. Bu repo denetimi atlatmaya çalışmaz; o banka için çözüm mobil web sitesi ya da bootloader'ı hiç açılmamış, Android 11 ve üstü başka bir telefondur.

## Banka banka

Kanıtlar tek tek forum yorumları; ayrıntısı araştırma belgesinde. Son sütun 28 Aralık 2026'da boştaki vince'te, uygulamalar Play Store'dan kurularak dolduruldu. Hiçbir hesaba girilmedi; engel giriş bilgisi verildikten sonra da çıkabilir. Deneme sırasında USB hata ayıklama açıktı.

| Banka | Root'suz, kilidi açık telefonda | Uygulamanın istediği Android | Bizim sonuç |
|---|---|---|---|
| Yapı Kredi | Giriş engellendi (Aralık 2024) | 7.0 | Giriş formu geldi, uyarı yok |
| Garanti BBVA | Olumsuz işaret, root durumu bilinmiyor (Nisan 2025) | 7.0 | Giriş formu geldi; önceki engel ROM'un [anahtar deposu hatasıydı](anahtar-deposu.md) |
| Vakıfbank | Çelişkili (Aralık 2024) | 7.1 | Giriş formu geldi, uyarı yok |
| Ziraat | Çelişkili, uyarıyla açılan var (Aralık 2024) | 7.0 | Giriş formu geldi, uyarı yok |
| Enpara | Uyarıyla açıldı (Aralık 2024) | 8.0 | Giriş formu geldi, uyarı yok |
| Akbank | Yeni kanıt yok | 7.0 | Karşılama ekranı açıldı; giriş formu denenmedi |
| İşCep | Yeni kanıt yok | 9.0 | Karşılama ekranı açıldı; giriş formu denenmedi |
| QNB | Yeni kanıt yok | 11 (tek kaynak) | Girişte Wi-Fi yerine mobil veri istedi; SIM ile denenecek |
| Papara | Yeni kanıt yok | 8.1 | Giriş formu geldi, uyarı yok |
| DenizBank | Kanıt yok | 7.0 | Giriş formu geldi, uyarı yok |
| Halkbank | Kanıt yok | doğrulanamadı | Giriş formu geldi, uyarı yok |

11 uygulamanın hepsi açıldı, çökme görülmedi. Garanti ilk denemede "Cihazınız artık desteklenmiyor" dedi; [anahtar deposu](anahtar-deposu.md) düzeltilince form açıldı. Öbür bankalar düzeltmeden önce denendi.

WhatsApp, Telegram ve Firefox da resmi sitelerinden kurulup açıldı; hesapla kullanım ve bildirim denenmedi.

MIUI 11, vince'te Android 8.1 üzerinde çalışır. İşCep ve QNB'nin güncel sürümleri ona kurulamaz.

## Deneme sırası

1. Geliştirici seçeneklerini ve USB hata ayıklamayı kapat.
2. Play Store'daki bir denetleyici uygulamayla Integrity sonucunu not et.
3. Uygulamayı Play Store'dan kur. Uyarı verdi mi, giriş ekranı geldi mi, yaz.
4. Önce kendi hesabınla gir. Bazı bankalar yeni telefonu etkinleştirince eskisini kapatır; babanın hesabı en sona kalır.
5. Baban Yapı Kredi kullanmıyor, atla. Garanti kullanıyorsa ilk onu dene.

Mobil imza kullanılıyorsa SIM menüsü (`com.android.stk`) gerekir. Bu yüzden korunan listede.

## ROM'un kendi parmak izi

ROM'un incelenen iki kaynak dalında da (`a16/master`, Ocak 2026 ve `lineage-22.2`, Ekim 2026) yapı parmak izi Google Pixel 2 olarak yazılmış (`google/walleye/walleye:8.1.0/...`). Ağustos yapısında da büyük olasılıkla böyle; `vince.py kontrol` gösterir.

- Bunu bu repo eklemiyor, geliştiricinin tercihi.
- Android 13 ve üstünde Device düzeyi donanımdan doğrulandığı için bu düzeyi kazandırması beklenmez.
- Kendini başka model gibi tanıtan telefonu bir banka şüpheli sayabilir. Etkisi bilinmiyor.
- Olduğu gibi bırakıldı; ROM seçimini etkilemiyor.
