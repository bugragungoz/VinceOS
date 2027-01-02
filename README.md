<p align="center">
  <img src="docs/img/banner.jpg" alt="VinceOS: Android 16 for the Redmi 5 Plus, based on LineageOS 23.2">
</p>

<p align="center">
  <a href="https://github.com/bugragungoz/VinceOS/actions/workflows/rom.yml"><img src="https://github.com/bugragungoz/VinceOS/actions/workflows/rom.yml/badge.svg" alt="ROM scripts"></a>
  <a href="https://github.com/bugragungoz/VinceOS/actions/workflows/app.yml"><img src="https://github.com/bugragungoz/VinceOS/actions/workflows/app.yml/badge.svg" alt="App"></a>
  <a href="https://github.com/bugragungoz/VinceOS/actions/workflows/kernel.yml"><img src="https://github.com/bugragungoz/VinceOS/actions/workflows/kernel.yml/badge.svg" alt="Kernel"></a>
</p>

<p align="center">
  <a href="docs/INSTALL.md">Install</a> ·
  <a href="CHANGELOG.md">Changelog</a> ·
  <a href="docs/FAQ.md">FAQ</a> ·
  <a href="docs/FIXES.md">Fixes</a> ·
  <a href="docs/SECURITY.md">Security</a> ·
  <a href="https://github.com/bugragungoz/VinceOS/issues/new/choose">Report a bug</a>
</p>

# VinceOS

> [!IMPORTANT]
> **Work in progress, currently this project is in the test phase. I'm planning to compile a zip file of ROM soon, until that time this repo will only be considered as a documentation of how to patch your own ROM file (must use same base ROM).** The goal is one zip that you flash from OrangeFox. It has not been built yet, so there is nothing to download. Work rests until the first full build. What is missing is listed in [the plan](notes/distribution.md#before-the-first-zip).

An Android 16 ROM for `vince`, based on the community build of LineageOS 23.2. It fixes the encryption and the hardware keystore, updates the kernel, and adds an app for privacy and power settings. No root, no Play Integrity bypass, and the phone's model is not changed.

> [!WARNING]
> Installing wipes the phone and needs an unlocked bootloader. So far everything was tested on one 4 GB phone, which got the files one by one and not as a zip. Use it at your own risk.

## Screenshots

| Vince | Fraud guard | Recordings | Choosing a file |
|:---:|:---:|:---:|:---:|
| <img src="docs/img/tour.gif" width="200" alt="From the home screen to the power mode and the phone check"> | <img src="docs/img/guard.gif" width="200" alt="Fraud guard with the apps that may read SMS"> | <img src="docs/img/recordings.gif" width="200" alt="A recording is played and cut"> | <img src="docs/img/files.gif" width="200" alt="Restoring a backup opens Material Files"> |
| One app for power, security and privacy | Any app not on the list loses the access again | Play, cut, rename and share | Every app opens Material Files |

| Home screen | Phone check | Sleep mode | Start |
|:---:|:---:|:---:|:---:|
| <img src="docs/img/home.png" width="200" alt="Home screen with the clock and status widgets"> | <img src="docs/img/security.png" width="200" alt="Phone check"> | <img src="docs/img/sleep.png" width="200" alt="Sleep mode with its hours and the radios it turns off"> | <img src="docs/img/boot.gif" width="200" alt="Boot animation"> |

The phone numbers in the pictures are made up.

## The idea

VinceOS is a personal ROM. It is built around the open source apps and features its owner uses and likes, made part of the system instead of installed one by one.

There are two ways in:

- **Bundled.** A good app comes with the ROM as its authors released it and opens from Vince, like SD Maid SE for cleaning, VLC for video or LocalSend for sending files to a computer.
- **Built in.** A good idea becomes a feature of Vince. Giving an app empty data instead of refusing a permission comes from App Ops, and the nightly scan uses the malware lists of Hypatia.

