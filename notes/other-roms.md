# Other ROMs

What other ROMs for `vince` and its sister devices have that VinceOS does not. Looked up on 31 December 2026. Nothing was downloaded, built or tested. Kernels are left out, they get their own look.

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

## Proposals

In order of value. None is built.

1. Take the four `vold` commits for SD cards into the full build. They close a point that is open in FIXES.
2. Look for refusals of the thermal, USB, power and Wi-Fi services in the log of the phone, and take only the rules that match one.
3. After the first full build, measure the start with and without the "fast boot" block.
4. Read the 23.2, 22.2 and 24.0 branches of `vold` and the Mithorium tree once a month, together with the WebView check.
5. Look at EROFS only if `product` gets too small.
6. Leave Android 17 until both SIM slots and the camera work for others.
