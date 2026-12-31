# vince13: security fixes, second round

`vince10` plus patches 0069-0107. It does not contain the `vince11` or `vince12` change. Tested on the phone on 30 December 2026: starts, Wi-Fi off and on 10 of 10, hotspot, 23 apps, no crash. USB devices, VPN and a night of standby are not tested.

## What was read, up to 30 December 2026

- CIP 4.19 `cip137..cip138`, 1279 commits. The kernel README used to say that this range has nothing for this phone. That was wrong and is corrected.
- The stable trees 5.10, 5.15, 6.1, 6.6, 6.12, 6.18 and 7.4, for bugs that 4.19 has too. About 1300 fixes touch files that this kernel compiles. They were sorted by title, and the possible ones were read in full.
- The Android and Qualcomm security bulletins of September to December 2026.

A fix was taken only if an app, the network or a USB device can reach the bug with this config.

## What changed

| Patches | Bug | Reached by |
|---|---|---|
| 0069-0074 | Freed memory or crash in file watches, lock queue, async I/O and pipes | App |
| 0075, 0090, 0091 | IPv6 header offset cut short; UDP and TCP mix up IPv4 and IPv6 data | Network |
| 0076, 0078, 0100-0103 | Freed memory when routes or IPv6 addresses change | Network, app |
| 0077 | Freed memory when a VPN tunnel is closed | VPN app |
| 0079, 0092 | Freed memory when a game controller is unplugged or fails to start | USB device |
| 0080, 0081 | Freed memory in MIDI input; short mixer data from a USB sound card | USB device |
| 0082-0085 | Freed memory and an endless loop in USB MIDI and USB tethering (NCM) | Connected computer |
| 0086, 0104, 0105 | Division by zero and bad index in two old USB card readers | USB device |
| 0087, 0088 | Reads outside the packet in two USB network adapters | USB device |
| 0089, 0094-0099 | Damaged ext4 or f2fs file system is trusted too much; freed memory in f2fs | SD card or USB stick |
| 0093 | Freed memory while a folder in shared storage is listed | App |
| 0106 | CVE-2026-80004: a child process could map the GPU memory of its parent | App |
| 0107 | CVE-2026-65073: freed memory in the Wi-Fi driver when changing to another access point fails | Wi-Fi access point |

Bluetooth devices do not reach any of these: Bluetooth on this phone does not run through the kernel's Bluetooth stack.

0090-0103, 0106 and 0107 did not fit 4.19 as they were and were adapted by hand. Each patch says what is different.

## Risk

Medium, because of the number of patches. Each one is small: together about 390 lines added and 100 removed.

- 0095 and 0096 check f2fs when it is mounted, also for `/data` if it is f2fs. The limits are the same as in the newer stable kernels, and every layout that `mkfs.f2fs` makes passes. If a check were too strict, `/data` would not mount and the phone would not finish starting. The check itself writes nothing. Go back to `vince10` from recovery and do not wipe.
- 0100-0103 change locking for IPv6 addresses. A mistake would show as a hang or a kernel warning when Wi-Fi connects or disconnects.
- 0106 refuses GPU memory mapping in a process that did not open the GPU itself. Normal apps open it themselves.
- 0107 is the furthest from its original, because Qualcomm published it for a newer Wi-Fi driver. It only clears a pointer to memory that is freed anyway.

## How to check on the phone

There is no gain to measure. The point is that nothing breaks.

1. `adb shell uname -r` shows `perf-vince13`. The phone starts, `/data` is there, SELinux is enforcing.
2. Wi-Fi off and on ten times, once with the screen off. Walk between two access points with the same name, if there are any. Switch between Wi-Fi and mobile data. Open an IPv6 site.
3. Hotspot, a VPN app on and off, USB tethering and file transfer.
4. USB stick or SD card, USB sound card and game controller, each unplugged while in use.
5. Camera, video, a game, and a browser with several tabs, for the GPU change.
6. After a day: `adb shell dmesg | grep -iE "BUG|WARNING|refcount|use-after-free|rcu.*stall"` shows nothing that `vince10` does not show.
7. Standby drain over one night, same conditions as before. It should not differ from `vince10`.

To go back, flash `vince10`.

## Looked at and left out

### Qualcomm and Android bulletins

| Entry | Reason |
|---|---|
| GPU: CVE-2026-25291, 25301, 57545, 57548, 57549, 65072, 80002 | Hardware scheduler, Adreno 8xx, automotive driver, new page hooks and speculative page faults: not in this kernel |
| DSP: CVE-2026-57537, 57554 | Memory dump code and asynchronous calls that this driver does not have |
| IPA: CVE-2026-80013, 80015 | 80013: IPA v3 counts table entries in 16 bits. IPA v2 on this phone counts in 32 bits and checks against the table size. 80015: device tree of newer chips |
| Camera: CVE-2026-25263, 25269, 25270, 25272, 25273, 66120 | Newer camera driver (`cam_ope`, `cam_cre`, `cam_utils`), not in this kernel |
| Wi-Fi: CVE-2026-66123, 66124, 66130 | Broken Wi-Fi 6 to 8 information elements. The driver here does not read them |
| Video: CVE-2026-80000 | Newer video driver with another message format |
| Android: CVE-2026-58829 FUSE, 58825 DMA buffers | FUSE: `mmap_region()` in 4.19 drops the right file itself; the fix would add a bug here. DMA buffers: the accounting code is not there |
| Android: NFC, pKVM, TIPC, TLS, HID, f2fs compression, binder reports | Off, or not in this kernel |
| Firmware, TrustZone, boot loader, closed-source libraries, display library | Not part of the kernel |

The bulletins have no entry for the audio driver or ION.


### Linux

| Fixes | Reason |
|---|---|
| Bluetooth, about 60, among them CVE-2026-53256 and CVE-2026-89774 | The kernel has no driver for a Bluetooth controller here |
| SCTP (this was wrong, it was on until `vince18`), NFC, TIPC, TLS, KVM, KSM, huge pages, HID Logitech and PlayStation, f2fs compression | Off, or apps cannot open it |
| CVE-2026-43499, CVE-2026-43284, binder `7559d1b93` | Already in the tree |
| `482702467` signal lockup, CVE-2026-64560 timers at exec, `76c8e15be` TCP abort, `bb1b7988b` multitouch timer, CVE-2026-80604 HID empty report, `9f8cfb578` USB audio stop | 4.19 is written differently and does not have the bug |
| CVE-2026-46242 epoll | A lock covers it here except for two instructions that cannot be interrupted. No published fix fits this code |
| `41137e621`, `676547609`, `f04e8eae2` USB | Only for USB 3, only a change of order, or for a function that is missing here |
| `adf5fb3f1` xhci bounce buffers | Wrong data, not a security bug. Candidate for later |
| `ab97c72eb`, `13b2829b9` FUSE | Need a hostile file system service; on Android that is a system app |
| Netlink, IPsec, PPP, BPF, packet sockets, traffic control, userfaultfd, keys, perf | Closed to apps on Android |
| tun multiqueue, IPv6 multicast rework, netconf, TCP urgent data, IRC helper | Needs a setup that Android does not use, preparation only, or not a security bug |
| Most ALSA core fixes | Apps cannot open the sound devices |
