# What was broken

Found in the `lineage-23.2-20260819-UNOFFICIAL-vince` build on one phone in December 2026. `rom/build.sh` applies the fixes marked with *.

## /data was not encrypted *

The encrypted `/data` lines in `vendor/etc/fstab.qcom` were commented out, so anyone who booted into recovery could read the files without the screen lock. The build now uses:

```
fileencryption=aes-256-xts:aes-256-cts:v2
```

`ro.crypto.state` alone is not proof: a module on an earlier ROM faked it. Check the mount options too:

```
adb shell "mount | grep ' /data '"
```

Encryption starts to protect you when you set a PIN or password.

## Hardware keystore was missing *

Garanti BBVA said "your device is no longer supported". The error behind it was `Device has no support for hardware backed keystore`.

The device tree moved the manifest from Keymaster 3.0 to 4.0, but the ROM only has the 3.0 library that talks to the hardware. The 3.0 service was refused and restarted every 5 seconds, the 4.0 service only gave software keys. The manifest now lists 3.0 and the 4.0 service is off. Android 16 still accepts 3.0.

Keys that protect `/data` come from this service, so this change also needs a data wipe if the phone was already set up.

## Wi-Fi settings did not load *

`WifiOverlay.apk` and `WifiOverlay_5GHz.apk` were in the same folder. Android refused both and 13 settings were lost, 5 GHz and hotspot among them. They are now in separate folders.

MAC randomization is left off. With it on, Wi-Fi did not connect in 4 tries; without it, it connected in 6 seconds.

## Memory and writeback limits

The ROM lets 99 % of memory fill with unwritten data and keeps it for up to 10 minutes. The [kernel](../kernel) refuses these values.

## The deepest sleep level was refused

The kernel's device tree had no interrupt for the power controller (RPM). The driver returned an error each time the phone tried to enter its deepest sleep level. Fixed in the [kernel](../kernel), patch 0027. The new kernel boots and runs, the effect on standby battery life has not been measured yet.

## Headset microphone in internet calls *

The audio policy listed only the built-in microphones for calls made by apps such as WhatsApp. The wired headset microphone is now listed too. Not tested with a headset yet.

## fs-verity was off on /data

Android could not protect its permission files and logged an error on every write. Turned on once from recovery, without a wipe:

```
adb shell "umount /sdcard; umount /data; e2fsck -fp /dev/block/by-name/userdata; tune2fs -O verity /dev/block/by-name/userdata"
```

## Most of the ROM's own apps ran uncompiled *

Android compiles an app only after it has a usage profile, and 28 apps the user meets never got one: gallery, calendar, calculator, app installer, share sheet, phone services. `system/compile.sh` compiles them once, five minutes after a start on the charger. It takes about a minute and 140 MB.

Median cold start of 12 runs each: calculator 761 to 602 ms, gallery 596 to 550 ms. Calendar and Vince did not change.

## Still open

- Three pages crash when opened directly: assisted dialing in the phone app, notification redaction in Settings, and the Google Lens link of the camera. No menu or button on this phone leads to them.

- **The ROM is signed with keys that anyone can download.** The certificate of its system apps is the same as `platform.x509.pem` in the builder's public [vendor_extra](https://github.com/Project-Nightcord/vendor_extra) repository, where the private key sits next to it. An app signed with that key can get system privileges on this ROM. Install apps only from sources you trust. The real fix is a build with our own keys.
- Security patch level is August 2026. A newer one needs a newer ROM build.
- Play Integrity does not pass, see [banking](BANKING.md).
- `Failed to perform launch boost` in the log: the performance service wants two libraries that the ROM does not have.
- SELinux blocks the camera service from reading its own settings. The camera works.
- The builder reports that Goodix fingerprint readers do not work. The test phone has an FPC reader.
