<h1 align="center">vince-lineage</h1>

<p align="center"><b>LineageOS 23.2 (Android 16) for the Xiaomi Redmi 5 Plus / Redmi Note 5, with working encryption, a patched kernel and a few tools built in.</b></p>

<p align="center">
  <a href="docs/INSTALL.md">Install</a> ·
  <a href="docs/FIXES.md">What was broken</a> ·
  <a href="docs/BANKING.md">Banking apps</a> ·
  <a href="kernel">Kernel</a>
</p>

The base is a community LineageOS build for `vince`. It runs well, but it shipped with data encryption turned off, a broken hardware keystore and a few kernel bugs. This repo fixes those and packs the result into one flashable zip.

> [!WARNING]
> Installing wipes the phone and needs an unlocked bootloader. Tested on a single 4 GB phone. Not affiliated with LineageOS or Xiaomi, and you use it at your own risk.

## Features

- **Real encryption.** Files on `/data` are encrypted with AES-256. The original build left them readable from recovery.
- **Hardware keystore.** Fixed, Garanti BBVA did not open without it.
- **Kernel.** 27 patches on Linux 4.19: security, memory, display, USB, camera and deep sleep.
- **Call recording.** Automatic, inside the phone app. The other side hears nothing. Check the law in your country before using it.
- **Call warnings.** Numbers you listed or looked up before show a warning while ringing, and one tap searches for complaints about an unknown number.
- **Security page.** Checks the phone, blocks the camera, the microphone or USB while locked, and flags apps with the permissions that banking trojans use.
- **Permission manager.** Per app: allow, deny, or allow but give empty data.
- **Fraud guard.** Only the apps you choose can read SMS, notifications or the screen. Any other app loses the access within a second or two, even if someone talks you into granting it.
- **[Vince app](app).** Power modes, battery limits per app, app lock, three-finger screenshot, internet switch per app, hidden settings, switches for system parts few people need.

No root and nothing that fakes Play Integrity or the phone's model.

## Status

| | |
|---|---|
| Works | Wi-Fi, Bluetooth on/off, both cameras, 4K video, sensors, encryption, keystore |
| Not tested yet | SIM calls, SMS and mobile data, fingerprint, GPS fix, battery life |
| Does not work | Play Integrity, so do not expect contactless payment with Google Wallet |
| Security patch | August 2026 |

> [!IMPORTANT]
> The base ROM is signed with keys that are public. Do not install apps from sources you do not trust, see [why](docs/FIXES.md#still-open).

## Build

```
kernel/build.sh --source msm-4.19 --rom-boot boot.img --mkbootimg mkbootimg
dialer/build.sh Dialer.apk SMALI_DIR vince-dialer.apk
translations/build.sh android.jar translations-out
rom/build.sh lineage-23.2-20260819-UNOFFICIAL-vince.zip boot-vince.img vince-dialer.apk vince.apk translations-out out
```

Each folder has its own short README. To remove apps you do not need, [adbDebloat](https://github.com/bugragungoz/adbDebloat) does it safely and can undo it.

## Credits

ROM and kernel by [imren0x](https://github.com/imren0x) and [Project-Nightcord](https://github.com/Project-Nightcord), device work by [Mi-Thorium](https://github.com/Mi-Thorium), on top of [LineageOS](https://lineageos.org). Please report problems here, not to them.

Kernel files are GPL-2.0, the rest is Apache-2.0. Vendor files belong to Xiaomi, Qualcomm and their owners and are not included.

> [!NOTE]
> Most of the code and text here was written with Claude and tested on my own phone.
