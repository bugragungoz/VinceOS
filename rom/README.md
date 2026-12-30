# Patched ROM

`build.sh` takes the original ROM zip and writes one flashable zip with everything in this repo.

```
sudo apt install e2fsprogs brotli unzip zip qemu-user-static
rom/build.sh lineage-23.2-20260819-UNOFFICIAL-vince.zip boot-vince.img Dialer.apk Vince.apk translations-out out
```

`boot-vince.img` comes from [kernel](../kernel), `Dialer.apk` from [dialer](../dialer), `Vince.apk` from [app](../app), `translations-out` from [translations](../translations). Needs about 5 GB of free space, no root. It accepts only the 19 August 2026 build, SHA-256 `55856f4a47d82e3f59fba5f1d15cac65ee1c3b2a48a45cfe1c5e8f8776f58e72`.

| Partition | Change |
|---|---|
| vendor | `/data` encryption, Keymaster 3.0, Wi-Fi overlays, headset microphone in internet calls, GPS assistance, hardware VP9, data roaming off, [faster labelling at boot](../vendor/ueventd.rc), [power modes and vibration](../vendor/init.vince.power.rc), [two SELinux rules](../vendor/sepolicy.cil) |
| product | Dialer, Vince as a system app, [Turkish texts](../translations), boot animation that ends when the phone is ready, [Shizuku at boot and link protection](../system/init.vince.rc) |
| odm | The compiled SELinux policy with the same two rules |
| boot | Kernel |

System, system_ext and recovery are not touched. `out/changed.txt` lists the hash of every changed file.

The zip loses the original signature, so signature checking in recovery must be off. The ROM and its vendor files have no license that allows redistribution. Share the script, not the zip, unless the authors agree.

## December patches

`december.sh` collects the files with the December 2026 security patches from two official LineageOS builds and compiles what depends on them. It writes files, not a zip, and they must be signed before use. The result runs on the test phone since 30 December 2026. Steps and limits: [notes](../notes/gta4xl-december.md), what was kept and checked: [status](../notes/STATUS.md).

## From source

[`source`](source) has the same changes as patches for a full build. Nobody has built it yet.
