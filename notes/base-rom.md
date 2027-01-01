# Can the base ROM be trusted?

Checked on 2 January 2027. **Nothing was found that does not belong there.** This is strong evidence, not a proof: the closed files of Xiaomi and Qualcomm cannot be read like source code.

The original zip (`55856f4a…`) was compared with the official LineageOS build for `Mi8937` of 18 August 2026, one day older. LineageOS builds that one on its own servers from the same branch, and from device code of the same family.

| Partition | Same, byte for byte | Different | Only in the base ROM |
|---|---|---|---|
| `system` | 2342 | 343 | 4 |
| `system_ext` | 3717 | 133 | 5 |
| `product` | 427 | 56 | 21 overlays with the name of the phone |
| `vendor` and `odm` | 693 | 580 | 440 |

## The files that differ

- **The core of Android is the same.** `framework.jar` and `services.jar` have the same code. Many of the other files differ only in the signature, pictures or a build number.
- **13 files of Java code differ.** In the home screen, system interface and wallpaper picker the new names and texts are those of Android itself: the builder removes other unused parts in a `user` build. The others are Qualcomm's parts for telephony in another version. None of them has a new web address, a command or a hidden way to load code.
- **Programs and libraries:** the official build is a `userdebug` one, which has more tools for developers. The base ROM is a `user` build, which has fewer. A search of the readable text in all of them found no web address or command that the official ones lack. Their machine code was not read.
- **The four extra files in `system`** are the support for eSIM and two settings files. The five in `system_ext` are a service of Qualcomm.
- **`vendor`:** of 1712 files, 700 are in the official build and 660 in the public repositories of the makers. 352 are built from source for this phone. Four closed apps differ only in the signature. No start script names a program without a known origin.
- **SELinux:** no process is exempt.
- **The zip itself** writes the system partitions and the kernel, nothing else. It does not touch the modem, recovery or boot loader. `/vendor/bin/install-recovery.sh` is from Android and puts LineageOS' recovery back.

## What is wrong with it

- **Its signing keys are public.** Whoever has them can make an app that the phone takes for a part of the system. `rom/build.sh` therefore refuses to work without [your own keys](../rom/README.md#signing).
- **Its patches are from August 2026.**
- **Nobody else can build the same file.** The compiled code for faster starts (`.odex`) was not compared. `rom/december.sh` and a build from source make it again.

A build from [source](../rom/source) needs no trust in the zip at all: Android comes from LineageOS at fixed commits, and only the closed files and the kernel come from the makers' repositories.
