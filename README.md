<h1 align="center">vince-lineage</h1>

<p align="center">LineageOS 23.2 (Android 16) for the Xiaomi Redmi 5 Plus / Redmi Note 5</p>

<p align="center">
  <a href="docs/INSTALL.md">Install</a> ·
  <a href="docs/FIXES.md">Fixes</a> ·
  <a href="docs/SECURITY.md">Security</a> ·
  <a href="kernel">Kernel</a> ·
  <a href="app">Vince app</a>
</p>

<p align="center">
  <img src="docs/img/tour.gif" width="230" alt="Tour of the Vince app">
  <img src="docs/img/security.png" width="230" alt="Phone check">
  <img src="docs/img/parts.png" width="230" alt="System parts">
</p>

Based on the community LineageOS build for `vince`. It adds working encryption, a hardware keystore, a patched kernel and a companion app for privacy and power settings.

> [!WARNING]
> Installing wipes the phone and needs an unlocked bootloader. Tested on a single 4 GB phone. Use it at your own risk.

## Device

| | |
|---|---|
| Codename | `vince` |
| Chipset | Qualcomm Snapdragon 625 (MSM8953), Adreno 506 |
| Memory | 3 or 4 GB |
| Display | 5.99", 1080 x 2160 |
| Battery | 4000 mAh |
| Android | 16, security patch August 2026 |
| Kernel | Linux 4.19.325 |

## Features

**Security**
- `/data` is encrypted with AES-256, and app keys are kept in hardware
- Fraud guard: only the apps you choose can read SMS, notifications or the screen, draw over other apps, act as keyboard or install apps
- Permission manager: allow, deny, or allow but give empty data
- Internet switch per app, app lock, camera and microphone block, USB block while locked

**Phone**
- Automatic call recording inside the phone app. Check the law in your country before using it
- Warning for reported numbers, call filter and number lookup

**System**
- Kernel fixes for security, memory, display, USB, camera and deep sleep
- Hardware VP9 video, three power modes, battery limits per app, three-finger screenshot
- Unused system parts can be turned off
- English and Turkish

There is no root and no Play Integrity bypass, and the phone's model is not changed.

## Status

| | |
|---|---|
| Works | Wi-Fi, Bluetooth on/off, both cameras, 4K video, sensors, encryption, keystore |
| Not tested yet | SIM calls, SMS and mobile data, fingerprint, GPS fix, battery life |
| Does not work | Play Integrity, so contactless payment and some apps may refuse the phone |

> [!IMPORTANT]
> The base ROM is signed with public keys. Install apps only from sources you trust, see [security](docs/SECURITY.md).

## Install

There is no ready-made download. Build the zip as below, then follow the [install guide](docs/INSTALL.md).

## Build

You need the original ROM zip of 19 August 2026. The README in each folder explains its step.

```
kernel/build.sh --source msm-4.19 --rom-boot boot.img --mkbootimg mkbootimg
dialer/build.sh Dialer.apk SMALI_DIR vince-dialer.apk
translations/build.sh android.jar translations-out
rom/build.sh lineage-23.2-20260819-UNOFFICIAL-vince.zip boot-vince.img vince-dialer.apk vince.apk translations-out out
```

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
- [CIP](https://www.cip-project.org): long-term kernel fixes
- The authors of the [bundled apps](app#bundled-apps)

This project is not affiliated with any of them or with Xiaomi. Please report problems here, not to them. Most of the code and text was written with Claude and tested on a real phone.

## License

Kernel files are [GPL-2.0](kernel/COPYING), the rest is [Apache-2.0](LICENSE). Vendor files belong to Xiaomi, Qualcomm and their owners and are not included.