What gets in has to be open source, light enough for this phone, and not a copy of something Android already does. The apps are listed with their licences [here](app/README.md#bundled-apps).

### Root

VinceOS has no root, on purpose: security comes first, and Vince does its work without it. The kernel source is open, so anyone who wants root can add KernelSU and build their own. This is not prepared or tested here, and KernelSU itself no longer supports kernels of this age, see the [questions](docs/FAQ.md).

## Device

| | |
|---|---|
| Codename | `vince` (Redmi 5 Plus, Redmi Note 5) |
| Chipset | Qualcomm Snapdragon 625 (MSM8953), Adreno 506 |
| Memory | 3 or 4 GB |
| Display | 5.99", 1080 x 2160 |
| Battery | 4000 mAh |
| Android | 16, security patch August 2026, with the [system files of December](rom/README.md#december-patches) |
| Kernel | Linux 4.19.325 |

## What it adds

**Security**
- `/data` is encrypted with AES-256, and app keys are kept in hardware
- Fraud guard: only the apps you choose can read SMS, notifications or the screen, draw over other apps, act as keyboard or install apps. Any other app loses the access again, usually within a second, see the [attack test](docs/SECURITY.md#attack-test)
- Permission manager: allow, deny, or allow but give empty data
- Antivirus that looks for known malware in apps and files every night, with no data sent from the phone. It does not find [anything new](docs/SECURITY.md#what-the-antivirus-can-and-cannot-find)
- Weekly check of the system files against a signed list
- Phone check: finds a proxy, a foreign private DNS server or an added root certificate, warns when one is new, and says when the web page engine is old
- Internet switch per app, app lock, camera and microphone block, block for USB devices plugged in while locked

**Phone**
- Automatic call recording inside the phone app, with a tab to play, cut and share the recordings. Check the law in your country before using it
- Warning for reported numbers, call filter, and number lookup on a website you choose, also on the call screen

**System**
- Kernel fixes for security, memory, display, USB, camera and deep sleep. With the screen on, reading from memory takes about a [quarter less time](notes/kernel-vince21.md)
- Hardware VP9 video, three power modes, battery limits per app, three-finger screenshot
- Sleep mode: Wi-Fi, Bluetooth and location go off at night, and what was on comes back in the morning
- A list of the devices on your hotspot, and sound from several apps at once
- Clock and status widgets on the home screen: next alarm, power mode, antivirus, free space
- Material 3 throughout: themed icons, and Vince, Contacts, Files, Calendar and other system apps take their colours from your [wallpaper](vendor/material-overlays). It starts in indigo, with its own wallpaper, logo and boot animation
- Apps choose files and folders with Material Files
- Encrypted backup of the settings of Vince that shows what is in a file before it is restored, a guide for the first steps, and a problem report that leaves personal data out and is sent only by you
- Unused system parts can be turned off, and the phone no longer buzzes while the brightness slider moves
- English and Turkish

The full list with causes and measurements is in [fixes](docs/FIXES.md).

## Google apps

The ROM has none and works without them. For the Play Store, flash NikGapps Core **right after the ROM, before the first start**. Later it is not possible without wiping the phone again. [How to](docs/INSTALL.md#google-apps)

## Status

| | |
|---|---|
| Works | Wi-Fi, hotspot, random MAC address, Bluetooth on/off, both cameras, 4K video, flashlight, sensors, encryption, keystore, and the features in the pictures |
| Not tested | Blocking a device on the hotspot, SIM calls, SMS and mobile data, recording of a real call, fingerprint, GPS fix, headset microphone, battery life |
| Does not work | Play Integrity, so contactless payment and some apps may refuse the phone |

> [!IMPORTANT]
> The base ROM is signed with public keys, so the build script asks for your own, see [security](docs/SECURITY.md). The base ROM itself was [compared with an official build](notes/base-rom.md).

## Install

Until there is a finished zip, you make one yourself:

1. Back up your files and the partitions that belong to your phone.
2. [Build](#build) the zip from the original ROM.
3. Flash it from OrangeFox, then the [Google apps](#google-apps) if you want them, and format data.

The [install guide](docs/INSTALL.md) has every step, and also how to [go back](docs/INSTALL.md#go-back) to your previous ROM or MIUI.

## Build

You need the original ROM zip of 19 August 2026. The [ROM scripts](rom) put the kernel, the phone app, the Vince app and the texts into it. Build those first; the README in each folder has its commands.

| Folder | |
|---|---|
| [`rom`](rom) | Turns the original zip into the patched one |
| [`kernel`](kernel) | Patches, config and build script |
| [`app`](app) | The Vince app |
| [`dialer`](dialer) | Patches for the phone app: call recording, caller warning, number lookup |
| [`calculator`](calculator), [`calendar`](calendar) | Patches for two apps of the ROM |
| [`folders`](folders) | Lets apps choose folders with Material Files |
| [`translations`](translations) | Turkish texts the ROM's apps lack |
| [`system`](system), [`vendor`](vendor) | Files added to the ROM |
| [`docs`](docs), [`notes`](notes) | Guides and working notes |

## Credits

- [imren0x](https://github.com/imren0x) and [Project-Nightcord](https://github.com/Project-Nightcord): the base ROM and its kernel
- [SHANDZIN and L1ghtzin](https://github.com/SHANDZIN/kernel_motorola_msm8953): the memory clock fix, from their kernel for the same chip
- [Mi-Thorium](https://github.com/Mi-Thorium): device and kernel work for MSM8953
- [LineageOS](https://lineageos.org) and the Android Open Source Project
- [CIP](https://www.cip-project.org) and the stable kernel maintainers: long-term kernel fixes. Every patch names its author
- Google: [Material Symbols](https://github.com/google/material-design-icons) (Apache-2.0)
- The authors of the [bundled apps](app/README.md#bundled-apps) and the [malware lists](app/README.md#malware-lists)

Want to help? See [contributing](docs/CONTRIBUTING.md).

This project is not affiliated with any of them or with Xiaomi. Please [report problems](https://github.com/bugragungoz/VinceOS/issues/new/choose) here, not to them. Most of the code and text was written with Claude and tested on a real phone.

## License

| | |
|---|---|
| `kernel` | [GPL-2.0](kernel/COPYING) |
| `translations/me.zhanghai.android.files.xml`, `translations/org.lineageos.etar.xml` | GPL-3.0, like the apps they belong to |
| `translations/app.grapheneos.camera.xml` | MIT, like the app |
| Everything else | [Apache-2.0](LICENSE) |

The original ROM, the bundled apps and the vendor files of Xiaomi, Qualcomm and others are not in this repo.
