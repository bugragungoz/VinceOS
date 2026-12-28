# Donanım anahtar deposu

LineageOS 23.2'nin 19 Ağustos 2026 yapısında uygulamalar anahtarlarını telefonun güvenli donanımında (TEE) saklayamıyor. Garanti BBVA bu yüzden "Cihazınız artık desteklenmiyor" diyordu. Uygulamanın içindeki asıl hata: `Device has no support for hardware backed keystore`.

**Durum:** 28 Aralık 2026'da test telefonunda düzeltildi. Garanti giriş formu açılıyor.

## Neden

ROM'un ortak cihaz ağacında 12 Nisan 2026'da Keymaster 3.0'dan 4.0'a geçildi (`e64ed7715`). Gerekçesi StrongBox desteği ve yeni anahtar biçimi. Ama ROM'da donanıma bağlanan parçanın yalnız 3.0 sürümü var:

- 3.0 servisi donanımı başlatıyor, sistem tablosunda adı olmadığı için reddediliyor ve 5 saniyede bir yeniden başlıyordu.
- 4.0 servisi yalnız yazılım anahtarı veriyordu.

Android 16'nın uyumluluk tablosu 3.0'ı hâlâ kabul ediyor.

## Ne değişiyor

`vendor` bölümünde iki dosya, iki 4096 baytlık blok. Dosya boyutları değişmez.

| Dosya | Değişiklik |
|---|---|
| `etc/vintf/manifest.xml` | `@4.0::IKeymasterDevice/default` yerine `@3.0::IKeymasterDevice/default` |
| `etc/init/android.hardware.keymaster@4.0-service.rc` | `class early_hal` yerine `disabled` |

## Uygulama

**Veriyi siler.** `/data` şifresinin anahtarı eski servisle üretilmişse yeni servisle açılamaz. En doğrusu [şifreleme](sifreleme.md) bloğuyla aynı anda, ilk açılıştan önce yazmaktır; o zaman tek biçimlendirme yeter.

1. `python tools/anahtar_blogu.py vendor.img blok` çalıştır (`vendor.img` nasıl alınır: [şifreleme](sifreleme.md#uygulama)). Araç blok numaralarını ve özetleri yazar. 19 Ağustos yapısında bloklar 6303 ve 15303'tür.
2. Her blok için önce telefondaki özeti `km-…-asil.bin` ile karşılaştır, aynıysa `km-…-yeni.bin` dosyasını yaz, sonra yeniden oku. `AD` ve `BLOK_NO` yerine aracın yazdıklarını koy; ilk özet tutmuyorsa **dur**:

   ```
   adb push blok/AD-yeni.bin /tmp/
   adb shell "dd if=/dev/block/mapper/vendor bs=4096 skip=BLOK_NO count=1 | sha256sum"
   adb shell "dd if=/tmp/AD-yeni.bin of=/dev/block/mapper/vendor bs=4096 seek=BLOK_NO count=1 conv=notrunc; sync"
   adb shell "dd if=/dev/block/mapper/vendor bs=4096 skip=BLOK_NO count=1 | sha256sum"
   ```
3. Veriyi [şifreleme](sifreleme.md#uygulama) 3. adımdaki gibi biçimlendir.
4. Bu değişiklikten önce açılmış bir sistem varsa eski anahtar kayıtlarını da temizle. `/metadata`, vince'te `oem` bölümüdür (mmcblk0p30); önce yedeğini al:

   ```
   adb exec-out "cat /dev/block/by-name/oem" > oem-metadata.img
   adb shell "readlink -f /dev/block/by-name/oem"
   adb shell "mke2fs -t ext4 -b 4096 -O metadata_csum,64bit -F /dev/block/by-name/oem"
   ```

Biçimlendirmeden sonraki ilk açılışta adb dakikalarca `error: closed` verebilir. Telefon o sırada kurulum ekranındaydı; kurulum bitince düzeldi.

Geri dönmek için iki `asil` blok yazılır ve veri yeniden biçimlendirilir.

## ROM güncellemesi

Yeni ROM zip'i bu iki bloğu da eski hâline döndürür. Yeniden başlatmadan önce tekrar yazılmazlarsa şifreli veri açılmaz. Geliştirici hatayı düzelttiyse araç "tam bir kez geçmiyor" diyerek durur.

## Kontrol

`python tools/vince.py kontrol` "donanım anahtarı" satırında 3.0 kaydını arar.
