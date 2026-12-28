# Veri şifreleme

LineageOS 23.2'nin 19 Ağustos 2026 yapısı `/data` bölümünü şifrelemeden bağlıyor. Şifreli satırlar yazılmış ama `# FBE` ile kapatılmış. Şifresiz telefonda, recovery'ye giren biri ekran kilidini bilmeden dosyalara ulaşır.

Geliştirici, vince'in şifrelemeyi desteklediğini ve bunu kullanıcı şikâyetleri yüzünden kapattığını söylüyor.

**Durum:** 28 Aralık 2026'da test telefonunda açıldı. İlk açılış ve bir yeniden başlatma sorunsuz geçti. Ekran kilidiyle yeniden başlatma henüz denenmedi.

## Ne değişiyor

`vendor` bölümündeki `etc/fstab.qcom` içinde iki `/data` satırı (f2fs ve ext4):

```
latemount,wait,check,quota,formattable
latemount,wait,check,fileencryption=aes-256-xts:aes-256-cts:v2,quota,formattable
```

Dosyanın boyutu değişmez, tek bir 4096 baytlık blok yazılır. 19 Ağustos yapısında bu blok 6281'dir; başka yapıda farklı olabilir.

## Uygulama

Bu işlem telefondaki her şeyi siler. ROM ve NikGapps kurulduktan sonra, telefon hâlâ recovery'deyken ve ilk açılıştan önce yapılır.

1. `vendor` bölümünü bilgisayara al ve bloğu üret:

   ```
   adb shell umount /vendor
   adb pull /dev/block/mapper/vendor vendor.img
   python tools/sifre_blogu.py vendor.img blok
   ```

   Araç beklemediği bir tablo görürse durur. O durumda devam etme.

2. Bloğu gönder. `BLOK_NO` yerine her satırda aracın yazdığı numarayı koy. İlk özet `blok-asil.bin` ile aynı değilse **dur**; yanlış numaraya yazmak `vendor` bölümünü bozar:

   ```
   adb push blok/blok-fbe.bin /tmp/
   adb shell "dd if=/dev/block/mapper/vendor bs=4096 skip=BLOK_NO count=1 | sha256sum"
   adb shell "dd if=/tmp/blok-fbe.bin of=/dev/block/mapper/vendor bs=4096 seek=BLOK_NO count=1 conv=notrunc; sync"
   adb shell "dd if=/dev/block/mapper/vendor bs=4096 skip=BLOK_NO count=1 | sha256sum"
   ```

   Son özet `blok-fbe.bin` özetiyle aynı olmalı.

3. [Anahtar deposu](anahtar-deposu.md#uygulama) blokları da yazılacaksa önce onları yaz. Sonra veriyi biçimlendir. OrangeFox `encrypt` özelliği olmadan biçimlendirdiği için özellik ayrıca eklenir:

   ```
   adb shell twrp format data
   adb shell "umount /sdcard; umount /data; tune2fs -O encrypt /dev/block/by-name/userdata; e2fsck -fy /dev/block/by-name/userdata"
   adb shell "tune2fs -l /dev/block/by-name/userdata | grep features"
   ```

   Çıktıda `encrypt` görünmeli.

4. Yeniden başlat ve `python tools/vince.py kontrol` çalıştır.

Telefon açılmazsa `blok-asil.bin` aynı blok numarasına yazılır ve veri yeniden biçimlendirilir.

## ROM güncellemesi

[Anahtar deposu](anahtar-deposu.md#rom-güncellemesi) blokları için de aynısı geçerlidir; ikisi birlikte yazılır.

Yeni ROM zip'i `vendor` bölümünü değiştirir ve şifreleme satırları kapalı hâle döner. Şifreli veri o tabloyla açılmayabilir. Zip kurulduktan sonra, **yeniden başlatmadan önce** 1. ve 2. adım tekrarlanır; 3. adım veriyi sildiği için atlanır. Bu yol henüz denenmedi, güncellemeden önce dosyaların yedeği alınmalı.

## Kontrol

`ro.crypto.state` tek başına kanıt değildir: test telefonunun önceki ROM'unda bir modül bu değeri `encrypted` gösteriyordu, veri ise şifresizdi. `vince.py kontrol` bu yüzden bağlama tablosuna da bakar.

Şifrelemenin koruması ekran kilidiyle başlar. PIN ya da parola yoksa telefonu eline alan herkes açar.
