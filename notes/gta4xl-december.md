# December 2026 patches for the August ROM

**Verdict: usable, by replacing only what changed.** Do not swap the whole system. Between 18 August and 23 December only about 140 files of the common LineageOS part really changed. [`rom/december.sh`](../rom/december.sh) collects them and rebuilds the compiled code that depends on them.

Update, 30 December: done at home with our ROM zip, and the phone runs on it. Differences from the steps below are in [STATUS](STATUS.md).

Our own ROM zip is not available in the cloud, so the script ran from start to end (5 minutes) on a stand-in, and the lines in `review.txt` for a ROM that differs were not tried. The stand-in is the official `Mi8937` build of 18 August 2026: same LineageOS branch, same Mi-Thorium device code, same processor type, boot class path with `telephony-ext`.

## What changed since August

`Mi8937` (August) against `gta4xl` (December), `system`, `system_ext` and `product`:

| | |
|---|---|
| Identical, byte for byte | 6247 files, among them the platform SELinux policy, all platform contexts and all `init` files in `system` |
| Taken | 81 programs and libraries, 18 APEX modules, 31 apps, 4 JARs, 5 data files, 112 root certificates (36 others are removed) |
| Different only in pictures, resource table or signature | 50 apps, `framework-res` and 6 APEX modules. Ours stay |
| Different because of the device | `init`, `libui`, `build.prop`, VINTF files, SELinux files in `system_ext` and `product`. Ours stay |

The commits between the two manifests match this: 124 in `frameworks/base`, 17 in `frameworks/av`, 17 in Bluetooth, 6 in `frameworks/native`, and one to a few in most others, nearly all security fixes.

## Limits of the first report that are gone

- **`libui`**: its source has no commit between August and December, so our own file is already up to date. The extra setting is also only used by the Gralloc 2 code, and this device tree uses Gralloc 4. The copy in the `com.android.media.swcodec` APEX comes from `gta4xl` without the setting.
- **`surfaceflinger`**: read in the source. Without the Qualcomm part, virtual displays always use the GPU, even with `debug.sf.enable_hwc_vds=1`, which our vendor sets. With it, only Wi-Fi Display uses the display hardware. Screen recording takes the GPU path in both.
- **Boot image**: rebuilt for our class path, 32 and 64 bit, with the extension for the APEX modules.
- **Maintainer changes**: the public manifest of the ROM replaces no framework project. The script compares every file it replaces with the August build and lists differences in `review.txt`.
- **Garbage collector**: the device tree turns userfaultfd on for kernel 4.19, as in `gta4xl`.
- **`netbpfload`**: `ro.bpf.kver_override=5.10.239` is set in the `Mi8937` build. Our `build.prop` files stay, so this does not change.

## Checks on the merged stand-in

| Check | Result |
|---|---|
| 3658 programs and libraries, vendor included, 354,000 imported symbols | no new missing library or symbol |
| Resource numbers compiled into `framework.jar` | identical |
| Removed framework methods used by the 98 device-only apps and libraries | none |
| APEX version numbers | all 36 equal |
| `init` with the December libraries, `toybox`, `sh`, `secilc` on an emulated Cortex-A53 | load and run |
| ART with the rebuilt boot image, 32 and 64 bit | accepted. The August image with December files is rejected, as it should be |
| Android's own `dexoptanalyzer` on every compiled file | all 295 accepted. 38 had to be compiled again, the other files hold no machine code and stay valid |
| Size | `system` and `system_ext` 1 MB smaller, `product` 2 MB bigger |

## Steps at home

1. `rom/december.sh ROM.zip AUGUST.zip DECEMBER.zip PHONE.zip out`. `PHONE.zip` is the `violet` build of the same day and optional, see [README](../rom/README.md#december-patches). It checks the hashes of all zips and runs as root (`sudo`); that is how it was tested. `gta4xl` is on download.lineageos.org, `Mi8937` of 18 August on lineage-archive.timschumi.net.
2. Read `out/review.txt`. Every line is a file where our ROM is not the plain August build. Decide each one before going on.
3. Sign the APKs and APEX modules in `out/files` with our keys: `rom/sign.sh out/files KEYS_DIR`. Signing does not change the code inside, so the compiled files stay valid.
4. Write `out/files` into copies of the current images, keep mode, owner and label of each old file, and delete the certificates in `out/remove.txt`. New certificates get the label of their neighbours.
5. Run the four programs above from the finished images in the emulator, and compare all other files with the backup.
6. Keep `ro.build.version.security_patch` at 2026-08-01 for the first start. Raise it only when everything works, because after that the old system cannot open `/data`.
7. Flash `system`, `system_ext` and `product` only. Vendor, boot and everything else stay.

Going back to August works until step 6 is finished, with two exceptions: the databases of Twelve (music) and of emergency broadcasts get a newer version. Clear the data of these two apps after going back.

## Other ways

| | |
|---|---|
| Newer `vince` build of the same ROM | none found after 19 August. The forum thread could not be read |
| Lunaris for `vince`, 5 November | patch level October only, presents itself as a Pixel, needs a full wipe |
| Generic system image (GSI) with December patches | test keys, private builder, needs a wipe, never tried on this phone |
| Build from source | cleanest and keeps everything ours, but needs a rented server. Still the fallback |
| Whole `gta4xl` system | works against us: loses our Qualcomm files and settings |

## Open risks

- Display, camera, audio, calls and speed cannot be checked in the emulator. A first start can still fail; the backup images are the way back.
- Not covered: the closed Qualcomm and Xiaomi files in `vendor`, the modem and the kernel. They get no patches from this. WebView and the dialer are ours and have to be updated on their own; the December fixes in the LineageOS Dialer are not included.
- LineageOS moves to 24.0. Only 19 devices still get 23.2, and `gta4xl` is one of them. The same steps work for later months as long as it stays.

## First report: `gta4xl` against `violet`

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
