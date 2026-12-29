# Status, 29 December 2026

## On the phone

LineageOS 23.2 (19 August 2026) with everything in this repo, Vince 2.1 as a system app, and kernel `perf-vince5` from branch `claude/cloud-kernel` (not merged yet). `rom/build.sh` was run with the same files; that zip was never flashed.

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

Standby drain with `vince5` unplugged (since `vince4` it uses a sleep level that was never used before; if the phone does not wake, go back to `vince3`), USB tethering and file transfer, SIM call and recording, SMS code, headset microphone in a WhatsApp call, app lock with a real PIN, three-finger swipe with real fingers, IR on a TV, fingerprint, GPS.

## Branches from the cloud session, not merged

| Branch | |
|---|---|
| `claude/cloud-ci` | Workflows for the app and the dialer, green |
| `claude/cloud-kernel` | `vince5`, runs on the phone |
| `claude/cloud-kernel-smp2p`, `claude/cloud-kernel-wifi` | `vince6` and `vince7`: vince5 plus one sleep change each. Built, not flashed. Measure one at a time against vince5 |
| `claude/cloud-rom-source` | Patches and steps for a build from source, not built |
| `claude/cloud-review` | Code review. Findings 1 to 5 and 10 and most of the wording are fixed in Vince 2.1. Open: 6 to 9, 11 to 13 (dialer), 14, 15 |

## Open risk

The ROM is signed with public keys. Vince reports an app that uses them but cannot stop it. The fix is to sign the ROM with our own keys, either by re-signing the images or by a build from source. The owner decides.

Rejected by the owner: automatic restart, compacting background apps, thermal HAL change, Rethink, LTE only.

Rejected for other reasons: battery capacity patch (does not apply), KCAL (weakens a kernel protection), 3 A charging, stronger touch boost, PASR libraries, swap file on `/data`, Dolby, MAC randomization (Wi-Fi did not connect with it), 1000 Hz timer, hardened_malloc.

## Mi Remote

Version 5.7.2G from the official MIUI package for vince was read, not run. It uses the normal Android IR interface, so nothing in it is specific to this phone; that part is the IR driver, which the ROM already has unchanged. Remote codes come from Xiaomi's server. Play Protect blocked the install on 29 December as an app that collects tracking data, and this was not bypassed. IR Blaster stays the default: offline, with many Turkish TV brands, but almost no air conditioners. The APK stays on the owner's computer.
