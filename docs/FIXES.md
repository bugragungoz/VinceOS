# What was broken

Found in the `lineage-23.2-20260819-UNOFFICIAL-vince` build on one phone in December 2026. `rom/build.sh` applies the fixes marked with *; those in the kernel need the patched `boot.img`.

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

A banking app said "your device is no longer supported". The error behind it was `Device has no support for hardware backed keystore`.

The device tree moved the manifest from Keymaster 3.0 to 4.0, but the ROM only has the 3.0 library that talks to the hardware. The 3.0 service was refused and restarted every 5 seconds, the 4.0 service only gave software keys. The manifest now lists 3.0 and the 4.0 service is off. Android 16 still accepts 3.0.

Keys that protect `/data` come from this service, so this change also needs a data wipe if the phone was already set up.

## Wi-Fi settings did not load *

`WifiOverlay.apk` and `WifiOverlay_5GHz.apk` were in the same folder. Android refused both and 13 settings were lost, 5 GHz and hotspot among them. They are now in separate folders.

Wi-Fi did not connect with a random MAC address, so the ROM had it turned off. The driver told Android the new address but the Wi-Fi chip kept the old one. Fixed in the [kernel](../kernel), patch 0108 (`vince14`); an [overlay](../vendor/wifi-overlay) turns the feature on. See [the note](../notes/mac-randomization.md).

## Wi-Fi did not reconnect while the screen was off

With the screen off, the Wi-Fi chip searches for known networks by itself. The driver expects a frequency field in its answer that this chip's firmware does not send, so it read the answer 4 bytes too late. The network appeared with a wrong address and no name, and Android ignored it until the screen came on.

Fixed in the [kernel](../kernel), patch 0041 (`vince9`). Before, the phone stayed offline for the 75 seconds of the test. Now it is back in 6 to 9 seconds, in three tries.

In 1 of 5 tries it still took 31 seconds: the first scan missed the network, and the next one came 20 seconds later. Patch 0112 (`vince16`) repeats the scan after 5 seconds. In 14 tries the phone was back in 5 to 8 seconds 8 times, in 14 to 16 seconds 5 times, and once, right after a restart, in 37. With the screen on it takes 3 to 5 seconds.

## Memory and writeback limits

The ROM lets 99 % of memory fill with unwritten data and keeps it for up to 10 minutes. The [kernel](../kernel) refuses these values.

## The deepest sleep level was refused

The kernel's device tree had no interrupt for the power controller (RPM). The driver returned an error each time the phone tried to enter its deepest sleep level. Fixed in the [kernel](../kernel), patch 0027. The new kernel boots and runs, the effect on standby battery life has not been measured yet.

## Headset microphone in internet calls *

The audio policy listed only the built-in microphones for calls made over the internet by messaging apps. The wired headset microphone is now listed too. Not tested with a headset yet.

## fs-verity was off on /data

Android could not protect its permission files and logged an error on every write. Turned on once from recovery, without a wipe:

```
adb shell "umount /sdcard; umount /data; e2fsck -fp /dev/block/by-name/userdata; tune2fs -O verity /dev/block/by-name/userdata"
```

## Background work made the screen stutter *

Background apps and Android's app compiler could use all eight cores, like the app on the screen. The ROM has no other brake: its `uclamp` values are for files this kernel does not have, and every `schedtune` value is 0. Background apps and the compiler now get cores 0 to 3, which share one cache; 4 to 7 stay free of them.

Measured with real swipes on the notification shade and cold starts of the settings:

