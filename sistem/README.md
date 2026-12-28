# /product değişiklikleri

OrangeFox'ta yapılır, veri silmez. Shizuku uygulaması önceden kurulu olmalıdır; sonradan kurulursa servis onu bir dakika içinde başlatır. Yeni ROM zip'i hepsini geri alır.

| Dosya | Yeri | İşi |
|---|---|---|
| `init.vince.rc` | `/product/etc/init/` | Açılış servisleri |
| `shizuku.sh` | `/product/etc/vince/` | Shizuku'yu root'suz, `shell` yetkisiyle başlatır |
| `alici-kapat.sh` | `/product/etc/vince/` | Shizuku'nun kendi açılış alıcısını kapatır |
| `Dialer-vince.apk` | `/product/priv-app/Dialer/Dialer.apk` | [Otomatik görüşme kaydı](../telefon/README.md) |

Shizuku'nun kendi alıcısı her açılışta USB ve kablosuz hata ayıklamayı açıp onay penceresi çıkarıyordu. Bizim servis ikisine de gerek duymaz.

## Kurulum

```
adb push sistem/init.vince.rc sistem/shizuku.sh sistem/alici-kapat.sh Dialer-vince.apk /tmp/
```

`adb shell` içinde:

```
umount /product
mkdir -p /tmp/p && mount -t ext4 -o rw /dev/block/mapper/product /tmp/p
cp /tmp/p/priv-app/Dialer/Dialer.apk /tmp/Dialer-asil.apk
cat /tmp/Dialer-vince.apk > /tmp/p/priv-app/Dialer/Dialer.apk
rm -r /tmp/p/priv-app/Dialer/oat
mkdir -p /tmp/p/etc/vince
cp /tmp/shizuku.sh /tmp/alici-kapat.sh /tmp/p/etc/vince/
cp /tmp/init.vince.rc /tmp/p/etc/init/
chmod 755 /tmp/p/etc/vince
chmod 644 /tmp/p/etc/vince/* /tmp/p/etc/init/init.vince.rc
chcon -R u:object_r:system_file:s0 /tmp/p/etc/vince /tmp/p/etc/init/init.vince.rc
sync; sha256sum /tmp/Dialer-vince.apk /tmp/p/priv-app/Dialer/Dialer.apk; umount /tmp/p
```

İki özet aynı olmalı. Özgün uygulamayı bilgisayara al: `adb pull /tmp/Dialer-asil.apk`

Servis, Shizuku durursa onu yeniden başlatır. Kalıcı olarak durdurmak için Shizuku uygulamasını devre dışı bırak.

Yeniden başlatmadan önce `misc` boş olmalı: [kernel](../kernel/README.md#deneme).

Denetim: `adb shell getprop init.svc.vince_shizuku` çıktısı `running` olmalı. Sorun varsa `/data/local/tmp/vince-shizuku.log` dosyasına bak.
