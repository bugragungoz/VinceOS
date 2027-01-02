# Install

**This wipes the phone.** It needs an unlocked bootloader and [OrangeFox](https://orangefox.download) as recovery.

VinceOS is in the test phase and there is no zip to download. These steps are for a zip you make yourself. Such a zip has not been flashed yet: the test phone got the same files one by one, so keep a way back ready.

## Back up first

- Your files, to a computer.
- `persist`, `modemst1`, `modemst2`, `fsg` and `boot`, from recovery. The first four belong to this phone only and carry its IMEI, so never share them or write them to another phone. Use `cmd` or a Linux or macOS terminal; older versions of PowerShell damage the files.

```
adb exec-out "cat /dev/block/by-name/persist" > persist.img
adb exec-out "cat /dev/block/by-name/modemst1" > modemst1.img
adb exec-out "cat /dev/block/by-name/modemst2" > modemst2.img
adb exec-out "cat /dev/block/by-name/fsg" > fsg.img
adb exec-out "cat /dev/block/by-name/boot" > boot.img
```

  No file may be empty.

- The MIUI fastboot package for your region, in case nothing else boots.

## Flash

1. Build the zip with [rom/build.sh](../rom) and copy it to the phone.
2. In OrangeFox, flash the zip. If you want [Google apps](#google-apps), flash them now, **before the first start**.
3. Use Format Data. Then, still in recovery:

   ```
   adb shell "umount /sdcard; umount /data; tune2fs -O encrypt,verity /dev/block/by-name/userdata; e2fsck -fy /dev/block/by-name/userdata"
   ```

   Data must be `ext4`. If `tune2fs` says "Bad magic number", it is `f2fs`: change the file system of Data to `ext4` in OrangeFox, then repeat this step.

4. If another ROM has started on this phone before, clear its leftovers in `/metadata` too: unfinished updates there can stop the first start. Use Wipe, Metadata in OrangeFox if the list has it. Otherwise, on vince it is the `oem` partition:

   ```
   adb shell "mke2fs -t ext4 -b 4096 -O metadata_csum,64bit -F /dev/block/by-name/oem"
   ```

5. Reboot. In our test the first boot took about 85 seconds.

## Google apps

The ROM has none and works without them. If you want the Play Store, decide before the first start:

1. Download **NikGapps Core** for **Android 16, arm64** from [nikgapps.com](https://nikgapps.com).
2. Flash it in OrangeFox right after the ROM, without a restart in between.
3. Go on with step 3 of [Flash](#flash).

**They cannot be added later.** At the first start Android sets up its apps and permissions. Google services that come afterwards do not get what they need, and crash or cannot sign in. If you forgot them, flash the ROM and NikGapps again and use Format Data, which wipes the phone once more.

- Take Core, not a larger package: it has the Play Store, Play services and the sync of contacts and calendar, about 280 MB. The ROM already has the other apps.
- After an [update](#update) of the ROM they have to be there again before the restart.
- Apps that insist on Play Integrity do not work, see [security](SECURITY.md#apps-that-check-the-device).

## Check

```
adb shell getenforce                              # Enforcing
adb shell getprop ro.crypto.type                  # file
adb shell pidof shizuku_server                    # a number, if Shizuqu is installed
```

Set a screen lock. Without one, encryption does not stop anybody who holds the phone.

If the zip was built without them, install [Vince](../app) and [Shizuqu](https://github.com/bugragungoz/shizuqu). Then turn off USB debugging when you are done.

## Update

Not tested yet, so back up your files first.

1. In OrangeFox, flash the new zip. It must come from `build.sh`, signed with the same keys as the last one. The original ROM's own updates undo every change here, and encrypted data will not open.
2. If you have Google apps, flash the same NikGapps package again, **before the restart**. Without them the phone starts, but Google's services are gone.
3. Do not format Data. Reboot.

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
