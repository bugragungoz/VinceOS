# The `gta4xl` build of 23 December as a source for system files

**Verdict: usable with limits.** The code runs on the Cortex-A53 and is the same source as the Qualcomm build `violet`. The three limits: its boot image does not fit our boot class path and must be rebuilt, `libui` and `surfaceflinger` lack two Qualcomm settings, and everything Qualcomm-specific must stay ours.

Not tested on the phone. Our own system files are not available in the cloud, so everything here compares `gta4xl` with `violet`, not with our August build.

## Measured

Both zips have the expected sha256 (`2fba2eeb...0a49`, `27c48695...0dc2`). Both have patch level 2026-12-01 and build ID BP4A.251205.006. Their manifests differ only in device, kernel and vendor hardware projects.

### Processor

| Test on an emulated Cortex-A53 | `gta4xl` | `violet` |
|---|---|---|
| `linker64 --list init`, `toybox uname -m`, `sh`, `secilc -h` | all run | all "Illegal instruction" |
| 64-bit LSE atomics without a processor check, WebView excepted | none | about 98,500 in 467 files |
| Instruction set in the 64-bit `.oat`/`.odex` headers | A53, CRC | LSE, half precision, dot product |

The scan covered 1914 ELF files in `system`, `system_ext`, `product`, the APEX modules and inside APKs.

- 14 `gta4xl` hits outside WebView that look like LSE are constants or type markers, not code. The 56 in `libwebviewchromium.so` were not traced; we keep our own WebView.
- Dot product code exists only in functions made for it (`*_dotprod`, `ruy`, `tflite`, codecs, `libyuv`). `violet` has the same ones. That they are called only after a processor check is assumed from their names and libraries.
- 32-bit: 473 of 483 libraries are marked ARMv8-A `cortex-a53`, the other 10 ARMv7. The few dot product patterns are scattered single hits and look like misread data, WebView excepted.

### Comparison with `violet`

| | Result |
|---|---|
| Classes, methods and fields, 253 JARs and APKs | no difference. `framework.jar` differs only in debug line numbers |
| Libraries and programs, 1676 pairs | same dependencies. Same exported symbols, except one CRC helper in three `unwind_*` tools |
| APEX modules | same 36 |
| `plat_sepolicy.cil`, platform contexts | identical |
| System server class path | identical |
| Boot class path | `violet` adds `WfdCommon.jar`, `telephony-ext.jar`, `xiaomi-telephony-stub.jar` |
| Certificates | every APK and APEX present in both has the same certificate. The large groups are release, platform, shared and media; nearly every APEX has its own |

Three differences inside shared code:

- **`libui.so`** (`/system/lib`, `/system/lib64` and the `com.android.media.swcodec` APEX): `violet` accepts extra graphics buffer usage bits, `gta4xl` does not. If our build has them too, camera, video or display buffers can be refused.
- **`surfaceflinger`**: `violet` has an extra check for the Qualcomm virtual display (`canAllocateHwcDisplayIdForVDS`). It probably matters only for Wi-Fi Display.
- **`compatibility_matrix.device.xml`**: Samsung entries instead of Qualcomm and Xiaomi ones.

`gta4xl` APKs carry fewer picture sizes but keep `xxhdpi`, the size for a 440 dpi screen. In `framework-res`, SystemUI and Settings, 2, 2 and 5 pictures are missing in every size.

### Boot image

The `gta4xl` boot image covers 14 JARs: five from ART, our list without `telephony-ext.jar`, then `core-icu4j.jar`. ART from the build was run in emulation. That `telephony-ext.jar` comes before `core-icu4j.jar` on our phone is assumed, as in `violet`:

| Boot image | Class path | Result |
|---|---|---|
| official | `gta4xl` | loads |
| official | ours, `telephony-ext.jar` before `core-icu4j.jar` | **rejected**, `boot-telephony-ext.oat` is missing |
| official | `telephony-ext.jar` moved behind `core-icu4j.jar` | loads |
| rebuilt for our class path | ours | loads |

