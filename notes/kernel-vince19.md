# vince19: security fixes, fourth round

`vince18` plus patches 0138-0180, and 11 drivers off. Built with clang r563880c. On the phone since 1 January 2027; what was tested is in [STATUS](STATUS.md). Only the boot image changes.

The ones to have:

- 0163: a crafted exFAT stick or card could write outside a buffer when a file is opened. Our exFAT driver is not part of Linux 4.19, so earlier rounds, which read fixes for 4.19, did not see it.
- 0147: a computer or charger on the USB cable could overwrite kernel memory through the Android accessory protocol.
- 0151: an app that can open the DSP device could write outside a kernel buffer.
- 0173: a program that can open the infrared device could write outside a kernel buffer.
- 0179: a program that can open the camera device could make the kernel free any address.

There is no risky change as in `vince18`. The widest one is 0151, which every call to the DSP passes.

## What was read, on 31 December 2026 and 1 January 2027

- CIP 4.19 `cip135..cip138`, 2883 commits, compared line by line with our source. 223 had lines that we do not have, in files that we build. Each was checked for how it can be reached.
- Android common 5.4, and the titles in 5.10, for binder, ashmem, FUSE, quota and the incremental file system.
- exFAT: 5.10 and 6.12 stable until December 2026. WireGuard: 6.12.
- Qualcomm drivers: LineageOS sm8250, sdm660 and msm-4.9, and the fixes that Qualcomm's bulletins link to. The bulletins of November 2023 to January 2024 did not open.
- Our own patches 0001-0137, once more.
- LineageOS sdm632 (msm-4.9), 403 commits that look like fixes, and the Wi-Fi driver and kernel 4.19 of LineageOS msm8937. Only 0176 was missing.
- Code without an upstream to compare with, read by hand: the USB gadget functions and sdcardfs, the infrared, touch, fingerprint, LED and vibrator drivers of vince, and its camera drivers in `techpack/camera-legacy`. Vince starts that older camera code, not `camera_v2`.
- Patches 0138-0172, once more. No mistake found.

## What changed

### Found while testing

| Patch | Source | Bug | Reached by | Risk |
|---|---|---|---|---|
| 0172 | own | The base kernel has half of the newer `clone3` system call: it never read its arguments. A program that asked for a thread got a separate process, without an error. The call is off now and returns "not available", as in plain 4.19 | Programs that use `clone3`, such as Linux programs with a new glibc in a terminal app. Android's own C library uses `clone` | Low |

### Mistakes in our own patches

| Patch | Corrects | Mistake | Reached by | Risk |
|---|---|---|---|---|
| 0138 | 0016 | An IPv6 multicast report could sleep while holding a lock, and hang the phone when memory is low. CIP has the same line | Network | Low |
| 0140 | 0094 | f2fs counted writes by the wrong page | Nobody here, `/data` is ext4 | None |
| 0141 | 0082 | USB MIDI cleared a work item that was never set up. Only a warning | USB function change | Low |

### USB

| Patch | Source | Bug | Reached by | Risk |
|---|---|---|---|---|
| 0139 | own | Length check of USB tethering could wrap around: reads past the packet, or an endless loop | Computer on the cable, while tethering | Low |
| 0145 | `a29496745aa3` | A short answer of a USB hub was taken as valid | USB device | Low |
| 0146 | `d5559f43d76b` | USB could block for good after a storage error | USB stick | Low |
| 0147 | own | The host registers an input device with reports of up to 8192 bytes; the buffer has 4096 | Computer or charger on the cable | Low. An accessory with reports over 4096 bytes is refused |
| 0160 | `b70dc75e85ba` | Webcam mode sent up to 4 bytes of kernel memory | Computer on the cable | Low |

### Files and memory

| Patch | Source | Bug | Reached by | Risk |
|---|---|---|---|---|
| 0142 | `61d58591aa01` | Freed memory when a program with several threads crashes | App | Low |
| 0143 | `9b0cb770f5d7` | Freed memory in the loop driver, which Android uses for its APEX modules | System | Low |
| 0144 | `18e66ae67673` | `/proc/PID/net` accepted a change of its mode | App | Low |
| 0148 | own, after `bcf0d9d4b769` and `74dd7c97ea2a` | sdcardfs: deleting or renaming a file while it is moved through another path stopped the kernel | App with access to shared storage | Low |
| 0162 | `3f5f8ee9917c` | exFAT: name entry read after it was released | USB stick, card | Low |
| 0163 | `3a1230e7b043` | exFAT: position in the name had no limit | Crafted stick or card | Low |
| 0164-0168 | `fee873761bd9`, `b0522303f672`, `a5324b3a488d`, `9da33619e0ca`, `99f9a97dce39` | exFAT: endless loops with a damaged file table | Damaged or crafted stick or card | Low |
| 0169 | `89fc548767a2` | exFAT: possible deadlock when memory is low, with long file names | Normal use | Low |
| 0170 | `184fa506e392`, `82ebecdc74ff`, `02dffe9ab092` | exFAT: bad start or size of a file was accepted | Damaged or crafted stick or card | Low. By hand, our driver knows one size only |
| 0171 | `cb9dbf8a4e34` | exFAT: wrong count of used space after a failed write. 0168 relies on this count | Normal use | Low |