| While this runs in the background | Cores | Late frames | Slowest 5 % of frames | Settings open in |
|---|---|---|---|---|
| nothing | | 16 to 18 % | 61 to 69 ms | 1.0 to 1.3 s |
| compiler, a big app | 8 | 34 to 39 % | 89 to 133 ms | 1.4 to 3.2 s |
| compiler, a big app | 4 | 20 % | 81 ms | 1.5 s |
| an app with eight busy threads | 8 | 20 to 23 % | 73 to 101 ms | 1.3 to 1.8 s |
| an app with eight busy threads | 4 | 12 to 17 % | 48 to 65 ms | 1.1 to 1.3 s |
| the same, reading much memory | 8 | 20 to 46 % | 200 to 250 ms | 5.4 to 6.4 s |
| the same, reading much memory | 4 | 39 to 84 % | 113 to 150 ms | 2.3 to 2.5 s |

Two to four runs each, one for the compiler on four cores. With much memory traffic as many frames are late as before, but the long pauses are shorter. A compile of the biggest app takes 208 seconds instead of about 110. The ROM's own script compiled apps whenever the phone was on the charger, also while somebody used it; it now waits until the screen is off.

Tried without a gain and left out: a higher `schedtune` boost (fewer frames), a CPU group with a smaller share for background apps, and a larger read-ahead (settings 3 to 6 % slower, other apps no clear difference). The shade itself stays the heaviest screen of the phone.

## Most of the ROM's own apps ran uncompiled *

Android compiles an app only after it has a usage profile, and 28 apps the user meets never got one: gallery, calendar, calculator, app installer, share sheet, phone services. `system/compile.sh` compiles them once, from five minutes after a start, on the charger with the screen off. It takes about a minute and 140 MB.

Median cold start of 12 runs each: calculator 761 to 602 ms, gallery 596 to 550 ms. Calendar and Vince did not change.

Apps built into `/product/app` were missed at first, because Android reports them as `run-from-apk` and not as `verify`. Median of three cold starts before and after: SD Maid 1984 and 592 ms, file manager 1358 and 600 ms, camera 720 and 486 ms.

## Two processes ran for nothing *

The AT command service of Qualcomm (`com.qualcomm.atfwd`) starts at every boot and fails to register, because the ROM does not declare it. Vince turns it off with the other [system parts](../app). The helper process of Vince stayed after its first command; it now ends after a minute without work and comes back when needed.

## VP9 video was decoded by the processor *

The chip can decode VP9, but the decoder was not in the ROM's codec list. It is now. Nine test videos from 144p to 1080p, one with changing resolution, gave exactly the same pictures as the software decoder. At 1080p60 it reaches 117 frames per second with 1.2 cores instead of 72 with 3.1.

## Speaker calibration and camera settings were blocked *

SELinux kept the audio service from reading the speaker amplifier's factory calibration, and the camera service from reading its own settings (438 refusals per start). Two rules were added to the policy:

```
(allow hal_audio_default mnt_vendor_file_202504 (file (read getattr open)))
(allow mm-qcamerad camera_prop (file (read getattr map open)))
```

The kernel log now shows that the calibration is loaded, and the refusals are gone. The phone loads a compiled policy from `odm`, so `rom/build.sh` compiles it again with the ROM's own `secilc`, run through qemu. It first checks that the unchanged sources give exactly the policy of the ROM.

## Starting took 7 seconds longer than needed *

- If the script that starts Shizuqu was killed, `init` did not start it again, and the fraud guard and app lock stayed off until the next restart. It was marked `oneshot`. Now it is back within 4 seconds.
- The boot animation was set to play to its end, so the phone waited 5 seconds after it was ready. Now it stops at once.
- `ueventd` labelled the 20,000 files of `/sys` with one core while everything else waited. Android can use all cores for this, the ROM did not turn it on. Afterwards every label, mode and owner was the same as before.

From kernel start to the lock screen: 38.3 seconds before, 30.7 and 31.3 after.

## Any app could become root

CVE-2026-143204: the kernel could use a network socket after it was freed. An exploit is public. Fixed in the [kernel](../kernel), patch 0042 (`vince10`), with 25 more fixes from the 4.19 stable trees. These flaws were already closed in the ROM's kernel: CVE-2026-43499, CVE-2026-53256, CVE-2026-21385, CVE-2025-38352, CVE-2024-53104, CVE-2024-53197, CVE-2024-50302, CVE-2024-43047, CVE-2023-33107. This was read in the source, no exploit was run.

