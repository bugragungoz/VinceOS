<p align="center">
  <img src="docs/img/banner.jpg" alt="vince-lineage: LineageOS 23.2, Android 16, for the Xiaomi Redmi 5 Plus / Redmi Note 5">
</p>

<p align="center">
  <a href="https://github.com/bugragungoz/vince-lineage/actions/workflows/rom.yml"><img src="https://github.com/bugragungoz/vince-lineage/actions/workflows/rom.yml/badge.svg" alt="ROM scripts"></a>
  <a href="https://github.com/bugragungoz/vince-lineage/actions/workflows/app.yml"><img src="https://github.com/bugragungoz/vince-lineage/actions/workflows/app.yml/badge.svg" alt="App"></a>
  <a href="https://github.com/bugragungoz/vince-lineage/actions/workflows/dialer.yml"><img src="https://github.com/bugragungoz/vince-lineage/actions/workflows/dialer.yml/badge.svg" alt="Dialer"></a>
  <a href="https://github.com/bugragungoz/vince-lineage/actions/workflows/kernel.yml"><img src="https://github.com/bugragungoz/vince-lineage/actions/workflows/kernel.yml/badge.svg" alt="Kernel"></a>
</p>

<p align="center">
  <a href="docs/INSTALL.md">Install</a> ·
  <a href="CHANGELOG.md">Changelog</a> ·
  <a href="docs/FAQ.md">FAQ</a> ·
  <a href="docs/FIXES.md">Fixes</a> ·
  <a href="docs/SECURITY.md">Security</a> ·
  <a href="https://github.com/bugragungoz/vince-lineage/issues/new/choose">Report a bug</a>
</p>

# vince-lineage

A patched version of the community LineageOS build for `vince`. It fixes the encryption and the hardware keystore, updates the kernel, and adds an app for privacy and power settings. No root, no Play Integrity bypass, and the phone's model is not changed.

> [!WARNING]
> Installing wipes the phone and needs an unlocked bootloader. Everything was tested on one 4 GB phone, and the finished zip itself has not been flashed yet: that phone got the same files one by one. Use it at your own risk.

## Device

| | |
|---|---|
| Codename | `vince` (Redmi 5 Plus, Redmi Note 5 in India) |
| Chipset | Qualcomm Snapdragon 625 (MSM8953), Adreno 506 |
| Memory | 3 or 4 GB |
| Display | 5.99", 1080 x 2160 |
| Battery | 4000 mAh |
| Android | 16, security patch August 2026 |
| Kernel | Linux 4.19.325 |

## What it adds

**Security**
- `/data` is encrypted with AES-256, and app keys are kept in hardware
- Fraud guard: only the apps you choose can read SMS, notifications or the screen, draw over other apps, act as keyboard or install apps
- Permission manager: allow, deny, or allow but give empty data
- Antivirus that scans apps and files every night, with no data sent from the phone
- Internet switch per app, app lock, camera and microphone block, USB block while locked

**Phone**
- Automatic call recording inside the phone app. Check the law in your country before using it
- Warning for reported numbers, call filter and number lookup

**System**
- Kernel fixes for security, memory, display, USB, camera and deep sleep
- Hardware VP9 video, three power modes, battery limits per app, three-finger screenshot
- Unused system parts can be turned off
- English and Turkish

The full list with causes and measurements is in [fixes](docs/FIXES.md).

## Screenshots

<p align="center">
  <img src="docs/img/tour.gif" width="230" alt="Tour of the Vince app">
  <img src="docs/img/security.png" width="230" alt="Phone check">
  <img src="docs/img/parts.png" width="230" alt="System parts">
</p>

## Status

| | |
|---|---|
| Works | Wi-Fi, hotspot, random MAC address, Bluetooth on/off, both cameras, 4K video, flashlight, sensors, encryption, keystore |
| Not tested | SIM calls, SMS and mobile data, recording of a real call, fingerprint, GPS fix, headset microphone, battery life |
| Does not work | Play Integrity, so contactless payment and some apps may refuse the phone |

> [!IMPORTANT]
> The base ROM is signed with public keys. Install apps only from sources you trust, or build with your own keys, see [security](docs/SECURITY.md).

## Install

There is no ready-made download: the ROM contains vendor files that this project may not pass on. In short:

1. Back up your files and the partitions that belong to your phone.
2. [Build](#build) the zip from the original ROM.
3. Flash it from OrangeFox and format data.

The [install guide](docs/INSTALL.md) has every step, and also how to [go back](docs/INSTALL.md#go-back) to your previous ROM or MIUI.

## Build

You need the original ROM zip of 19 August 2026. The README in each folder explains its step.

```
kernel/build.sh --source msm-4.19 --rom-boot boot.img --mkbootimg mkbootimg
dialer/build.sh Dialer.apk SMALI_DIR vince-dialer.apk
translations/build.sh android.jar translations-out
rom/build.sh lineage-23.2-20260819-UNOFFICIAL-vince.zip boot-vince.img vince-dialer.apk vince.apk translations-out out
```

Sign `vince.apk` and the files in `translations-out` first; Android ignores unsigned ones.

| Folder | |
|---|---|
| [`rom`](rom) | Turns the original zip into the patched one |
| [`kernel`](kernel) | Patches, config and build script |
| [`app`](app) | The Vince app |
| [`dialer`](dialer) | Patches for the phone app |
| [`translations`](translations) | Turkish texts the ROM's apps lack |
| [`system`](system), [`vendor`](vendor) | Files added to the ROM |
| [`docs`](docs), [`notes`](notes) | Guides and working notes |

## Credits

- [imren0x](https://github.com/imren0x) and [Project-Nightcord](https://github.com/Project-Nightcord): the base ROM and its kernel
- [Mi-Thorium](https://github.com/Mi-Thorium): device and kernel work for MSM8953
- [LineageOS](https://lineageos.org) and the Android Open Source Project
- [CIP](https://www.cip-project.org) and the stable kernel maintainers: long-term kernel fixes. Every patch names its author
- The authors of the [bundled apps](app/README.md#bundled-apps) and the [malware lists](app/README.md#malware-lists)
- [smali](https://github.com/baksmali/smali), which the dialer build uses

This project is not affiliated with any of them or with Xiaomi. Please [report problems](https://github.com/bugragungoz/vince-lineage/issues/new/choose) here, not to them. Most of the code and text was written with Claude and tested on a real phone.

## License

| | |
|---|---|
| `kernel` | [GPL-2.0](kernel/COPYING) |
| `translations/me.zhanghai.android.files.xml`, `translations/org.lineageos.etar.xml` | GPL-3.0, like the apps they belong to |
| `translations/app.grapheneos.camera.xml` | MIT, like the app |
| Everything else | [Apache-2.0](LICENSE) |

The original ROM, the bundled apps and the vendor files of Xiaomi, Qualcomm and others are not in this repo.