### Qualcomm drivers

None of these can be reached from the network. Whether an app may open the DSP device on this ROM depends on its SELinux policy, which was not checked.

| Patch | Source | Bug | Reached by | Risk |
|---|---|---|---|---|
| 0149 | `1f0408fc9dc4`, CVE-2024-23379 | DSP: two threads free the same memory | App or service | Low |
| 0150 | `c843669fcb27`, CVE-2024-45553 | DSP: memory used after it was freed | App or service | Low |
| 0151 | `8306eff95a3f` | DSP: overlapping buffers of two kinds were treated as one, write outside the buffer | App or service | Low to medium |
| 0152 | `ad57f112ad8e`, CVE-2023-33068 | Sound: stack overflow with bad calibration data | Sound service | Low |
| 0153 | `2b9dd66074f1`, CVE-2023-33067 | Sound: third entry written to a list of two | Sound service | Low |
| 0154 | `0fd04bae821f`, CVE-2025-27030 | Sound: value used before its check | Sound service | Low |
| 0155 | `4240e3ee8ade`, CVE-2025-47320 | Sound: no limit on the number of channels | Sound service | Low |
| 0156, 0157 | `35af7613b908`, `a1ed879961da`, CVE-2023-43528, CVE-2023-33064 | Sound: short messages from the DSP read past their end | DSP firmware | Low |
| 0158 | `8c0d7cffabc9`, CVE-2023-33069 | Sound: no limit on call calibration data | Sound service | Low |
| 0159 | `6336304b4e59`, CVE-2025-47333 | Crypto driver: memory used after it was freed | System service | Low |
| 0161 | `b40226001a53`, CVE-2025-27061 | Video: the firmware chose the size of a write | Video firmware after a crash | Low. By hand, other driver |

0151, 0153 and 0157 differ from the original on purpose; the end of each patch says how and why.

### Drivers of this phone

Found by reading, except 0176. The camera errors need access to the camera devices, which normally only the camera service has. That the SELinux policy of this ROM keeps apps away from the devices below was not checked.

| Patch | Source | Bug | Reached by | Risk |
|---|---|---|---|---|
| 0173 | own | Infrared: a message longer than the buffer was copied anyway | Programs that may open `/dev/peel_ir` (mode 0666) | Low |
| 0174 | own | NT36xxx touch: stack overflow through a length byte | Programs that may open `/proc/NVTflash` (mode 0444), on phones with this touch chip | Low |
| 0175 | own | Fingerprint: read past the end of messages, stack content sent along | Fingerprint service | Low |
| 0176 | `989c76bba` | Diag: short command read past its end | Diagnostic service | Low |
| 0177 | own | Camera focus: read up to 128 KB behind a table | Camera service | Low |
| 0178 | own | Camera image processor: a lock released twice, kernel address given to the caller | Camera service | Low |
| 0179 | own | Camera sensor: the address given by the caller was later freed. Reading a sensor register stopped the kernel | Camera service | Low. By hand, touches how a stream stops |
| 0180 | own, after `msm_flash.c` | Front flash: an address from the caller was used without a check | Camera service | Low |

### Drivers off

Chargers, fuel gauges, LEDs and vibrators of other phones: `LEDS_QPNP_FLASH_V2`, `LEDS_QPNP_VIBRATOR`, `LEDS_QPNP_VIBRATOR_LDO`, `LEDS_QTI_TRI_LED`, `QPNP_LINEAR_CHARGER`, `QPNP_QG`, `QPNP_SMB5`, `QPNP_VM_BMS`, `SMB1351_USB_CHARGER`, `SMB1355_SLAVE_CHARGER`, `SMB1360_CHARGER_FG`.

The device tree of vince names none of them, and no other driver uses their functions. It does name `QPNP_SMBCHARGER`, `QPNP_FG`, `LEDS_QPNP`, `LEDS_QPNP_FLASH`, `LEDS_QPNP_HAPTICS` and `LEDS_QPNP_WLED`, which stay. This makes the kernel smaller; no gain in speed or battery is expected.

Unused USB, touch and display drivers stay on. Vince has several touch variants, and a mistake there costs more than it brings.

## For the next build: `HARDENED_USERCOPY_FALLBACK=n`

Not turned on. Today the kernel only warns when a driver copies data between an app and a part of kernel memory that is not marked for it. With this option off it stops that program with a kernel error, and in an interrupt or a system service that can mean a reboot.

Check first, on the phone:

1. Restart, then run `adb shell dmesg | grep -iE "usercopy whitelist|Kernel memory (exposure|overwrite)"`. The line to look for is `Bad or missing usercopy whitelist? Kernel memory exposure attempt detected from SLUB object ...` or the same with `overwrite`. The name in quotes says which memory it is.
2. The kernel prints this only once per start. So repeat with a new restart before each of these: camera photo and video, video playback, a call, sound recording, Wi-Fi and hotspot, a VPN app, USB file transfer, a USB stick, tethering, fingerprint, a game.
3. Run the search soon after each, because the log is overwritten.

