# Kernel

Linux 4.19 for vince: [imren0x/msm-4.19](https://github.com/imren0x/msm-4.19) at `dd9b202f7`, which matches the ROM, plus the patches here. The config is read from the ROM's own `boot.img`; only the kernel name changes.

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

0003-0008 and 0027 come from a later branch of the same kernel, 0009-0026 and 0028-0039 from [CIP 4.19](https://git.kernel.org/pub/scm/linux/kernel/git/cip/linux-cip.git) `cip135..cip137`. Authors are kept. That range has 1605 commits; only bugs that an app or the network can reach were taken.

Looked at and left out, because this kernel cannot hit the bug:

| Upstream commit | Reason |
|---|---|
| `447c9303942c` tun: bound receive headroom | Needs an oversized request from Open vSwitch or packets from vhost; both are off |
| `a13cdb19fcb2` HID: read past `field->usage` | Only the PicoLCD driver passes a bad offset, and it is off |
| `3137b243c939` FunctionFS: initialize `reset_work` | Fixes a `cancel_work_sync()` call that this tree does not have; the work is already initialized before each use |
| kgsl: ioctl data size check | The check can never fire: all sizes are fixed in the source and at most 32 bytes, the buffer has 128 |

## Build

On GitHub, run the `kernel` workflow. On Linux or WSL2, with about 15 GB free:

```
sudo apt install lld llvm flex bison bc make libssl-dev libelf-dev python3 patch
git init msm-4.19 && git -C msm-4.19 fetch --depth 1 https://github.com/imren0x/msm-4.19 dd9b202f76c4ab65193125bcb330267e4a70ef11
git clone --depth 1 https://github.com/LineageOS/android_system_tools_mkbootimg mkbootimg
kernel/build.sh --source msm-4.19 --rom-boot boot.img --mkbootimg mkbootimg
```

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
