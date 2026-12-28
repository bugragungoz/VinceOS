# vendor değişiklikleri

OrangeFox'ta yapılır, veri silmez. Yeni ROM zip'i hepsini geri alır. Şifreleme ve anahtar deposu blokları ayrı belgelerde: [şifreleme](../docs/sifreleme.md), [anahtar deposu](../docs/anahtar-deposu.md).

Bağlama, `adb shell` içinde:

```
umount /vendor
mkdir -p /tmp/v && mount -t ext4 -o rw /dev/block/mapper/vendor /tmp/v
echo 0 > /sys/fs/ext4/$(basename $(readlink -f /dev/block/mapper/vendor))/reserved_clusters
```

Son satır atlanırsa yeni dosya `No space left on device` hatasıyla boş kalır.

## Güç modu dosyası

`adb push vendor/init.vince.guc.rc /tmp/` yaptıktan sonra:

```
cat /tmp/init.vince.guc.rc > /tmp/v/etc/init/init.vince.guc.rc
chmod 644 /tmp/v/etc/init/init.vince.guc.rc
chcon u:object_r:vendor_configs_file:s0 /tmp/v/etc/init/init.vince.guc.rc
```

Dosya 685 bayt görünmeli.

## Yüklenmeyen Wi-Fi ayarları

ROM, `WifiOverlay.apk` ile `WifiOverlay_5GHz.apk` dosyalarını aynı klasöre koymuş. Android ikisini de reddediyor (`Inconsistent package ... wifi_5ghz`) ve telefona özel 13 Wi-Fi ayarı yüklenmiyor. Paketleri ayırmak yetiyor:

```
mv /tmp/v/overlay/WifiOverlay/WifiOverlay_5GHz.apk /tmp/v/overlay/WifiOverlay_5GHz.apk
```

`adb shell cmd overlay list com.android.wifi.resources` açılıştan sonra iki paketi de `[x]` ile göstermeli.

**MAC gizlemeyi ekleme.** Geliştirici 20 Ağustos 2026'da bu ayarı açtı (`5ae527184`). Bu telefonda denendi: açıkken Wi-Fi 4 denemede hiç bağlanmadı, kapalıyken 6 saniyede bağlandı. Sonraki ROM yapılarında Wi-Fi bağlanmıyorsa ilk bakılacak yer burası.

## Bitirme

```
sync; umount /tmp/v
```
