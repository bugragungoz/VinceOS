# Status, 28 December 2026

## On the phone

LineageOS 23.2 (19 August 2026) with everything in this repo: kernel `perf-vince4`, Vince 2.0, patched Dialer, encryption, Keymaster 3.0, Wi-Fi and headset fixes. Tested with fake calls, Wi-Fi, camera start and Bluetooth on/off. A patched ROM zip with the same files was built but never flashed.

## Waiting for the owner, at home, last

Standby drain with `vince4` unplugged (it enables a sleep level that was never used; if the phone does not wake, go back to the previous kernel), SIM call and recording, SMS code, headset microphone in a WhatsApp call, app lock with a real PIN, three-finger swipe with real fingers, IR on a TV, fingerprint, GPS.

## Can be done in the cloud

1. **CI for the app and the dialer.** Workflows that run `./gradlew test lint assembleRelease` in `app/` and build `dialer/` (the stock APK is `Dialer-asil.apk` in the draft release `rom-boot`). Upload unsigned results as artifacts, 30 days.
2. **Next kernel.** `notes/kernel-next/` has 16 more upstream security fixes (xfrm, tun, HID, USB audio, RNDIS, NCM, FunctionFS, kgsl) that were selected but never built. Check that they apply after 0027, review each one against `dd9b202f7`, build on a branch. Not for the phone until `vince4` has passed the standby test.
3. **ROM from source.** `notes/source/` has a draft manifest and notes. The point is our own signing keys: the current ROM uses keys that are public. Port the fixes in `rom/build.sh` to device tree patches, write the build steps for a rented machine (about 600 GB disk, 64 GB RAM; Colab is too small). Do not rent anything; the owner decides. Do not generate the real keys in the cloud.
4. **Code review** of `app/` and `dialer/`: bugs, battery use, wording in both languages.

## Feature candidates, owner has not chosen yet

| Candidate | Note |
|---|---|
| Compact background apps into zram | Kernel lacks `MADV_COLD`/`MADV_PAGEOUT`. Patch for another 4.19 tree: `Qwertyysl/Cusrom-Lancelot` `e163bc0044`. Memory management risk, needs measuring |
| Kernel heap hardening | `SLAB_FREELIST_RANDOM`, `SLAB_FREELIST_HARDENED`, `LDISC_AUTOLOAD=n` |
| Safer sysctl values | `dmesg_restrict`, `protected_hardlinks`, `protected_symlinks`, `protected_fifos`, `protected_regular` |
| Block new USB devices while locked | LineageOS Trust; the service exists, the setting was not confirmed on the phone |
| Per-app internet switch | Already in LineageOS, needs a shortcut in Vince |
| Reboot after N hours locked | Data goes back to encrypted. No alarms or messages until unlock |
| Turn Wi-Fi off after a while without a network | From CalyxOS |
| Freeze rarely used apps | Hail. Not for banking apps |
| Tracker blocking per app | Rethink. Needs an always-on VPN |
| Thermal HAL trip point fix | zrDroid `67d5b04`; also raise the 8953 skin limit from 40 to 50 °C |
| Fewer wakeups in sleep | imren0x `5c0cb7d7` (smp2p), `79a92703` (Wi-Fi). After the standby test, one per build |
| GPS assistance | A-GLONASS, LPP 3 in `gps.conf` |
| Vibration strength, battery capacity 4000 mAh, KCAL colors | Small, optional |
| LTE only | Calls may fail without VoLTE, possibly emergency calls |

Rejected: 3 A charging, stronger touch boost, PASR libraries, swap file on `/data`, Dolby, MAC randomization (Wi-Fi did not connect with it), 1000 Hz timer, hardened_malloc.

## Mi Remote

Version 5.7.2G from the official MIUI package for vince was read, not run. It uses the normal Android IR interface, so nothing in it is specific to this phone; that part is the IR driver, which the ROM already has unchanged. Remote codes come from Xiaomi's server. It should install unmodified. IR Blaster stays the default: offline, with many Turkish TV brands, but almost no air conditioners. Mi Remote is to be tried for those. The APK stays on the owner's computer.
