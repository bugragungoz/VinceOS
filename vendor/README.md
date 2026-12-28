# Güç modu dosyası

`init.vince.guc.rc`, telefonda `/vendor/etc/init/` altına konur. `python tools/vince.py guc` komutunun seçtiği modu uygular. Veri silmez.

OrangeFox'tayken:

```
adb push vendor/init.vince.guc.rc /tmp/
adb shell
umount /vendor
mkdir -p /tmp/v && mount -t ext4 -o rw /dev/block/mapper/vendor /tmp/v
echo 0 > /sys/fs/ext4/$(basename $(readlink -f /dev/block/mapper/vendor))/reserved_clusters
cat /tmp/init.vince.guc.rc > /tmp/v/etc/init/init.vince.guc.rc
chmod 644 /tmp/v/etc/init/init.vince.guc.rc
chcon u:object_r:vendor_configs_file:s0 /tmp/v/etc/init/init.vince.guc.rc
sync; ls -lZ /tmp/v/etc/init/init.vince.guc.rc; umount /tmp/v
```

Dosya 685 bayt görünmeli. `reserved_clusters` satırı atlanırsa `No space left on device` hatası çıkar ve dosya boş kalır.
