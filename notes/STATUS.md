# Status, 30 December 2026

## On the phone

LineageOS 23.2 (19 August 2026) with everything in this repo, Vince 3.1 and the matching dialer, kernel `perf-vince10` and WebView 159.

Checked: boot, SELinux enforcing, encryption, Wi-Fi with the screen on and off, Bluetooth on/off, photo, video, flashlight, screen recording, timer from standby, forced deep sleep, hotspot next to Wi-Fi, sign-in form of a banking app, start screen of a messaging app.

## Bug scans

- First: 484 screens opened one after another. The crashes left are in [fixes](../docs/FIXES.md#still-open).
- Second: all Settings sections and the main apps tapped through, kernel log read, 8761 ROM files checked for missing libraries, symbols and broken XML, apps and cameras opened in a row. No crash. What was found is fixed and listed in [fixes](../docs/FIXES.md): Wi-Fi with the screen off, speaker calibration, camera settings, VP9, data roaming.
- Third: logs of a normal start. The phone now starts 7 seconds faster, see [fixes](../docs/FIXES.md).
- Fourth: known flaws and reported bugs of LineageOS 23.2, this kernel and other vince ROMs, checked on this phone. Found and fixed: CVE-2026-143204, open audio DSP, double tap to wake, stale WebView data. Not present here: navigation gesture freeze, files shortcut crash, time zone, notification light, vibration, double photos, silence with reverb and virtualizer together, hotspot.

While the phone is on 5 GHz Wi-Fi its hotspot is on 5 GHz too, whatever the setting says; the radio cannot do both.

## Open

- **Security patches.** The phone has August 2026, LineageOS 23.2 is at December 2026. This needs a build from source (`claude/cloud-rom-source`, on hold) or a newer build from the maintainer.
  The owner's computer (16 GB memory, 229 GB free) is too small for a build from source. Another way is in progress: take the system files from an official LineageOS 23.2 build of 23 December 2026 (patch level 2026-12-01) and keep our vendor, kernel, Qualcomm files, SELinux policy and `init`.
  - First try, 30 December, with the `violet` build: the phone went back to recovery within seconds. That build is made for a newer processor (`armv8-2a`), so even `init` stops with "Illegal instruction" on the Cortex-A53. `/data` was never mounted. The old system was written back, compared byte for byte, and the phone starts normally.
  - Next try: the `gta4xl` build. It is the only current 23.2 target with the same setting (`armv8-a`, `cortex-a53`, 64 and 32 bit). It is an Exynos device, so first compare what it lacks against `violet`: boot class path, Qualcomm classes, libraries.
  - Compared on 29 December: only about 140 files really changed since August. `rom/december.sh` collects them and rebuilds the boot image and compiled code; tried on an official build for a sister phone, not on ours. Next: run it at home with our ROM zip. Steps in [the note](gta4xl-december.md).
  - Before writing anything: run core programs of the merged system with `qemu-aarch64-static -cpu cortex-a53` in a chroot. This test shows the `violet` error on the computer, and our current system passes it.
  - Keep `ro.build.version.security_patch` at 2026-08-01 for the first start. Raising it upgrades the encryption keys, and the old system could then no longer open `/data`.
  - The boot image has `androidboot.init_fatal_reboot_target=recovery`: a return to recovery right after the start means that `init` failed.
  - Backup images, scripts and signing keys are on the owner's computer. Merging, signing and flashing can only be done there.
- The zip from `rom/build.sh` was never flashed. It was built and checked on 29 December on a plain Ubuntu 24.04, in 90 seconds: only the intended files differ from the original ROM, with the right mode, owner and label, and they match the phone apart from comments and signatures. A flash test needs a second phone or a full wipe, because this phone has its own signing keys.
- WebView does not update by itself. Look at the [LineageOS repository](https://github.com/LineageOS/android_external_chromium-webview_prebuilt_arm64) once a month, sign the APK and install it with `adb install -r`. `rom/build.sh` still ships 151.
- Not translated: one text in IR Blaster.

## Waiting for the owner, at home, last

Standby drain unplugged (since `vince4` the kernel uses a sleep level that was never used before; if the phone does not wake, go back to `vince3`), USB tethering and file transfer, SIM call and recording, headset microphone in an internet call, app lock with a real PIN, three-finger swipe with real fingers, IR on a TV, fingerprint, GPS, touch after waking with double tap to wake turned off (if it does not react, press the power button twice and turn the setting on again).

Not tested either: idle Wi-Fi and Bluetooth off, Hail, empty location data, dialer lookup when contacts cannot be read, and the automatic switch-off of system parts after a data wipe.

## Branches, not merged

| Branch | |
|---|---|
| `claude/cloud-kernel-smp2p`, `claude/cloud-kernel-wifi` | `vince6` and `vince7`: `vince5` plus one sleep change each. Built, not flashed. Measure one at a time |
| `claude/cloud-ci` | Workflows for the app and the dialer |
| `claude/cloud-rom-source` | Patches and steps for a build from source, not built |
| `claude/cloud-review` | Code review, all findings are fixed |

## Working on the phone

- Vince and the dialer are system copies in `/product`. Write every new release there too, or a data wipe brings the old one back.
- Android writes setting changes late. Wait about 25 seconds before a restart, otherwise they are lost.
- `monkey` turns auto-rotate back on, even to start one app. Use `am start`.
- The empty-data setting needs `cmd appops set --uid PKG OP ignore`; without `--uid` Android 16 ignores it.
- The shell process cannot observe settings (`Failed to find PID`), so a job in Vince does it.
- Shizuqu has the package name of Shizuku but another signature: uninstall the old one first. Its own "Start on boot" stays off because it turns on wireless debugging.
- The fraud guard is on. Allowed for SMS: Messages, Play services, Play Store, Phone. Allowed for notifications and the screen: none.

## Signing keys

The base ROM and its OTA certificate use public keys. On 29 December the phone was moved to our own: 187 apps, 35 APEX modules with 26 apps inside them, two `mac_permissions.xml`, `otacerts.zip`, and `ro.build.version.incremental` in two `build.prop` files. Apps signed with the public platform key now get no system permission, cannot join `android.uid.system` and cannot replace Settings.

- `com.android.apex.cts.shim` was not re-signed, because Android checks its hash. Its two apps ask for no permissions.
- Keys, tools and old files are on the owner's computer, not in this repo.
- **`rom/build.sh` does not re-sign. Do not flash its zip on this phone.** New system files (Vince excepted) must be signed with the matching new key, and all apps of a shared user ID must change together.
- APEX images use shared blocks. After writing into one, compare every file in it.

Still weaker than a phone with a locked bootloader: nobody checks the system files at startup, so someone with the phone in hand can change them. Xiaomi no longer updates the modem and other firmware.

## Closed, do not try again

- Play Integrity: the security chip cannot attest, see [security](../docs/SECURITY.md).
- Rejected by the owner: automatic restart, compacting background apps, thermal HAL change, Rethink, LTE only.
- Rejected for other reasons: battery capacity patch (does not apply), KCAL (weakens a kernel protection), 3 A charging, stronger touch boost, PASR libraries, swap file on `/data`, Dolby, MAC randomization (Wi-Fi did not connect with it), 1000 Hz timer, hardened_malloc.
- Mi Remote: uses the normal Android IR interface, gets its codes from Xiaomi's server, and Play Protect blocks it for collecting tracking data. IR Blaster stays the default.