## Memory corruption from BPF buffers

The kernel counted some BPF buffers as kernel memory and mapped them into programs as well. The mark for the first and the use count for the second share one field, so the count went wrong. On other phones with this kernel version it ended in random restarts. It was not seen here, but the same code was there. Fixed in the [kernel](../kernel), patch 0109 (`vince16`).

## Random seed service was locked out *

Android 16 has a service that seeds the random numbers of apps from the hardware generator. A line in the ROM's `ueventd.rc` gave the device to root only, so the service hung without a message. The line is gone.

## Camera could not find the graphics allocator *

SELinux refused the lookup at every camera start. Photos worked anyway. The rule is in [`vendor/sepolicy.cil`](../vendor/sepolicy.cil).

## Every app could open the audio DSP *

`/dev/adsprpc-smd` was readable for everyone. Now only system services and the camera can open it. Camera, sensors and sound still work.

## Double tap to wake could not be turned off *

The touch driver refused every write to the switch, and the ROM gave the power service the rights to the wrong file (`input5`, the touchscreen is `input4`). The touchscreen stayed awake with the screen off whatever the setting said. Fixed in the [kernel](../kernel), patch 0068, and in `vendor/init.vince.power.rc`. With the switch off, the touchscreen now behaves differently when the screen goes off and on, so the switch arrives. Whether touch always works after waking with it off still needs a test with a finger.

## An updated WebView was ignored

A new `webview.apk` was in `/product`, but Android kept using the old version's data, because it looks at the date of the folder and not of the file. After replacing a system app, also `touch` its folder and delete its `oat` folder.

## Data roaming was on by default *

Mobile data abroad could cost money without asking. The default is now off.

## Notifications and the brightness slider buzzed

Android 16 plays short vibrations while a notification is pulled and one more when it comes loose. The motor of this phone cannot play short ones: a slow swipe gave three of 80 ms and a click, which felt like one long buzz. The calls are now off in the system interface ([patch](../rom/source/patches/systemui)). Swipes of 0.25, 0.7 and 1.2 seconds give no vibration, everything else still does.

The brightness slider had the same fault along its way and at both ends, and the same cure. Three drags over the whole slider leave no entry in the list of vibrations, and a long press on the home screen still does.

## Still open

- Three pages crash when opened directly: assisted dialing in the phone app, notification redaction in Settings, and the Google Lens link of the camera. No menu or button on this phone leads to them.

- **The base ROM is signed with keys that anyone can download.** The test phone has our own keys since 29 December, see [status](../notes/STATUS.md#signing-keys). In the base ROM the certificate of its system apps is the same as `platform.x509.pem` in the builder's public [vendor_extra](https://github.com/Project-Nightcord/vendor_extra) repository, where the private key sits next to it. An app signed with that key can get system privileges on this ROM. Install apps only from sources you trust. The real fix is a build with our own keys.
- Security patch level is August 2026. The test phone has the December system files, see [security](SECURITY.md).
- Play Integrity does not pass, see [security](SECURITY.md).
- `Failed to perform launch boost` in the log: the performance service wants libraries that the ROM does not have. A higher processor speed while an app starts was measured by hand: calculator 609 to 548 ms, calendar 635 to 604, Settings 733 to 757. Not worth fixing.
- Missing vendor libraries: Miracast over Wi-Fi Display, low-light camera processing, ANT+. Nothing on the phone uses them.
- The builder reports that Goodix fingerprint readers do not work. A likely cause is fixed in `vince16`: the driver of another phone took the same device number. Not tested, the test phone has an FPC reader.
- A large SD card (about 256 GB and more) can be shown as damaged, because Android stops the check after 45 seconds. **Do not format it**, the data is fine. LineageOS fixed this only in 22.2 and 24.0.
