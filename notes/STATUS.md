# Status, 2 January 2027

## Paused since 2 January 2027

Nothing that is left can be done at a desk, so work rests until there is a server for the full build. The project is not finished. Go on in this order:

1. Run [`rom/check-updates.sh`](../rom/check-updates.sh), also once a month while the phone is in use. An old WebView is the biggest risk.
2. Full build on a rented server and signing at home, see [build day](build-day.md).
3. Flash the zip with wiped data, with and without Google apps, then put in the list of system files, see [the plan](distribution.md#before-the-first-zip).
4. Only the owner can test: calls, SMS and mobile data with a SIM, fingerprint, GPS outside, and two weeks of daily use.

No known fault waits for a fix. What was never tested is listed under [Open](#open).

## On the phone

LineageOS 23.2 (19 August 2026) with the system files of 23 December 2026, everything in this repo, Vince 6.15.2, its [apps](../rom/README.md#apps) in the system, its own indigo wallpaper, boot animation and first home screen with two widgets, [Material 3 colours](../vendor/material-overlays) for the system and its older apps, Material Files as the file manager and as the picker of other apps, a [calculator](../calculator) that starts with the basic keys, a [calendar](../calendar) with Material 3 shapes, a tab for call recordings in the phone app, a home screen with themed icons in the app drawer, a system interface that does not vibrate while a notification is swiped or the brightness is changed, kernel `perf-vince22`, a random MAC address for Wi-Fi, and WebView 159.

Checked: boot, SELinux enforcing, encryption, Wi-Fi with the screen on and off, Bluetooth on/off, photo, video, flashlight, screen recording, timer from standby, forced deep sleep, hotspot next to Wi-Fi, sign-in form of a banking app, start screen of a messaging app.

## Bug scans

Five scans in December: 484 screens opened one by one, all Settings sections and main apps tapped through, 8761 ROM files checked for missing libraries, symbols and broken XML, the logs of a normal start read, and the bugs reported for vince ROMs, LineageOS 23.2, this kernel and related phones checked in the source or on the phone. What was found is in [fixes](../docs/FIXES.md), with what is [still open](../docs/FIXES.md#still-open).

A sixth look at the log on 31 December, 23 minutes after a start, found nothing new that a user would notice.

Reported elsewhere, not present here: bad frames from the VP8 encoder, restarts, blocked apps, missing swap, navigation gesture freeze, files shortcut crash, time zone, notification light, vibration, double photos, silence with reverb and virtualizer together, hotspot.

While the phone is on 5 GHz Wi-Fi its hotspot is on 5 GHz too, whatever the setting says; the radio cannot do both.

## Open

- Vince 6.15.2 is installed. Sleep mode and several sounds at once were tested. The page for hotspot devices opens, but no device was connected or blocked yet. The system has the same version.
- Android cannot pick a holder for the role of the document manager, because Vince and Material Files answer the same request as its own picker. The picker keeps its permissions, so nothing is known to fail.
- The phone app, the folder picker and the Turkish texts of 1 January are on the phone. Tested with a sample file: day and time from the file name, Back with the dialpad open, rotation, a cut. Not tested: a real recording, a cut of an AMR recording, a folder picker that begins on an SD card, and the text after choosing a folder on a server.
- **Security patches, second stage.** Since 30 December the phone has the December 2026 system files, but still shows August. Raise `ro.build.version.security_patch` in the system and the patch date in the `boot` header to 2026-12-01 together, after some days without problems. This upgrades the encryption keys: afterwards the August system cannot open `/data`, and going back also needs the `userdata` backup.
  - How it was made: [`rom/december.sh`](../rom/december.sh) compares an official August build (`Mi8937`) with the official December build (`gta4xl`, also made for the Cortex-A53), takes only what changed and compiles the boot image and apps again for this phone, see [the report](december-patches.md). The result was signed with our keys on the owner's computer.
  - 392 files replaced, 6 root certificates added, 36 removed. SELinux policy, `init`, `libui`, vendor and kernel are ours. Also ours: `vold`, `libfs_mgr`, `libsnapshot`, `gsid` and `abb`, because their source did not change.
  - `gta4xl` is a tablet, so its texts say "tablet". 30 apps with the same code were taken by hand from the `violet` build of the same day, which is a phone. `rom/december.sh` can now do this itself.
  - The new files come from a `userdebug` build. `ro.debuggable` is 0 and `adb root` is refused.
  - Checked before writing: content, mode, owner, label and certificate of every file, missing symbols, new app permissions, core programs on an emulated Cortex-A53. This last test is needed: a first try with the `violet` build ended in recovery, because that build is for a newer processor.
  - Checked on the phone: several starts, SELinux enforcing, encryption, 25 apps opened without a crash, photo, H.264, VP9 and AV1 video, Bluetooth on/off, Wi-Fi after sleep, hotspot. Not checked again: SIM calls, sound by ear, GPS, fingerprint.
  - The boot image has `androidboot.init_fatal_reboot_target=recovery`: a return to recovery right after the start means that `init` failed.
  - The same steps work for later months as long as `gta4xl` gets 23.2 builds. Images, backups and keys are on the owner's computer.
- The zip from `rom/build.sh` was never flashed. On 30 December it was built from start to end with the December files, the random MAC address and throw-away signing keys, and every file was compared with the images of the phone. What differs is explained: Google apps, signatures, WebView version, and apps taken from the tablet build because `PHONE.zip` was not given. Built again on 31 December with `vince17`, Vince 5.0, the new dialer, the bundled apps and WebView 159, in 12 minutes, without an error. The same evening once more with the December files, Vince 6.4, all overlays and the [patched apps](../rom/README.md#patched-apps), without WebView 159; the four patched apps in the images are byte for byte the ones given. On 1 January 2027 for the first time with every option at once: 7 apps, WebView 159, `vince20`, Vince 6.12, the indigo look; see [the table](../rom/README.md#tested). A flash test needs a second phone or a full wipe, because this phone has its own signing keys.
- WebView does not update by itself. Run [`rom/check-updates.sh`](../rom/check-updates.sh) once a month; on 1 January 2027 everything was current. For a newer WebView, sign the APK and install it with `adb install -r`. `rom/build.sh` ships 151 unless it gets a newer file, see [WebView](../rom/README.md#webview).
- Not translated: one text in IR Blaster, and texts of the gallery for photos of dual cameras.
- **Decided by the owner on 31 December:** the full build is made on a rented server. The change to the signing layout of `rom/sign.sh`, the data wipe and the first flash of the zip happen on the same day, after a backup.
- Android's role for the system document picker has no holder, because three apps answer for files and it wants exactly one. Nothing is lost: DocumentsUI has the permissions of the role through its signature.
- Two wake-up sources have no SELinux label, so battery statistics cannot name them. Sleep is not affected.
- The indigo look is on the phone. A phone that had the old wallpaper keeps its old palette, because Android stores the colours of a wallpaper; `cmd wallpaper set-dim-amount 0.1` and then `0` makes it read them again.
- SELinux refusals in the log, 30 minutes after a start on 1 January 2027: none from the thermal, power or USB service. The Wi-Fi services were refused four times (debug and driver properties, one folder), and Wi-Fi works. So no rule from Mithorium 24.0 was added.
- With the screen off, the first network search of the Wi-Fi chip often finds nothing, although the access point is close. `vince16` repeats it after 5 seconds, so Wi-Fi is back in 5 to 16 seconds; once, right after a restart, it took 37. Earlier tests waited 14 to 25 seconds and called this a failure. The cause is in the chip firmware.
- The random MAC address needs kernel patch 0108. Delete `/product/overlay/vince.wifi.mac.apk` before going back to `vince13` or older, or Wi-Fi does not connect.

## Tested by version

Newest first. What is running now is at the top of this page.

### Protection

- The Shizuqu part of the fraud guard was tested on the phone with a harmless app of our own: refused, allowed on the page, taken back again, and a process with shell rights it had left behind. If the server is ended several times in a row, the start script waits longer each time, up to 16 minutes; the guard itself keeps running.
- The protection was tested on the phone on 1 January with Vince 6.12.3, with an empty app that has no code, a harmless test file and settings changed for a moment:
  - Fraud guard: drawing over apps, usage access, installing apps, access to all files, SMS, VPN, notifications and the screen were switched on from outside. Each was off again when looked at next, after 0.5 to 3 seconds, and gave a notification. An app allowed in Vince keeps its access, and loses it when it is taken off the list. With a second empty app and the switches in Android's own settings: keyboard 0.9 s, administrator 0.8 s, notifications 0.9 s, default home app 0.1 s until it was taken back. Not repeated with this version: the default phone and SMS app (last with Vince 4.5), a running VPN and Shizuqu (both last with 6.8.2).
  - Antivirus: finds the EICAR test file in Downloads, and deletes it on request.
  - Phone check with Vince 6.13.0: one press checks the system files and then scans. It named both files that had been changed from recovery for a test, and the EICAR file until it was deleted. A third changed file, in `/vendor`, was not noticed; since then the list covers `/vendor` and `/odm`. The warning for an old WebView was tested only as a unit test, because the phone has the newest one.
  - Phone check: a proxy is shown at once and is gone from the list after it was removed. The system files are as in the signed list.
  - Internet switch: a browser cannot load a page while it is off, and can again afterwards.
  - App lock and USB with a PIN: see the [lock test](../docs/SECURITY.md#lock-test).

### First start

- On 1 January all 23 apps of the ROM with an icon, except the Play Store, were opened with empty data, in a temporary second user that was removed afterwards. None crashed. This is not a data wipe: the setup wizard was skipped, and Shizuku, encryption and the first start of the system were not part of it.

### Vince

- 1 January, written into the system together with Vince 6.12.6: the recordings tab shows a message instead of stopping the phone app when Android refuses the list or a file. Tested with a fake call: the recording appears by itself when the call ends, plays, and a damaged file gives the message. A refused list was tested on the computer only.
- Vince 6.12.6: the main page, phone check, antivirus, fraud guard and the problem report open without a crash; `rom/test/device-smoke.sh` names only two SELinux refusals from the seconds in which the temporary user was started and ended. The rules for lists, reports, certificates and sensors have unit tests. Not tested on the phone: an interrupted signature, a scan that goes on after a file was deleted, and a default app taken off the list.
- Vince 6.12.5 turns Aperture off next to GrapheneOS Camera. Tested: with Aperture as the only camera it stays on, with both it is off after 3 seconds, and when it is turned on again it stays on after a restart of Vince.
- Vince 6.12.4 is in the system. The app lock did not lock again after the screen was off. Android holds display events back from processes it counts as cached and judges by the user id. Its own `com.android.shell` runs for a moment at every start, and when it is idle, our background process, which has the same id, hears nothing any more (`dumpsys display`: `cached=true pendingDisplayEvents=20`). Vince now looks at the screen itself whenever the keyguard, an app or a task changes. Tested in that state: 2, 3 and 6 seconds off, also with a keyguard that comes only after 30 minutes.
- The switch for USB only sets `deny_new_usb`, which the kernel checks for devices plugged into the phone. A computer is not affected, so the text in Vince was corrected.
- Vince 6.12.3, light theme: home screen with the widgets, main page, phone check, fraud guard and antivirus have no cut or faint text.
- Vince 6.12.3 and the phone app with the fix for the names of recordings are in the system. Tested: Shizuqu stopped during a scan, then Vince restarted: the page says that only apps were checked and the widget does not say clean; after a full scan it does. Also `rom/test/device-smoke.sh`. Not tested on the phone: two accesses allowed within seconds, a change that Android refuses, and the notification after leaving the page during the file check; the rules behind them have unit tests.
- Vince 6.12 is in the system, with VLC and LocalSend. Both open; VLC played a video with the hardware decoder, and LocalSend sent and received a file of 30 MB over Wi-Fi at 9.8 MB/s, unchanged. Not tested: whether LocalSend finds other devices by itself. Vince 6.11.1: Not tested: a change that Android refuses.
- Vince 6.11 is in the system. It shows what a backup holds before a restore. Tested with a backup of this phone, which has no locked app and no blocked number.
- Vince 6.10.4. A new app is checked within a second of the job starting. Not tested: an install while Shizuku is still down, it was back before the job started.
- Vince 6.10.3. Its pages carry the flag that hides windows of other apps. Not tested: the app lock with it, and an app that really draws over Vince.
- Vince 6.10.2. Removing a proxy was measured with an address and with a script, twice in a row: both are gone.
- Vince 6.10.1. Tested: a backup and a restore while the phone was turned, with no difference in permissions and settings. Not tested: a broken certificate file.
- Vince 6.10 checks the proxy and private DNS. Tested with a proxy of 127.0.0.1 and another DNS server: both on the page and in the warning of the daily check, and the proxy removed from the page. Also the warning for private DNS turned off. Not tested: a proxy of one Wi-Fi network, and how the page shows a proxy script.
- Vince 6.9 tells root certificates apart by their SHA-256. Tested on the phone: reading the 113 certificates of the system with this code, the page and the daily check without an added certificate. Not tested: the warning with a certificate that was really added.
- Vince 6.8.3. Tested: a backup, and a restore while the phone was turned, with no difference in permissions and settings before and after. Not tested: closing the page while the file is written.
- Vince 6.8.2 was tested on the phone: access to Shizuqu given three times in a row was taken back with a single restart of the server, a VPN of Android's own kind ended within a second, and a backup went on while the phone was turned. Not tested: the warning for a VPN that cannot be ended.
- Vince 6.8.1 ends a VPN of Android's own kind (IKEv2, no service in the app); tested with an app of our own and a server that does not exist. Android itself drops one default route rule as soon as such a VPN starts, also when the app ends it: TCP keeps working, a plain `ping` from the shell fails until Wi-Fi connects again. The odd package and class names are covered by unit tests only.
- Vince 6.7 was tested on the phone with a right list, a list that did not match one file, an altered list and no list. The comparison takes 12 seconds, 28 right after a start. When the weekly check cannot finish, Android runs it again after about 30 seconds, then later and later (tested with a copy that always fails). Starting the job by hand with `cmd jobscheduler run -f` moves the next one a week further; cancel job 74 and restart to plan it anew. The first list trusts the phone as it was on 31 December; compare with an independent build when there is one.
- Vince 6.6 was tested on the phone: backup, wrong password, damaged file, an app with another signature, an app that is not installed, app lock without a screen lock, and a backup before and after with no difference. Not tested: a restore after a data wipe, and backup with the app lock on, which asks for the screen lock.

### Kernel

- `vince22` is new since 1 January, see [the report](kernel-vince22.md). Tested: a start, SELinux enforcing, encryption, focus by touch, two photos of the rear camera and one of the front one, a 4K video at 30 frames with sound, `rom/test/device-smoke.sh`. Over about 50 starts of the camera its memory went up by 9 MB each time and was given back after about ten, between 82 and 165 MB; this was not compared with `vince21`. The wrong values that the new checks refuse were not provoked. To go back, write the `vince21` image; no wipe is needed.
- `vince21` is new since 1 January, see [the report](kernel-vince21.md): memory is read faster with the screen on. Tested: starts, SELinux enforcing, encryption, Wi-Fi, a photo, `rom/test/device-smoke.sh`. Not tested: battery use, standby, video, a call. To go back, write the `vince20` image; no wipe is needed.
- `vince20` is new since 1 January, see [the report](kernel-vince20.md). Tested: three starts, SELinux enforcing, encryption, 8 cores, Wi-Fi, sensors, focus by touch, two photos, a 4K video with sound, a video with sound in VLC, no crash. The cases that the new checks refuse were not provoked. Not tested: USB, hotspot, a call, deep sleep. To go back, write the `vince19` image; no wipe is needed.
- `vince19` is new since 1 January, see [the report](kernel-vince19.md). Tested: starts, SELinux enforcing, encryption, 8 cores, 50 sensors, all input devices, Wi-Fi back in 4 seconds, infrared messages from 20 ms to 1.9 s (only the time they took, no device received them), photos with both cameras, focus by touch, 4K video with the rear and 1080p with the front camera, flash of both cameras as a torch, no crash. Not tested: exFAT cards and sticks, USB accessories, fingerprint, sound by ear, a full day of use. To go back, write the `vince18` image; no wipe is needed.
- `vince18` is new since 1 January, see [the report](kernel-vince18.md). Tested: starts, SELinux enforcing, encryption, config, Wi-Fi off and on, 50 sensors, both cameras found and the preview of the rear one, a VPN of Android's own kind, all input devices, no crash. Not tested: USB sticks and network adapters, hotspot, video, sound, a full day of use. To go back, write the `vince17` image; no wipe is needed.
- `vince17` is new since 31 December: 25 security and stability fixes, see [the report](kernel-vince17.md). Tested: starts, SELinux enforcing, encryption, 11 of 12 Wi-Fi restarts within 14 seconds (one took over 25, while 600 MB were written at the same time), a 600 MB file copied without an error, three of three reconnects with the screen off in 6 seconds, hotspot next to Wi-Fi, 11 apps opened, 4K video at 30 frames, Bluetooth on/off, no crash. Not tested: USB sticks, sound cards and network adapters (patches 0118 to 0121, 0129, 0130, 0134), IPv6, VPN, a full day of use. To go back, write the `vince16` image; no wipe is needed.

## Waiting for the owner, at home, last

GPS under open sky: indoors the engine starts and asks for help data, but the modem reports no satellite at all, not even an empty list, in 7 minutes. The files are the right set and an empty `gps.conf` changes nothing, so only a test at a window or outside can tell whether it works.

Also: USB tethering and file transfer, headset microphone in an internet call, a keyboard or a stick plugged in while locked, three-finger swipe with real fingers, IR on a TV, touch after waking with double tap to wake turned off (if it does not react, press the power button twice and turn the setting on again). Sign-in to a banking app comes last.

Not planned on this phone: standby drain (worn battery), calls and recording over the mobile network (no service), fingerprint.

Not tested either: a real voice or video call in a chat app, idle Wi-Fi and Bluetooth off, a real data wipe, dialer lookup when contacts cannot be read, and the automatic switch-off of system parts after a data wipe.

## Known limits, not changed

- App lock: a screen with "CallActivity" in its name is never locked, and a locked app's last picture stays visible in the recent apps. It finds calls that run already when its service starts, but this was only tested on the computer.
- Dialer: starting a recording runs on the main thread, as in the original. If the call screen crashes, a hidden unfinished file stays until Android removes it. The dialer was tested with a fake line only.
- Source build: nobody has built it. It needs about 400 GB of disk, so a rented server and the owner's decision; Colab Pro is too small. Open: Mi-Thorium code against the newer LineageOS, the size of `/product`, the keystore on the first encrypted start, and the build itself. The Pixel 2 fingerprint stays (owner, 2 January 2027).
- `vince` has no official build newer than August. The builds of 30 December for `gta4xl` and `violet` give the same files as those of 23 December, so there is nothing to do until the January patches.

## Public repository

The owner made it public on 28 December and keeps it so. No keys, passwords or numbers of the phone were found in the history.

1. Eight commits of 28 December show the owner's private address. Newer ones use a `noreply` address.
2. Do not publish the draft release `rom-boot`: it has the ROM's `boot.img` and Dialer.
3. Flash the finished zip once on a phone that may be wiped.

## Working on the phone

- Android lets a program started from the shell load libraries only from `/data`. The Shizuqu server therefore did not start from `/product/app`; [`shizuku.sh`](../system/shizuku.sh) keeps a copy of its libraries in `/data/local/tmp/vince-shizuku`.
- Play Protect asks before `adb install` of an unknown app and the command waits for the answer.
- Vince and the dialer are system copies in `/product`. Write every new release there too, or a data wipe brings the old one back.
- After `system` or an APEX module changes, Android drops the compiled code of most apps (124 of them on 30 December, Play services too) and they run slower. Compile the often used ones again with `cmd package compile -m speed -f PACKAGE`. Play Store then started in 663 ms instead of 862.
- Write to a partition from recovery only when nothing on it is mounted; wait about 20 seconds after recovery starts.
- Android writes setting changes late. Wait about 25 seconds before a restart, otherwise they are lost.
- `monkey` turns auto-rotate back on, even to start one app. Use `am start`.
- The empty-data setting needs `cmd appops set --uid PKG OP ignore`; without `--uid` Android 16 ignores it.
- The shell process cannot observe settings (`Failed to find PID`), so a job in Vince does it.
- Shizuqu has the package name of Shizuku but another signature: uninstall the old one first. Its own "Start on boot" stays off because it turns on wireless debugging.
- After a restart the fraud guard is ready about 10 seconds after the home screen. What an app got before that is taken back then.
- The fraud guard is on. Allowed for SMS: Messages, Play services, Play Store, Phone. Allowed for notifications and the screen: none.

- After every write to `/system`, `/system_ext` or `/product`: start the phone, run `rom/filelist.sh`, read the differences and write the new list. Otherwise Vince reports the files you changed yourself.

## Signing keys

The base ROM and its OTA certificate use public keys. On 29 December the phone was moved to our own: 187 apps, 35 APEX modules with 26 apps inside them, two `mac_permissions.xml`, `otacerts.zip`, and `ro.build.version.incremental` in two `build.prop` files. Apps signed with the public platform key now get no system permission, cannot join `android.uid.system` and cannot replace Settings.

- `com.android.apex.cts.shim` was not re-signed, because Android checks its hash. Its two apps ask for no permissions.
- Keys, tools and old files are on the owner's computer, not in this repo.
- **`rom/build.sh` signs only with `SIGN_KEYS`. Do not flash an unsigned zip on this phone.** [`rom/sign.sh`](../rom/README.md#signing) does all of the above except `ro.build.version.incremental`. It was tested on public builds with throw-away keys, not with our keys and not on the phone. New system files (Vince excepted) must be signed with the matching new key, and all apps of a shared user ID must change together.
- APEX images use shared blocks. After writing into one, compare every file in it.

Still weaker than a phone with a locked bootloader: nobody checks the system files at startup, so someone with the phone in hand can change them. Xiaomi no longer updates the modem and other firmware.

## Closed, do not try again

- Background apps killed for low memory: only in the first minutes after a start. Of twelve apps opened in a row eleven were still in memory the second time, with 0 to 4 kills. The threshold (`lowmem_min_oom_score`) can only be changed in the ROM and is not worth it.
- Janky notification shade (12 to 15 % of the frames with real swipes): the same at 652 and 1401 MHz minimum, blur is already off. It is SystemUI's own drawing work.
- Fingerprint service refused to set `persist.vendor.sys.fp.vendor`: it only notes the name of the sensor and nothing in `/vendor` was found that reads it. The service starts a session with the sensor and finishes its first listing. Adding a line to `vendor_property_contexts` would silence it, but gains nothing.
- `qipcrtr_socket` denials for `kernel` at boot: the modem diagnostics driver. Better left refused.
- `debug.sf.latch_unsignaled=0`, which other trees use: no difference (5 to 8 % janky frames on the home screen, 2 % in Settings, before and after).
- The app freezer works (54 processes frozen) and the Java heap already has the 4 GB values.
- Play Integrity: the security chip cannot attest, see [security](../docs/SECURITY.md).
- Kernels `vince11` (smp2p interrupt without `NO_SUSPEND`) and `vince12` (freezable Wi-Fi work queue): built, never flashed, expected gain close to none. The branches are deleted.
- Rejected by the owner: automatic restart, compacting background apps, thermal HAL change, Rethink, LTE only.
- Rejected for other reasons: battery capacity patch (does not apply), KCAL (weakens a kernel protection), 3 A charging, stronger touch boost, PASR libraries, swap file on `/data`, Dolby, 1000 Hz timer, hardened_malloc.
- Mi Remote: uses the normal Android IR interface, gets its codes from Xiaomi's server, and Play Protect blocks it for collecting tracking data. IR Blaster stays the default.
