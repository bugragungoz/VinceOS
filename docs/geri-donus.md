# Geri dönüş

Aşağıdakiler en hafif çözümden en ağıra doğru sıralı.

| Sorun | Yapılacak |
|---|---|
| Kapatılan bir uygulama gerekiyor | `python tools/vince.py debloat --uygula --geri-al` |
| Ayarlar sorun çıkardı | `python tools/vince.py ayar --uygula --geri-al` |
| Yalnız kendi kernelimiz sorunlu | ROM'un kendi `boot.img` dosyası, OrangeFox'tan ([kernel](../kernel/README.md#deneme)) |
| Telefon açılmıyor, recovery açılıyor | Format Data, aynı ROM. Olmazsa önceki ROM'un zip'i. |
| Recovery de açılmıyor | Fastboot'ta TWRP'yi yeniden yaz ya da MIUI paketini kur. |
| Şebeke ya da IMEI kayboldu | Aynı telefonun kendi `modemst1`, `modemst2`, `fsg` yedekleri |
| MIUI'ye tam dönüş | Fastboot paketindeki `flash_all.bat` |

`flash_all_lock.bat` kullanılmaz: sonunda bootloader'ı kilitler. Özel ROM yüklüyken ya da yanlış bölge paketiyle kilitlemek telefonu açılmaz hâle getirebilir.

## MIUI'ye dönüp bootloader'ı kilitlemek

Aynı bölgenin tam MIUI paketi kurulur, telefonun sorunsuz açıldığı görülür, bootloader ancak ondan sonra kilitlenir.
