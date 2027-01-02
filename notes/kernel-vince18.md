# vince18: smaller attack surface

`vince17` with another config, no new patch. Built with clang r563880c. On the phone since 1 January 2027; what was tested is in [STATUS](STATUS.md). Only the boot image changes.

The one to have: SCTP is gone. It is a network protocol that nothing on the phone uses, it reads packets from the network even when no program asked for them, and 17 fixes for it from September 2026 are missing in our source.

The one risky change: SELinux can no longer be switched to permissive.

## What was read, on 31 December 2026

The effective config of `vince17` (the config inside the ROM's `boot.img` plus `kernel/vince.config`, after `olddefconfig`) was compared with:

| Source | State | Use |
|---|---|---|
| [Mi-Thorium msm-4.19](https://github.com/Mi-Thorium/kernel_msm-4.19), `msm8937-perf` and its fragments | `b22b61aa0b3c`, October 2026 | Same kernel, sister chip |
| [LineageOS msm8937](https://github.com/LineageOS/android_kernel_xiaomi_msm8937), 4.19 | `704f6f08135c`, August 2026 | The same |
| [LineageOS msm8953](https://github.com/LineageOS/android_kernel_qcom_msm8953), 4.9 | `d01f0478f548`, December 2026 | Same chip |
| [halibw msm8953](https://github.com/halibw/kernel_msm8953_4.19), 4.19.157 | `a59ed36624ca` | Same chip |
| [neophyteprjkt vince](https://github.com/neophyteprjkt/kernel_xiaomi_vince), 4.9 | `f88283eb5d01` | Custom kernel for vince |
| [imren0x/msm-4.19](https://github.com/imren0x/msm-4.19), `mi8953/cip137` | `b0e4e58f018b`, December 2026 | Later state of our own base |
| [GrapheneOS 6.6](https://github.com/GrapheneOS/kernel_common-6.6) against [Android's own 6.6 config](https://android.googlesource.com/kernel/common/+/refs/heads/android15-6.6/arch/arm64/configs/gki_defconfig) | `1773c8c0126e` | Hardening |
| [Android 4.19 base, recommended and non-debuggable configs](https://android.googlesource.com/kernel/configs/+/refs/heads/main/s/android-4.19/), and the 4.19 `gki_defconfig` in our source | main | What Android needs |
| [Kernel Self Protection Project](https://github.com/KSPP/kspp.github.io/blob/main/Recommended_Settings.md) and [kernel-hardening-checker](https://github.com/a13xp0p0v/kernel-hardening-checker) | May and September 2026 | Hardening |

CVE and stable backports were not read again, see [vince13](kernel-vince13.md) and [vince17](kernel-vince17.md).

## What changed

| Option | Protects from | Who else does it | Cost | Risk |
|---|---|---|---|---|
| `IP_SCTP` off | Bugs in the SCTP code, reached by packets from the network. Apps cannot open such a socket | Android's base config does not ask for it. Mi-Thorium and halibw still have it on | None, smaller kernel | Low |
| `L2TP_V3` off (with `L2TP_IP`, `L2TP_ETH`) | The same for L2TP version 3 over plain IP. Android's base config asks for version 2 only, and that stays | Android does not ask for it | None | Low |
| `PPPOE` off | Packets from the same Wi-Fi reach its code. Android has no PPPoE | Android does not ask for it | None | Low |
| 11 `USB_STORAGE_*` drivers off | A USB device that pretends to be a card reader from about 2000. Two of them needed fixes before (0086, 0104, 0105). Normal USB sticks use the main driver, which stays | Android does not ask for them | None | Low. Such an old reader or disk box stops working |
| `USB_NET_NET1080`, `USB_NET_CDC_SUBSET`, `USB_NET_ZAURUS` off | The same for old PC-to-PC cables and PDAs. Normal USB network adapters stay | Android 4.19 and 6.6, neophyteprjkt | None | Low |
| `USB_EHSET_TEST_FIXTURE` off | A USB device that switches the port into electrical test mode | Android does not ask for it | None | Low |
| `INPUT_HBTP_INPUT` off | Driver for a touch system that this phone does not have; it created a device node anyway | Later state of our base, neophyteprjkt | None | Low |
| `SYSFS_SYSCALL`, `UEVENT_HELPER`, `SCSI_PROC_FS` off | Three old interfaces without a user on Android | Android 4.19 | None | Low |
| `MAGIC_SYSRQ_SERIAL` off, `MAGIC_SYSRQ_DEFAULT_ENABLE=0` | Emergency keys over the serial test points, before `init` turns them off. Android's own use of `/proc/sysrq-trigger` still works | GrapheneOS | None | Low |
| `MODULE_SIG_FORCE` on | A program with root rights loads its own kernel code | GrapheneOS, LineageOS msm8953, halibw, KSPP | Some KB | Low. Every driver is built in, so nothing should load a module |
| **`SECURITY_SELINUX_DEVELOP` off** | Many exploits end by writing one value that turns SELinux off. That value no longer exists, and neither `setenforce 0` nor `enforcing=0` works | KSPP. None of the phone kernels read here | None | **Medium: the one risky change** |

The module key is made new in every build and thrown away with the build machine. So two builds of the same source no longer have the same checksum.

`kernel/build.sh` now prints the checksum after the config difference. Otherwise the longer list pushed it out of the workflow log.

### Why the SELinux change is risky

The kernel now enforces from the moment `init` loads the policy, not from the moment `init` asks for it. Android 16's [`init`](https://android.googlesource.com/platform/system/core/+/refs/heads/android16-qpr2-release/init/selinux.cpp) first reads the state and writes it only if it differs, so it should notice nothing. Before the policy is loaded the kernel allows everything, as before. This was checked in the source only. If it is wrong, the phone returns to recovery right after the start. Recovery has its own kernel and is not affected.

It is no wall: an attacker who can write anywhere in the kernel has other ways. It takes away the easiest one.

A permissive start to look for policy errors is no longer possible with this kernel. Use `vince17` for that.

## What was built

The `kernel` workflow finished without an error on 31 December 2026: [run 53044372169](https://github.com/bugragungoz/VinceOS/actions/runs/53044372169), commit `46111be`. Later commits change only text. `boot-vince.img` is in the artifact `boot-vince`, which GitHub deletes on 30 January 2027.

SHA-256: `23464d27c602bb15f0ecb5c002d487da08eca274cd892b3847ce84760a71dc46`

The final config was also made on another machine with the same clang and compared with `vince17`: every line of `vince.config` took effect, and nothing else changed except options that depend on them.

## How to test

1. Before flashing, on `vince17`: `adb shell ls /vendor/lib/modules /system/lib/modules`. The phone has `efivarfs.ko`, `lcd.ko` and `rdbg.ko` in `/vendor/lib/modules`, but `lsmod` shows that `vince17` loaded none, so the signature check takes nothing away.
2. Write `boot-vince.img` as in the [kernel README](../kernel/README.md#flash). The phone starts. This is the test for the SELinux change.
3. `adb shell uname -r` shows `perf-vince18`, `adb shell getenforce` shows `Enforcing`.
4. `adb shell "zcat /proc/config.gz | grep -E 'IP_SCTP|SELINUX_DEVELOP|MODULE_SIG_FORCE'"` shows the first two as not set and the last as `y`.
5. Touch, double tap to wake, fingerprint, camera, video, sound.
6. Wi-Fi off and on, hotspot, a VPN app.
7. USB: file transfer, a USB stick, and a USB network adapter if there is one.
8. After a day: `adb shell dmesg | grep -iE "BUG|WARNING|avc: *denied"` shows nothing that `vince17` does not show.
9. For the next kernel: `adb shell dmesg | grep -i "usercopy whitelist"` soon after a start and after using the camera, video and calls. See `HARDENED_USERCOPY_FALLBACK` below.

There is no speed or battery gain to measure.

## Going back

Write the `vince17` boot image the same way. Nothing on disk changes, so no wipe.

If the phone starts and something else is wrong, remove the last line of `kernel/vince.config` first and build again: that is the risky change alone.

## Looked at and left out

### Hardening

| Option | In 4.19 | Reason |
|---|---|---|
| `HARDENED_USERCOPY_FALLBACK=n` | Yes | The best candidate for the next build. A vendor driver that breaks the rule is refused instead of only reported. Step 9 shows whether there is one |
| `CFI_CLANG` with `LTO_CLANG` | Yes | Strong protection, and Mi-Thorium and LineageOS build with LTO (not CFI). But it changes every function call and vendor drivers are known to break the rule. Needs a build of its own |
| `DEBUG_FS=n` | Yes | Android asks for it on user builds. Many Qualcomm drivers use it, and apps are kept out by SELinux. The 4.19 trees of related phones leave it on. Later, alone |
| `SDCARD_FS=n` | Yes | Mi-Thorium turned it off. Here it changes how shared storage is mounted and who may read `Android/data`. Not without a backup |
| `INIT_ON_FREE_DEFAULT_ON` | Yes | GrapheneOS has it. Already rejected in the README: a few percent slower |
| `KFENCE` | Yes | Finds bugs by chance, for developers. Splits the kernel's large memory mappings, which costs speed on this processor |
| `SECURITY_LOCKDOWN_LSM` | Yes | Protects the kernel from root. There is no root, and it can block BPF programs that Android loads |
| `SECURITY_YAMA` | Yes | SELinux already separates the apps |
| `FORTIFY_SOURCE` | Only with GCC | Switched off for clang in this source |
| `UBSAN` | Reports only | Cannot stop the kernel at an error in 4.19 |
| `PANIC_ON_OOPS`, `kptr_restrict`, `mmap_min_addr` | Yes | `init` already sets them |
| `MODULES=n` | Yes | Android's base config asks for module support. The signature check gives almost the same |
| `RANDSTRUCT`, `STACKLEAK`, latent entropy | GCC plugins | Not with clang here |
| `RANDOMIZE_KSTACK_OFFSET`, `RANDOM_KMALLOC_CACHES`, `SHUFFLE_PAGE_ALLOCATOR`, `LEGACY_TIOCSTI` | No | Newer kernels only |
| `USER_NS`, `SYSVIPC`, `DEVMEM`, `KEXEC`, `BINFMT_MISC`, `FHANDLE` | Yes | Already off |

### Interfaces

| Option | Reason |
|---|---|
| `NTFS_FS` | Old code, but LineageOS only accepts NTFS sticks if the kernel lists it. Turning it off removes a feature: owner's decision |
| `SQUASHFS` | Off in the later state of our base. Only root can mount it; no gain that an app or the network could notice |
| `PPTP`, `PPPOL2TP`, `NET_KEY`, connection tracking helpers, `USB_HIDDEV` | Android's base config asks for them |
| `BT` | No Bluetooth controller driver is in the kernel, but the power driver's needs were not checked. Apps cannot open these sockets |
| `EFI` | Mi-Thorium turned it off in June. Nothing can reach it, and it changes the kernel header that the boot loader reads |
| `DIAG_CHAR`, `QSEECOM`, `ION_LEGACY`, `MSM_ADSPRPC` | Vendor programs use them |
| `XDP_SOCKETS`, `INET_DIAG`, `USERFAULTFD`, `IKHEADERS` | Android uses or tests them |
| `USB_MON`, `CHR_DEV_SCH`, `IP_PNP`, extra TCP algorithms | Root only, or not reachable after the start |
| Camera sensors and touch drivers of other phones | Start only if the device tree names them, and vince has several variants |

### Speed and battery

| Change | Seen in | Evidence | Verdict |
|---|---|---|---|
| `JUMP_LABEL` | Android 4.19, GrapheneOS, neophyteprjkt | Known principle, no numbers for this processor | Worth its own build with a measurement. Changes kernel code while running, so not low risk |
| ThinLTO | Mi-Thorium, LineageOS msm8937 | None given | Only together with CFI |
| No I/O boost in the CPU governor | neophyteprjkt `64d8c220b1` | 8.04 to 7.95 mWh in 30 s of video (1.2 %), another phone, 2017 | Too small to see here |
| `memcpy` with prefetch | neophyteprjkt `74d2c294a2` | "15 %" from another chip, one function | No system gain shown |
| `UNMAP_KERNEL_AT_EL0=n` | None of those read | The Cortex-A53 does not have Meltdown | Also protects the random kernel address. No |

## Kernels announced on Telegram

The public previews of [vinceroms](https://t.me/s/vinceroms), [vinceupdate](https://t.me/s/vinceupdate), [mi_msm8937](https://t.me/s/mi_msm8937) and [Mi_8953](https://t.me/s/Mi_8953) opened from the cloud, and their posts since June 2025 were searched for kernels. Several linked channels (`renzalt_dump`, `me_alts`, `ghnkz_dump`) show no preview for the linked posts, so some changelogs were only read as commits. Nothing was downloaded or run.

| Kernel | Newest post | Source | Result |
|---|---|---|---|
| Mi MSM8953 4.19 (imren0x, AmiaAlt) | [14 December 2026](https://t.me/vinceupdate/5847), `cip137` | [imren0x/msm-4.19](https://github.com/imren0x/msm-4.19), our own base | Read, see below |
| Naughty 4.19 | [18 August 2026](https://t.me/vinceupdate/5798) | Ghnkz/msm-4.19, branch `Naughty` (the repository is no longer on GitHub) | Read by title, see below |
| Pearl 4.19 and 4.9 | [12 December 2026](https://t.me/vinceupdate/5845) | No source link; names imren0x as its base | Root kernel, `cip136` |
| ReLIFE, PhroLova, Evergreen, Mystrile, Zenith, Snow-Irony, Tarium, Kaite | 2025 and 2026 | Kaite: [Mika-Room](https://github.com/Mika-Room/android_kernel_xiaomi-Mi8953), not read, 4.9. Others: none in the post | 4.9 (ReLIFE and Kaite also 4.19). No measurements in the posts |
| MSM8937 ROMs | [August 2026](https://t.me/mi_msm8937/1182) | Mi-Thorium | Random reboots after an update from LineageOS sm8250. That update is not named, so it could not be compared with 0109 |

| Change | What it does | Evidence | Cost | Risk | Do we have it |
|---|---|---|---|---|---|
| `55949fb`, `6c64b89` unused options off | Removes drivers that no MSM8953 phone of this tree needs | Built for vince by the maintainer | None | Low to medium | `INPUT_HBTP_INPUT` now. Chargers, fuel gauges and LEDs of other phones: candidate |
| `6c64b89` random kernel address off | Smaller image | The author's reason is a size limit of the boot loader | Protection lost | - | No, and we keep the random address |
| `9b33d3c`, `b1e8b33`, `ec56c80`, `2705f25`, `3ea574c`, GPU load | Fixes | Crash logs and descriptions | - | - | Yes: 0005, 0008, 0111, 0110, 0027, 0003 and 0004 |
| `5c0cb7d`, `79a9270` | Interrupt and Wi-Fi queue for deeper sleep | None | - | - | Tried as `vince11` and `vince12`, closed in [STATUS](STATUS.md) |
| `8dd3837` double modem link nodes in the device tree | Removes three error lines at the start | Log in the commit | None | Medium: modem, Wi-Fi and sound start through it | No. Look for `qcom_smp2p: probe of` in our log first |
| `ecc7187` display supply missing at the start | Avoids a crash after another error | None | None | Low | No, and the error is not seen here |
| `ab59844` `lzo-rle` for zram | Other default compression | None for this phone | None | Low | We use `lz4`, which unpacks faster |
| `e5bb053` lower CPU voltage ("LPP") | Less power at the same speed | No measurement in the commit; the datasheet could not be opened. The title says 70 mV, the upper limits drop by 20 mV | None | High: wrong results and data loss on a weaker chip | No |
| `033052f` GPU at 725 MHz, CPU at 2.2 GHz | Overclocking | None | Heat, battery | High | No |
| `0344dde` camera clock at 540 MHz | "Ensures there are no issues" | None | Battery | Medium | No |
| `64845fc` BORE scheduler | Other task order | None. The same author took it out a day later | Speed changes everywhere | High | No |
| CASS, `ssg` and Anxiety I/O schedulers | Other task and disk order | None. Naughty added CASS on 5 August and removed it on 10 August | - | Medium to high | No |
| `93f6ce3`, `fca3b64`, `d081338` | Shorter scheduler and GPU times; the last is for a newer CPU driver | None | More task switches | Low | No |
| `d257b2e` `-O3`, `-mcpu=cortex-a53` | Other compiler settings | None | Larger image | Medium | No. Could be measured alone one day |
| `6f1605e` freezing limit of 2 ms | Meant for faster sleep | None | Sleep is given up when an app takes longer | High | No |
| LRNG, wakelock governor, Westwood, sound control, KCAL | New subsystems or tuning | None | More code | Medium | No. KCAL was rejected before |
| KernelSU, SuSFS, NoMount | Root and hiding it | - | - | - | No, owner's rule |

**Worth taking**

- Now: `INPUT_HBTP_INPUT` off. In `vince18`.
- Next kernel: more of the unused chargers and LEDs off, after checking on the phone which charger and fuel gauge drivers are in use.
- Next kernel, only if our log shows the error: `8dd3837`.

**Not worth taking**

- Undervolting, overclocking, higher camera clock.
- BORE, CASS, `ssg`, Anxiety, shorter scheduler times, `-O3`: no measurement anywhere.
- Turning the random kernel address off.
- Everything with root.

## Open questions for the owner

1. Is a permissive SELinux start ever needed on this phone? If yes, leave the risky change out.
2. Are NTFS sticks used? If not, `NTFS_FS` can go too.

`vince17`'s note lists SCTP under "not in this kernel, or off", and `vince13`'s under "off, or apps cannot open it". It was on, and only apps were kept out. With `vince18` it is really off.
