# Kernel

Linux 4.19 for vince: [imren0x/msm-4.19](https://github.com/imren0x/msm-4.19) at `dd9b202f7`, which matches the ROM, plus the patches here. The config is read from the ROM's own `boot.img`; `vince.config` changes the name and turns on the hardening below.

| Patches | |
|---|---|
| 0001 | No swap readahead: swap is zram only |
| 0002 | Reject the ROM's extreme reclaim and writeback values |
| 0003, 0004 | GPU load was counted too high |
| 0005, 0006 | Display: null pointer crash; no reboot on a display timeout |
| 0007 | USB file transfer stuck on "loading" |
| 0008 | Camera buffer cache syncs that were refused |
| 0009-0026 | Security fixes: binder, USB, FUSE, IPv4, IPv6, Wi-Fi scan |
| 0027 | RPM interrupt was missing, so the deepest sleep level was always refused |
| 0028-0039 | Security fixes: IPsec, input devices, USB audio and MIDI, USB tethering |
| 0040 | FIFOs and files of other users in shared folders are protected by default |
| 0041 | Wi-Fi did not reconnect while the screen was off: background scan results were read 4 bytes too late |
| 0042 | CVE-2026-143204: any app could become root through a freed network socket. Ported by hand |
| 0043-0067 | Security and stability fixes: timers, futex, TCP, IPv6, connection tracking, HID, USB audio, sound controls, memory |
| 0068 | Double tap to wake could not be turned off |
| 0069-0107 | Security fixes, second round: async I/O, UDP, IPv6, VPN tunnel, USB gadget, USB storage and network adapters, HID, ext4, f2fs, FUSE, GPU and Wi-Fi driver. See [the note](../notes/kernel-vince13.md) |
| 0108 | Wi-Fi did not connect with a random MAC address: the firmware kept the old one. See [the note](../notes/mac-randomization.md) |
| 0109 | Memory corruption and reboots: BPF buffers that user space maps were accounted, which breaks the use count of the page |
| 0110 | An attached USB cable stayed dead after USB data was turned off and on |
| 0111 | More time for the video hardware when several videos run at once |
| 0112 | With the screen off, Wi-Fi sometimes needed 31 seconds instead of 7 to connect: the first scan missed the network and the next one came 20 seconds later |
| 0113 | Completes 0042: a socket in its closing state could still get around the check |
| 0114-0137 | Security and stability fixes, third round: TCP, IPv6, memory, signals, USB storage, serial, network and sound devices, Magic Mouse, ext4 write errors. See [the note](../notes/kernel-vince17.md) |
| 0138-0180 | Security fixes, fourth round: exFAT, USB gadget, shared storage, DSP, sound, video, crypto, camera, infrared, touch and fingerprint drivers, three mistakes in our own patches, and the unfinished `clone3` call off. See [the note](../notes/kernel-vince19.md) |
| 0181-0185 | Checks on values from the camera service and from the sound processor. See [the note](../notes/kernel-vince20.md) |
| 0186 | The processor often got a slower memory than it had asked for. See [the note](../notes/kernel-vince21.md) |
| 0187 | Camera scratch buffers stay inside their range |
| 0188-0189 | The camera's shared buffers and the focus position. See [the note](../notes/kernel-vince22.md) |

`vince8` also turns on the shadow call stack (return addresses are kept apart from the normal stack) and stops merging slab caches. Against `vince5` on the phone, system calls and starting programs took 1 to 5 % longer.

0003-0008 and 0027 come from a later branch of the same kernel, 0009-0026, 0028-0039 and 0043-0067 from [CIP 4.19](https://git.kernel.org/pub/scm/linux/kernel/git/cip/linux-cip.git) `cip135..cip137`. Authors are kept. That range has 1605 commits; only bugs that an app or the network can reach were taken.

0069-0105 come from `cip137..cip138` (1279 commits) and from the newer stable trees up to 7.4, 0106 and 0107 from Qualcomm, 0113-0137 from CIP 4.19 `cip135..cip138` and the stable trees up to 7.4. 0186 and 0187 come from [a Motorola kernel](https://github.com/SHANDZIN/kernel_motorola_msm8953) for the same chip. 0138-0185 come from CIP 4.19, the stable trees and Qualcomm, or are our own; the note names the source of each. Fixes that needed changes for 4.19 say so at the end of their message.

Looked at and left out, because this kernel cannot hit the bug (the second round is in [the note](../notes/kernel-vince13.md#looked-at-and-left-out)):

| Upstream commit | Reason |
|---|---|
| `447c9303942c` tun: bound receive headroom | Needs an oversized request from Open vSwitch or packets from vhost; both are off |
| `a13cdb19fcb2` HID: read past `field->usage` | Only the PicoLCD driver passes a bad offset, and it is off |
| `3137b243c939` FunctionFS: initialize `reset_work` | Fixes a `cancel_work_sync()` call that this tree does not have; the work is already initialized before each use |
| kgsl: ioctl data size check | The check can never fire: all sizes are fixed in the source and at most 32 bytes, the buffer has 128 |

## Hardening

| Option | Cost |
|---|---|
| `SLAB_FREELIST_RANDOM`, `SLAB_FREELIST_HARDENED` | A few instructions per allocation. They change a kernel structure, which is safe here: every driver this phone uses is built in |
| `LDISC_AUTOLOAD=n` | None. Bluetooth does not use a line discipline on this phone |
| `MODULE_SIG_FORCE` | None. Every driver is built in; the key is thrown away after the build |
| `SECURITY_SELINUX_DEVELOP=n` | SELinux cannot be set to permissive, not even to look for errors |
| SCTP, L2TP version 3, PPPoE, old USB card readers and cables, unused test and touch drivers off | Such old USB devices do not work |

The last three are new in `vince18`, see [the note](../notes/kernel-vince18.md). `vince19` also leaves out chargers, LEDs and vibrators of other phones.

The ROM already has `INIT_ON_ALLOC`, zeroed stack variables, `HARDENED_USERCOPY`, `STATIC_USERMODEHELPER`, `REFCOUNT_FULL`, `VMAP_STACK`, `DEBUG_LIST` and strong stack protection. Available but left off:

| Option | Reason |
|---|---|
| `SECURITY_DMESG_RESTRICT` | Without root, `adb shell dmesg` would stop working. The same can be set as a sysctl |
| `BPF_UNPRIV_DEFAULT_OFF` | On 4.19 it blocks every BPF call without `CAP_SYS_ADMIN`; Android's network services make such calls |
| `HARDENED_USERCOPY_FALLBACK=n` | A vendor driver that breaks the rule would crash the phone instead of logging a warning |
| `INIT_ON_FREE_DEFAULT_ON` | Clears memory a second time, a few percent slower |
| `SCHED_STACK_END_CHECK` | `VMAP_STACK` already catches this |

## Build

On GitHub, run the `kernel` workflow. On Linux or WSL2, with about 15 GB free:

```
sudo apt install lld llvm flex bison bc make libssl-dev libelf-dev python3 patch cpio
git init msm-4.19 && git -C msm-4.19 fetch --depth 1 https://github.com/imren0x/msm-4.19 dd9b202f76c4ab65193125bcb330267e4a70ef11
git clone --depth 1 https://github.com/LineageOS/android_system_tools_mkbootimg mkbootimg
kernel/build.sh --source msm-4.19 --rom-boot boot.img --mkbootimg mkbootimg
```

`rom-build.sh` builds the kernel once more the way a full ROM build does and compares the settings; the workflow runs it with `rom_build`.

Use Android's clang `r563880c`. A build with Ubuntu's clang 18 did not boot.

## Flash

From OrangeFox. Recovery has its own partition, so a kernel that does not boot can be replaced from there.

```
adb push boot-vince.img /tmp/
adb shell "dd if=/tmp/boot-vince.img of=/dev/block/by-name/boot bs=1M conv=notrunc; sync"
adb shell "dd if=/dev/block/by-name/misc bs=2048 count=1 | tr -d '\0'"
```

Reboot only when the last command prints nothing. If it prints `boot-recovery`, wait a few seconds and run it again, or the phone returns to recovery without trying the kernel.

To go back, write the ROM's own `boot.img` the same way.

GPL-2.0, see [COPYING](COPYING).
