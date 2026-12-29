# Status, 29 December 2026

## On the phone

LineageOS 23.2 (19 August 2026) with everything in this repo, Vince 2.1 as a system app, kernel `perf-vince8` from branch `claude/kernel-hardening` (not merged yet) and WebView 159. `rom/build.sh` was run with the same files; that zip was never flashed.

Checked on 29 December: boot, SELinux enforcing, encryption, Wi-Fi, Bluetooth on/off, camera, Garanti sign-in form, WhatsApp start screen, no crashes.

| New in Vince 2.1 | Tested on the phone |
|---|---|
| Security page | The switches for camera, microphone, USB, notification text and old computers change the real setting. USB, notification text, old computers and the new-app warning were left on |
| Warning about a new risky app | Yes, with a test app that reads SMS |
| Permission manager | Yes. "Empty data" returns no calendar rows, a silent microphone and no camera picture while the app still sees "allowed", and it survives a restart. Location not verified |
| Vibration strength | The setting is applied without an error, the difference was not felt by anyone yet |
| Idle Wi-Fi and Bluetooth off, Hail | Not tested |

Shizuku has to run for these. The empty-data setting uses `cmd appops set --uid PKG OP ignore`; without `--uid` Android 16 ignores it. A change made a second before a restart can be lost.

## Waiting for the owner, at home, last

Standby drain with `vince8` unplugged (since `vince4` it uses a sleep level that was never used before; if the phone does not wake, go back to `vince3`), USB tethering and file transfer, SIM call and recording, SMS code, headset microphone in a WhatsApp call, app lock with a real PIN, three-finger swipe with real fingers, IR on a TV, fingerprint, GPS.

## Branches from the cloud session, not merged

| Branch | |
|---|---|
| `claude/cloud-ci` | Workflows for the app and the dialer, green |
| `claude/cloud-kernel` | `vince5`, the step before `vince8` |
| `claude/kernel-hardening` | `vince8`: vince5 plus shadow call stack and unmerged slab caches. Runs on the phone |
| `claude/cloud-kernel-smp2p`, `claude/cloud-kernel-wifi` | `vince6` and `vince7`: vince5 plus one sleep change each. Built, not flashed. They lack the `vince8` hardening. Measure one at a time against vince5 |
| `claude/cloud-rom-source` | Patches and steps for a build from source, not built |
| `claude/cloud-review` | Code review. Findings 1 to 5 and 10 and most of the wording are fixed in Vince 2.1. Open: 6 to 9, 11 to 13 (dialer), 14, 15 |

## WebView and app speed

- The ROM came with WebView 151. On 29 December it was replaced with 159.0.8154.80 from the [LineageOS repository](https://github.com/LineageOS/android_external_chromium-webview_prebuilt_arm64) (hash checked against its LFS pointer, signed with our `releasekey`), in `/product`. **It does not update by itself.** Look there about once a month; an update installs with `adb install -r` after signing. `rom/build.sh` still ships 151.
- Apps without a usage profile were never compiled. `cmd package compile -m speed -f PKG` was run for eight of them. Median cold start of five: Telegram 1893 to 1453 ms, Dialer 619 to 558 ms, the others within the noise.
- System settings for kernel pointers, links, sysrq and perf were read and are already strict.

Testing with `monkey`, even to start one app, turns auto-rotate back on. Use `am start`.

## Signing keys

The base ROM is signed with public keys, and so was its OTA certificate. On 29 December the phone was moved to our own keys: 227 files, that is 187 apps, 35 APEX modules with 26 apps inside them, two `mac_permissions.xml`, `otacerts.zip`, and `ro.build.version.incremental` in two `build.prop` files. No data was lost and nothing crashed in two restarts.

Tested on the phone with apps signed with the public platform key: system permissions are not granted, joining `android.uid.system` is refused, and replacing Settings is refused.

- Not re-signed: `com.android.apex.cts.shim`, because Android checks its hash. Its two apps ask for no permissions.
- The keys, tools, old files and the signed ROM zip are on the owner's computer, not in this repo. The zip was never flashed.
- **`rom/build.sh` does not re-sign. Do not flash its zip on this phone.** New system files (Vince excepted) must be signed with the matching new key, and all apps of a shared user ID must change together.
- APEX images use shared blocks. After writing into one, compare every file in it.

Still weaker than a phone with a locked bootloader: nobody checks the system files at startup, so someone with the phone in hand can change them. Xiaomi no longer updates the modem and other firmware.

Play Integrity was looked into on 29 December and is closed: the security chip cannot attest, see [banking](../docs/BANKING.md).

Rejected by the owner: automatic restart, compacting background apps, thermal HAL change, Rethink, LTE only.

Rejected for other reasons: battery capacity patch (does not apply), KCAL (weakens a kernel protection), 3 A charging, stronger touch boost, PASR libraries, swap file on `/data`, Dolby, MAC randomization (Wi-Fi did not connect with it), 1000 Hz timer, hardened_malloc.

## Mi Remote

Version 5.7.2G from the official MIUI package for vince was read, not run. It uses the normal Android IR interface, so nothing in it is specific to this phone; that part is the IR driver, which the ROM already has unchanged. Remote codes come from Xiaomi's server. Play Protect blocked the install on 29 December as an app that collects tracking data, and this was not bypassed. IR Blaster stays the default: offline, with many Turkish TV brands, but almost no air conditioners. The APK stays on the owner's computer.