If nothing appears in any of them, the option can be the one risky change of the next kernel. If a line appears, that driver must be fixed first.

The GPU, ashmem, sdcardfs, exFAT, NTFS and IPA drivers were read for such copies and none was found. That does not replace the test.

## What was built

[Workflow run 53086320729](https://github.com/bugragungoz/VinceOS/actions/runs/53086320729), commit `ba162b4`. Later commits on the branch change text only. Artifact `boot-vince`, kept until 31 January 2027.

SHA-256 of `boot-vince.img`: `2ab4f214a2746966ea05cef466a908fe2d18afb769190962e66b75271c63d0ff`

All patches apply without fuzz. No errors, and the same 26 compiler warnings as `vince18`.

### Tested in a virtual machine

This is not the phone. The same source was built for a generic 64-bit ARM machine with a memory checker (KASAN), and started in QEMU. It covers only the three parts below, not the Qualcomm drivers, USB or the drivers that are off. It ran before 0173-0180 were added; those are drivers of this phone, which the virtual machine does not have.

| Test | Without the patches | With them |
|---|---|---|
| Opening a file with a crafted name on a crafted exFAT disk (0163) | Access outside the buffer, reported by KASAN | Refused |
| Folder that points to itself on that disk (0164-0168) | Hangs | Refused |
| Normal exFAT use: 12 MB file, 600 long names, rename, delete, full disk, mount again | Not run | No error, free space the same before and after |
| sdcardfs: a file moved below while it is deleted or renamed above, 30 seconds (0148) | Kernel stops, `BUG at fs/namei.c` | Several thousand rounds, no error |
| Threads of a program that uses `clone3` (0172) | Do not share memory | Share memory |

## How to test

1. Write `boot-vince.img` as in the [kernel README](../kernel/README.md#flash). `adb shell uname -r` shows `perf-vince19`, `adb shell getenforce` shows `Enforcing`.
2. Charging, battery level, flash light, notification LED, vibration, screen brightness. This checks the drivers that are off.
3. Sound: music with the screen on and off, a voice recording, a video with sound, a call with speaker and headset. This checks 0152 to 0158.
4. Camera: photo, video, autofocus near and far, rear and front camera, front flash, switch between them ten times, close and open the app. Video playback. This checks 0149 to 0151, 0161 and 0177 to 0180.
5. An exFAT stick or card: copy a file of 1 GB or more to it and back, compare `sha256sum`, rename and delete files, make a folder with many files and long names, unplug it after ejecting. This checks 0162 to 0171. Use a stick without important data.
6. Shared storage: take, move and delete photos, download a file, connect to a computer and copy files over USB.
7. USB tethering, a USB hub with a stick, Wi-Fi off and on, hotspot, an IPv6 site.
8. Infrared remote app, touch screen after the screen was off, fingerprint: add one and unlock. This checks 0173 to 0175.
9. After a day: `adb shell dmesg | grep -iE "BUG|WARNING|refcount|rcu.*stall|insufficient payload|payload size of|exFAT-fs"` shows nothing that `vince18` does not show. A line with `payload` means that 0156 or 0157 is too strict for this DSP.

## Going back

Write the `vince18` boot image the same way. Nothing on disk changes, so no wipe.

If only one thing is broken, leave out its patches and build again: 0152-0158 for sound, 0149-0151 for the DSP (then also camera), 0162-0171 for exFAT, 0177-0180 for the camera. If charging or a light is broken, remove the last 11 lines of `kernel/vince.config`.

## Looked at and left out

| What | Reason |
|---|---|
| USB serial, packet sockets, BPF, userfaultfd, keys, KSM, Bluetooth core | Not built, or closed to apps and the network |
| Mount, namespace, tracing, SELinux policy and ring buffer fixes | Only root can reach them, and there is no root |
| WireGuard and named quota fixes | Only system services with network rights can set them up, and the bugs need an error or wrong settings |
| exFAT: endless read with an empty table of capital letters, small leaks at a failed mount | Only slow or a few KB, no memory error |
| Data loss fix for USB functions in user space (`8982ad9f8`) | Does not apply cleanly |
| GPU ioctl size check | Can never fire, see the [README](../kernel/README.md) |
| Sound: voice trigger `2972cd2757`, `312431e92d`, `7bcfd105c1`, `b94208325a`, AFE `091eeea7e9`, speaker protection `3fbcf75d76` | Need bad DSP firmware or the voice trigger. Candidates for a later round |
| Video `cc9f3cc503` | Needs bad firmware and a larger change |
| Display | Only chosen commits were read, not the whole difference |
| Goodix GT9xx and FocalTech touch | Built, but off in the device tree of vince |
| `/dev/tas2557`: a write of 0 bytes, a small leak | Only root can open it |
| Camera: face detection leak `b592637f6c` | Vince has no such device |
| Camera focus: a step size of 0 can loop very long | Only a hang, caused by the camera service itself |
| `NTFS_FS` | Stays on, owner's decision |