- All 183 `.odex` files outside the APEX modules store the checksum of the official boot image. With another boot image they no longer match.
- Rebuilding works on a PC: the build's own `dex2oat64` under `qemu-aarch64-static -cpu cortex-a53` made the 64-bit image in 20 seconds. The 32-bit image and `services.odex` took 28 seconds together. `telephony-ext.jar` came from `violet`; ours should be used.
- The official files are built for the userfaultfd garbage collector (`concurrent-copying=false`, `ro.dalvik.vm.enable_uffd_gc=true`). A runtime without it rejects them. The kernel in the ROM's `boot.img` has `CONFIG_USERFAULTFD=y`.

## Take

- `system`: programs, libraries, JARs, APKs, fonts, APEX modules.
- `system_ext` and `product`: the common LineageOS apps, libraries and permission files.
- All `.jar` files together with the `.odex`/`.vdex` built from them. Never mix JARs from one build with `.odex` files from the other.

## Do not take from `gta4xl`

- The zip itself. It writes Samsung bootloader and modem images.
- `boot`, `dtbo`, `recovery`, `vbmeta`, `vendor`, `odm`.
- `SamsungDAP` and its overlay; every `*__lineage_gta4xl__*` and `*__tablet__*` overlay; `android.software.freeform_window_management.xml`.
- All `build.prop` files. They name a Samsung tablet, `userdebug` and tablet settings. Ours stay, with the patch level as described in [status](STATUS.md).
- `compatibility_matrix.device.xml`, `bootclasspath.pb`, `fs_config_*`, and the `system_ext` and `product` SELinux files.
- `boot*.art`, `boot*.oat`, `boot*.vdex` and the `.odex` files, unless rebuilt.
- WebView, Dialer and anything else we already replace.

## What a Qualcomm phone would miss

Keep ours where we have them. `violet` shows the usual set:

- Telephony: `telephony-ext`, `qti-telephony-common`, `extphonelib`, `qcrilhook`, `QtiTelephonyService`, `qcrilmsgtunnel`, their permission files. `qti-telephony-common` needs `telephony-ext` on the boot class path.
- Calls over LTE: `ims.apk`, `lib-imsvt*`, `libimsmedia_jni`, `libimscamera_jni`, `vendor.qti.imsrtpservice`, `ims-ext-common`.
- FM radio: `qcom.fmradio.jar`, `FM2`, `libqcomfm_jni`, `fm_helium`, `libfm-hci`.
- Wi-Fi Display, data port mapper (`dpmd`, `tcmclient`), `libdisplayconfig.system.qti`, `vendor.display.config`, `libdiag_system`, `PowerOffAlarm`, `libaudio-resampler`.
- Their `init` files, class path entries and SELinux contexts.

`violet` itself is no source for 64-bit libraries: two of its Qualcomm ones, `libdisplayconfig.system.qti.so` and `vendor.qti.hardware.display.config-V5-ndk.so`, also contain LSE atomics.

## Check on the owner's computer before flashing

1. `strings system/lib64/libui.so | grep "additional valid usage bits"` on our August system. A hit means that the `gta4xl` `libui` is not enough. There is no ready replacement: ours is from August, the one from `violet` does not run.
2. Boot class path order in our `bootclasspath.pb`, and `ro.dalvik.vm.enable_uffd_gc` in our `build.prop`. Rebuild the boot images (32 and 64 bit), the extension for the APEX JARs and all `.odex` files to match.
3. sha256 of our `plat_sepolicy.cil` and `plat_service_contexts`. December has `abdb865e...e589` and `f50794b6...1865`. If ours differ, compare all `plat_*_contexts` files: a service that our policy does not know cannot register.
4. Names, dependencies and imported symbols of all our Qualcomm files, `init` and vendor programs against the December libraries.
5. The four programs above, from the merged system, in the emulator. Then our `init` with the December libraries.
6. Sign again with our keys, APEX modules included.

## Open risks

- Our base ROM is not plain LineageOS. Changes its maintainer made to the framework or system libraries are lost, and nothing here can show which ones.
- August `init`, SELinux policy and Qualcomm files with December libraries are a mix that nobody has run.
- The network filter loader (`netbpfload`) contains the text "Android 25Q2 requires kernel 5.4". We have 4.19. `violet` (4.14) sets `ro.bpf.kver_override=5.10.239`, `gta4xl` (4.14) does not. Keep whatever our build sets. If the loader fails, there is no network and the phone may not start.
- Emulation shows only that programs start. It says nothing about display, camera, audio, radio or speed.
- What Android does on the phone with a boot image that does not fit (slow start, compiling again, or no start) was not tested. Do not rely on it.
