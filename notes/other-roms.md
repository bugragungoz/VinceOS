# Other ROMs

What other ROMs for `vince` and its sister devices have that VinceOS does not. Looked up on 31 December 2026. Nothing was downloaded, built or tested. Kernels are in [other-kernels.md](other-kernels.md).

Read: the public previews of [vinceroms](https://t.me/s/vinceroms), [vinceupdate](https://t.me/s/vinceupdate), [mi_msm8937](https://t.me/s/mi_msm8937) and [Mi_8953](https://t.me/s/Mi_8953) with older pages (reaching back to between September 2025 and June 2026), and the public source of the device trees. The previews of `me_alts` and `renzalt_dump`, where one builder keeps his changelogs, do not open. `telegra.ph` was not reachable.

Most posts name no fix at all: "initial build", "synced", KernelSU, a sound mod. The useful part is in the source.

| ROM and version | New for us | Evidence | How to add it | Risk |
|---|---|---|---|---|
| [LineageOS 22.2 and 24.0](https://github.com/LineageOS/android_system_vold/commits/lineage-22.2), 7 December 2026 | **Fix.** Large SD cards are no longer called damaged: more time for the check, and clean cards skip it. Four commits, 82 lines | commits `8535834`, `85e4067`, `096245d`, `17f9ccc`; not in 23.2. All four fit our pinned `vold` | full build, as a patch in `rom/source/patches` | Low. `vold` also opens `/data`, so test the start first |
| [Mithorium 24.0](https://github.com/Project-Nightcord/android_device_xiaomi_mithorium-common/commits/lineage-24.0), 1 October 2026 | **Fix.** SELinux rules for the thermal service: processor load, thermal files, kernel events | commit `6aba2fa` | now or full build, like our other rules | Low, but it needs a refusal in our log first |
| Same | **Fix.** The Wi-Fi service may change its user, the power service may find the display service, USB may read its controller | commits `7b71a9b`, `6aba2fa` | same | Low; made for Android 17, may do nothing here |
| [`vince` tree](https://github.com/Project-Nightcord/android_device_xiaomi_vince/commits/lineage-22.2), 1 October 2026 | **Fix.** The "fast boot" block is removed: full processor speed during the start, a long disk queue, memory settings changed after the start | commit `d85d61c`; the builder gives no reason | full build | Medium: our start time was measured with it, and swap is turned on in the same block |
| Same | **Feature.** System partitions as EROFS: smaller and read-only by design | commit `d44c9ad`; the builder changed between ext4 and EROFS three times since August | full build only | Medium: our tools and the way we write single files need ext4 |
| [LineageOS 24.0 for Mi8937](https://t.me/mi_msm8937/1196), 10 October 2026, and [five Android 17 ROMs for `vince`](https://t.me/s/vinceupdate), November | **Feature.** Android 17 | posts; Mithorium has a public [24.0 branch](https://github.com/Project-Nightcord/android_device_xiaomi_mithorium-common/tree/lineage-24.0) | a new full build | High: one SIM without service in the Mi8937 build, the camera needs a service that Android 17 removed, all our patches again |
| [LineageOS 23.2 for Mi8937](https://t.me/mi_msm8937/1172), 6 June 2026 | **Feature.** eSIM cards in the SIM slot | already in our device tree (`fee909e`, `e664d8d`); [needs Google apps and a card with a profile](https://t.me/mi_msm8937/1170) | nothing to add | |

## Warnings from the others

| | For us |
|---|---|
| [Bluetooth did not work in a signed 23.2 build](https://t.me/mi_msm8937/1152), January 2026; fixed by a new build, no cause given | Test Bluetooth first after signing, see [build day](build-day.md) |
| [The first official 23.2 build could not be flashed](https://t.me/mi_msm8937/1156), a partition was probably too large | Add up the sizes before flashing, also in build day |
| [Random restarts](https://t.me/mi_msm8937/1182) after a kernel update in August, [gone in September](https://t.me/mi_msm8937/1197) | Probably the BPF fault that patch 0109 already fixes, see [FIXES](../docs/FIXES.md). The post does not name the cause |
| [Rear camera `ov12a10`](https://t.me/Mi_8953/92) shows a doubled picture | Only phones with that sensor |

Already here: the August fixes for the rear camera and USB, GPS files, random MAC address, the fingerprint service and the graphics rule for the camera. Our Keymaster 3.0, encryption and own keys are in none of the posts.

No post names a security fix beyond the monthly patches and kernel updates. The newest patch level seen is October 2026; the source build has December.

Left out: KernelSU and modules that hide it, spoofing, sound mods, themes, ports of ColorOS and One UI.

## Speed and memory settings of the sister trees

Read on 1 January 2027: LineageOS 21 `msm8953-common`, LineageOS 23.2 `mithorium-common`, the newest trees for `tissot`, `sanders`/`potter`, Lenovo and Xiaomi `msm8953`, and LineageOS 23.2 `sm6150-common` as a newer phone. Compared with the values on the phone, and measured where that was possible without root.

| Setting of the others | On our phone | Decision |
|---|---|---|
| `dalvik.vm.dex2oat64.enabled=true`, in five trees | 32-bit compiler | **Left out, measured.** The same app with `speed`, twice each: 32-bit 9.2 s and 54 s of processor time, 64-bit 11.4 s and 72 s. It also needs more memory; the code is the same size |
| zram 75 % or 100 %, `lz4`, swappiness 100, background 140 | 100 %, `lz4`, 100, 140 | Already here |
| `page-cluster 0` | not set | Left out. The kernel reads no pages ahead from zram: `swap_ra` is 0 |
| `watermark_scale_factor 120` | not set | Left out. 16 waits for memory (`allocstall`) since the start |
| `ro.lmk.*`: PSI, no minfree levels, 100 ms | Android's defaults | Left out. Most are the defaults. The 13 kills in 26 minutes after a start, with much testing, were all cached apps, 9 of them in the first minutes |
| Background work only on processors 0-3 | all eight | **Taken** on 1 January after a [measurement](../docs/FIXES.md) |
| Compiler only on some processors | all eight | **Taken** with it |
| `system_server` and boot image from a profile | `speed-profile`, profiles are in the ROM | Already here |
| Video, sound and webcam properties | other names for the same driver, or there | Nothing found that is missing. The webcam mode is built in |
| `ro.hwui.render_ahead=2` | not set | Left out. One more frame of delay for every touch |

The rest is not worth a change now.

## Fixes from Lunaris

[Lunaris](https://github.com/Lunaris-AOSP) is an Android 16 ROM that collects changes from many others. On 2 January 2027 the last 1200 changes of its `frameworks_base` and the last 100 each of `frameworks_av`, `frameworks_native` and Settings were read by title, and 46 of them compared with the commits our source build uses.

- **10 are already in our source**, among them the overflows in the MPEG-4 and OMX code and the touch through a covered window.
- **20 are taken** into [`rom/source/patches`](../rom/source/patches): 15 for `frameworks/base`, 3 for `av`, 2 for `native`. They are small, most were written at Google, and they fix deadlocks, a wakelock that is never released, use after free, and memory that the system server, the keyboard and the resources never give back. Each was read, and all fit the pinned commits together. **Not compiled and not tested on the phone.**
- **Left out:** the rollback check (Play Store may depend on the old behaviour), the new screen timeout logic and the SQLite change (large for what they give), and everything about looks, games and hiding.
- **After the first build:** `73580f85d` loads the icons of the quick settings once instead of every time. Here the shade spends 60 to 70 ms on one layout each time it opens, which may be this. Measure with and without it.

ArrowOS ended with Android 13. No public source of SparkOS 16 was found, only its predecessor's from 2023, so its changes cannot be read.

## Proposals

In order of value. None is built.

1. Take the four `vold` commits for SD cards into the full build. They close a point that is open in FIXES.
2. Look for refusals of the thermal, USB, power and Wi-Fi services in the log of the phone, and take only the rules that match one.
3. After the first full build, measure the start with and without the "fast boot" block.
4. Read the 23.2, 22.2 and 24.0 branches of `vold` and the Mithorium tree once a month, together with the WebView check.
5. Look at EROFS only if `product` gets too small.
6. Leave Android 17 until both SIM slots and the camera work for others.
