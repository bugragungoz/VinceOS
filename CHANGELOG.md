# Changelog

Changes of the ROM. The [app](app/CHANGELOG.md) has its own list; causes and measurements are in [fixes](docs/FIXES.md).

## 2 January 2027

- Vince 6.15: files of Google apps flashed after the ROM are no longer reported as foreign. Any other new file still is
- The goal is now one zip for everybody, see [the plan](notes/distribution.md). In the source build Android turns on encryption and fs-verity itself, so the flash needs no computer
- The [install guide](docs/INSTALL.md#google-apps) says which Google apps to flash, and that it must be right after the ROM
- A zip from source can be flashed only on `vince`. The device tree also let other phones of the family take it
- Vince 6.14: sleep mode, devices on the hotspot, and several sounds at once
- The base ROM was compared with an official LineageOS build, file by file: [nothing that does not belong there](notes/base-rom.md)
- `rom/build.sh` refuses to build with public signing keys, and `rom/make-keys.sh` makes your own
- `rom/source/save.sh` keeps a copy of the sources that could disappear

## 1 January 2027

- The phone stays smooth while something heavy runs in the background: background apps and Android's app compiler get four of the eight cores. The ROM's own compile script waits until the screen is off
- Vince 6.13: one button for the whole phone check, and a warning for an old web page engine. The check of the system files covers the vendor part too
- For the build from source: 20 small fixes for Android itself, against deadlocks and memory leaks. Not built yet
- New look in indigo: logo, wallpaper, boot animation and icon. The palette is Android's own calm one instead of the vivid one; the style can be changed in the settings as before
- VLC and LocalSend come with the ROM
- The question for a permission has the colours of the wallpaper in the dark theme too
- The brightness slider no longer makes the phone buzz
- Phone app: a call recording that cannot be read or played gives a message instead of stopping the app
- Vince 6.12.6: small fixes in the antivirus, the problem report, the fraud guard and the phone check
- Vince 6.12.5: only one camera app after a data wipe
- Vince 6.12.4: the app lock asks again after the screen was off. Before, it did so only in the first minute after a start
- Vince 6.12.3: an antivirus scan that could not read the files no longer counts as clean, and small fixes in the fraud guard and the check of the system files
- Kernel `vince22`: two small fixes in the camera driver
- Kernel `vince21`: reading from memory takes about a quarter less time while the screen is on
- Kernel `vince20`: a small round, checks on values from the camera service and the sound processor
- Recordings tab: a new name that began with dots and spaces could come out as spaces only, and an emoji at the longest length was cut in half
- Recordings tab: cuts and recordings show the time of the call, Back closes the dialpad first, the tab stays open after a rotation, and a cut that Android refuses no longer closes the phone app
- Folder picker begins on the SD card if the app asks for it
- Turkish: six missing texts and two wrong words in the gallery, calendar, updater, button and sound settings
- Kernel `vince19`: 43 fixes, among them exFAT cards and sticks, the USB cable, the infrared, touch and camera drivers; drivers of other phones are off
- Vince 6.10: the phone check shows a proxy and a foreign private DNS server, and warns when one is new
- Vince 6.9: the phone check notices a root certificate that takes the place of another, and names it
- Vince 6.8.3: a small fix for the date of the last backup
- Vince 6.8.2: fixes from a second review of the fraud guard, backup and antivirus
- Kernel `vince18`: SCTP and other unused network and USB drivers are off, only signed modules load, and SELinux cannot be turned off any more
- Vince 6.8.1: three ways past the fraud guard closed, and fixes for the antivirus and the number lookup
- Vince 6.8: the fraud guard also takes back access to Shizuqu
- Vince 6.7.2: the weekly file check tries again when it could not finish, and small fixes
- Vince 6.7.1: fixes for the backup, the file check and the problem report after a review

## 31 December 2026

- Vince 6.7 compares the system files with a signed list in the ROM every week, see [the list](rom/README.md#list-of-system-files)
- Vince 6.6: encrypted backup of its settings, first steps for a new phone, and a problem report
- Apps choose folders with Material Files too, so the phone has one file manager. Android's picker opens only for places of other apps, such as a cloud
- Green look: new wallpaper, icon and boot animation, and a home screen with a clock and a status widget. A new phone starts with the vivid palette and themed icons; the style can be changed in the settings as before
- "Who is it?" on the call screen shows what a website you choose says about an unknown number. Optional: the lookup starts by itself while the phone rings
- Vince 6.5
- `rom/build.sh` can put the patched calculator, calendar, home screen and system interface into the zip
- Calendar with Material 3 shapes and the colours of the wallpaper everywhere
- Calculator starts with the basic keys; the scientific ones are in its menu
- Phone app: a tab to play, cut, rename and share call recordings
- Vince 6.3: number lookup on a website you choose, and Material Files as the file picker of other apps
- The ROM has a name: VinceOS. It starts with its own animation
- Vince 6.1: Material 3 look and a new icon
- Shizuqu starts again if Android stops it. Until now the fraud guard and the app lock then stayed off until the next restart
- Kernel `vince17`: 25 security and stability fixes. One of them closes a gap in the fix for CVE-2026-143204
- Own wallpaper and a first home screen without gaps. The colours of the system and of Vince follow the wallpaper
- Vince 6.0: fewer pages. Everything Android or another page already did is gone
- Vince 5: apps with calls, freezing apps, an antivirus scan that continues where Android stopped it, fixes for light theme and large text
- Hail is no longer part of the ROM; Vince freezes apps itself
- Call recording goes on in conferences and with hidden callers, and ends properly before the storage is full

## 30 December 2026

- System files of the official LineageOS build of 23 December (optional in the build)
- Kernel `vince13` to `vince16`: second round of security fixes, random MAC addresses on Wi-Fi, BPF memory corruption, faster reconnect with the screen off, Goodix fingerprint driver
- Vince 4.0: own antivirus. File manager, cleaner, camera, IR remote and Shizuqu are part of the ROM
- The ROM can be signed with your own keys
- The ROM's own apps are compiled, so they start faster
- Random seed service and the camera's graphics memory work again

## 29 December 2026

- Kernel `vince10`: CVE-2026-143204, which let any app become root, and 25 more fixes. Double tap to wake can be turned off
- Wi-Fi reconnects while the screen is off
- Apps can no longer open the audio DSP
- Starts 7 seconds faster
- Hardware VP9 video, speaker calibration, camera settings, data roaming off by default

## 28 December 2026

- First version: encrypted `/data`, hardware keystore, Wi-Fi settings, headset microphone in internet calls, patched kernel, Vince app, call recording and caller warning, Turkish texts
