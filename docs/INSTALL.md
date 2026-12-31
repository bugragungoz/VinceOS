# Install

**This wipes the phone.** It needs an unlocked bootloader and [OrangeFox](https://orangefox.download) as recovery.

VinceOS is in the test phase and there is no zip to download. These steps are for a zip you make yourself. Such a zip has not been flashed yet: the test phone got the same files one by one, so keep a way back ready.

## Back up first

- Your files, to a computer.
- `persist`, `modemst1`, `modemst2`, `fsg` and `boot`, from recovery. They belong to this phone only and carry its IMEI, so never share them or write them to another phone.

```
adb exec-out "cat /dev/block/by-name/persist" > persist.img
```

- The MIUI fastboot package for your region, in case nothing else boots.

## Flash

1. Build the zip with [rom/build.sh](../rom) and copy it to the phone.
2. In OrangeFox, flash the zip. If you want Google apps, flash NikGapps Core (Android 16, arm64) right after it. They cannot be added after the first boot.
3. Use Format Data. Then, still in recovery:

   ```
   adb shell "umount /sdcard; umount /data; tune2fs -O encrypt,verity /dev/block/by-name/userdata; e2fsck -fy /dev/block/by-name/userdata"
   ```

4. If the unpatched ROM has booted on this phone before, old key records must go too. On vince, `/metadata` is the `oem` partition:

   ```
   adb shell "mke2fs -t ext4 -b 4096 -O metadata_csum,64bit -F /dev/block/by-name/oem"
   ```

5. Reboot. In our test the first boot took about 85 seconds.

## Check

```
adb shell getenforce                              # Enforcing
adb shell "mount | grep ' /data '"                # has fileencryption=
adb shell pidof shizuku_server                    # a number, if Shizuqu is installed
```

Set a screen lock. Without one, encryption does not stop anybody who holds the phone.

If the zip was built without them, install [Vince](../app) and [Shizuqu](https://github.com/bugragungoz/shizuqu). Then turn off USB debugging when you are done.

## Update

A new ROM zip undoes every change here, and encrypted data will not open without them. Flash only a zip patched by `build.sh`, and do not format. This path has not been tested yet, so back up your files first.

## Go back

| Problem | Do this |
|---|---|
| Only the kernel is bad | Flash the ROM's own `boot.img` from recovery, see [kernel](../kernel#flash) |
| Phone does not boot, recovery does | Format Data and flash again, or flash your previous ROM |
| Recovery does not start either | Flash recovery from fastboot, or the MIUI package |
| No signal or IMEI | Restore this phone's own `modemst1`, `modemst2` and `fsg` |
| Back to MIUI | `flash_all.bat` from the fastboot package |

> [!WARNING]
> Never run `flash_all_lock.bat` with a custom ROM installed. It locks the bootloader and can leave the phone unable to boot.
