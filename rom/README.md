# Patched ROM

`build.sh` takes the original ROM zip and writes one flashable zip with everything in this repo.

```
sudo apt install e2fsprogs brotli unzip zip qemu-user-static
rom/make-keys.sh ~/vince-keys
SIGN_KEYS=~/vince-keys rom/build.sh lineage-23.2-20260819-UNOFFICIAL-vince.zip boot-vince.img Dialer.apk Vince.apk translations-out out
```

`boot-vince.img` comes from [kernel](../kernel), `Dialer.apk` from [dialer](../dialer), `Vince.apk` from [app](../app), `translations-out` from [translations](../translations). Needs about 12 GB of free space, no root. It accepts only the 19 August 2026 build, SHA-256 `55856f4a47d82e3f59fba5f1d15cac65ee1c3b2a48a45cfe1c5e8f8776f58e72`.

| Partition | Change |
|---|---|
| vendor | `/data` encryption, Keymaster 3.0, Wi-Fi overlays, headset microphone in internet calls, GPS assistance, hardware VP9, data roaming off, [faster labelling at boot](../vendor/ueventd.rc), [power modes and vibration](../vendor/init.vince.power.rc), [three SELinux rules](../vendor/sepolicy.cil) |
| product | Dialer, Vince as a system app, the [apps](#apps) it opens, [Turkish texts](../translations), boot animation that ends when the phone is ready, [Shizuku at boot and link protection](../system/init.vince.rc) |
| odm | The compiled SELinux policy with the same three rules |
| boot | Kernel |

System and system_ext only get new [signatures](#signing). Recovery is not touched. `out/changed.txt` lists the hash of every changed file.

The zip loses the original signature, so signature checking in recovery must be off. The ROM and its vendor files have no license that allows redistribution. Share the script, not the zip. More about this in [distribution](../notes/distribution.md).

## Newer versions

`rom/check-updates.sh` compares the embedded apps, the WebView and the CIP kernel fixes with their sources and prints what is newer. It changes nothing. Run it once a month.

## WebView

The ROM has WebView 151. To put a newer one in, set `WEBVIEW`. This needs `apksigner` and `aapt2` from the Android build tools:

```
WEBVIEW=webview.apk rom/build.sh ...
```

Two kinds of files are accepted, and only if they are newer than the one in the ROM:

- `webview.apk` from the [LineageOS repository](https://github.com/LineageOS/android_external_chromium-webview_prebuilt_arm64). It is signed with Chromium's test key, which is public, so the signature proves nothing and the script compares the SHA-256. It knows 159.0.8154.80. For a later one, set `WEBVIEW_SHA` to the `oid sha256` that the repository shows for `webview.apk`.
- `product/app/webview/webview.apk` out of an official LineageOS build. That one has the LineageOS release key.

The script stops if `/product` has no room. The old compiled code of the WebView is removed, and Android makes it again.

## Signing

The ROM is signed with public keys, so anybody can make an app that the phone takes for a part of the system. `sign.sh` replaces these signatures with your own. `build.sh` stops without `SIGN_KEYS`; `PUBLIC_KEYS=1` leaves the public ones, for tests only.

`make-keys.sh` makes the keys. They have no password, because the Android tools cannot ask for one, so keep them on an encrypted disk.

```
rom/sign.sh DIR KEYS_DIR
```

`DIR` holds ext4 images (`system.img`, `system_ext.img`, `product.img`, `vendor.img`, `odm.img`) or folders with the same names, such as `files` from `december.sh`. Not all of them have to be there. The files are changed in place, so work on a copy. With `SIGN_KEYS=KEYS_DIR`, `build.sh` does this before it packs the zip.

`KEYS_DIR` holds `ROLE.pk8` (PKCS#8, DER, no password) and `ROLE.x509.pem` for `release`, `platform`, `media`, `shared`, `networkstack`, `bluetooth`, `sdk_sandbox`, `nfc` and `apex`. All APEX modules share the `apex` key, which must be RSA 4096. Keep the keys outside this repo and make a backup: without them the phone needs a full wipe for the next system.

| Signed again | |
|---|---|
| Apps | with the key of the same role. [`certs.txt`](certs.txt) says which old certificate has which role |
| APEX modules | the apps inside, the file system and the module itself. Apps with a certificate of their own get the `release` key |
| `*mac_permissions.xml`, `otacerts.zip` | the old certificates are replaced |

- Apps signed by anybody else stay as they are, for example Vince. The patched dialer still has the signing block of the stock one, so its content does not match; it gets the `shared` key like the stock dialer. Unsigned apps are an error, so sign Vince and the [translations](../translations) first.
- `com.android.apex.cts.shim` stays as it is, because Android checks its hash.
- Mode, owner, label and date of every file stay. If a bigger signature does not fit, the app is signed with v1 and v3, or with v3 alone. Android 9 and later reads v3.
- At the end everything is read again and verified. `signed.txt` lists what was signed with which key, what was kept, and which apps have a smaller signature.
- The test phone was signed by hand, and there every module app with a certificate of its own has its own new key. `sign.sh` gives them the `release` key, so do not use its output on that phone without a data wipe.
- Not changed: recovery with its own `otacerts.zip`, and `ro.build.version.incremental`. A phone that comes from the public keys needs a new value there, see [status](../notes/STATUS.md#signing-keys).

`avbtool` is not in Ubuntu. It is one file from Android:

```
sudo apt install apksigner zipalign openssl
curl "https://android.googlesource.com/platform/external/avb/+/refs/tags/android-16.0.0_r4/avbtool.py?format=TEXT" | base64 -d > avbtool
sudo install -m 755 avbtool /usr/local/bin/avbtool
```

## December patches

`december.sh` collects the files with the December 2026 security patches from two official LineageOS builds and compiles what depends on them:

```
sudo rom/december.sh ROM.zip AUGUST.zip DECEMBER.zip PHONE.zip out
sudo rom/sign.sh out/files KEYS_DIR
```

`december.sh` also needs `erofs-utils` and `binutils`, and about 20 GB of free space.

Give the folder to `build.sh` and it puts the files into the zip:

```
DECEMBER=out SIGN_KEYS=KEYS_DIR rom/build.sh ...
```

`SIGN_KEYS` is required, because the ROM and the December files are signed with different platform keys. Every file keeps the mode, owner and label it has in the ROM. The security patch date still says August, see [status](../notes/STATUS.md#open).

The script expects the builds of 23 December 2026. For newer ones set `DECEMBER_SHA` and `PHONE_SHA` to the SHA-256 on the download page. The builds of 30 December were tried: they give exactly the same files, so there is no reason to switch.

`PHONE.zip` is optional: the December build is for a tablet and says so in its texts. Apps whose code is the same in the phone build are taken from there, `out/phone.txt` lists them. Nothing else comes from it, because it is made for a newer processor.

The December files went onto the test phone on 30 December 2026. They were made with these steps, but signed and mixed with the phone build by hand. Steps and limits: [notes](../notes/december-patches.md), what was kept and checked: [status](../notes/STATUS.md).

## Apps

`apps.sh` downloads the apps that Vince opens (Shizuqu, SD Maid, a file manager, a camera, an infrared remote, VLC and LocalSend) from their authors and checks the SHA-256:

```
rom/apps.sh apps
APPS=apps LAUNCHER_OVERLAY=vince.launcher.hide.apk rom/build.sh ...
```

They go to `/product/app` unchanged, about 215 MB. Shizuqu, Material Files and VLC keep their libraries compressed, so these are unpacked next to the APK. A newer release from the same author installs over them like any update. The [overlay](../vendor/launcher-overlay) takes the icons of Shizuqu, SD Maid and the old file manager off the home screen (Material Files replaces it; the system file picker stays) and fills the first home screen, which has gaps in the original ROM; sign it first. Without `APPS` the zip has none of them, and the links in Vince lead to the download pages.

These are ordinary system apps without extra rights. Shizuqu gets its shell rights from the [start script](../system/shizuku.sh).

## Wallpaper

`WALLPAPER_OVERLAY=vince.wallpaper.apk` replaces the default wallpaper with the one in the [overlay](../vendor/wallpaper-overlay). It was made for this ROM. The file must be signed.

## Material 3 colours

`MATERIAL_OVERLAYS=folder` adds the [overlays](../vendor/material-overlays) that give older system apps the wallpaper colours. Their APKs must be signed.

## Patched apps

`PATCHED=folder` replaces apps of the ROM with patched ones. The folder may hold:

| File | Made with | Key |
|---|---|---|
| `ExactCalculator.apk` | [calculator](../calculator) | `release` |
| `Etar.apk` | [calendar](../calendar) | `release` |
| `Launcher3QuickStep.apk`, `SystemUI.apk` | the changes in [source/patches](source/patches), made by hand in the smali code of the ROM's own files | `release`, `platform` |

It needs `SIGN_KEYS`, and the apps must be signed with these keys. `sign.sh` keeps such a signature; the check only finds a mistaken file early. The script stops if one has another key or was made from another version than the one in the ROM. With `DECEMBER` that is the December version.

## Folder picker

`FOLDERS=VinceFolders.apk` adds the [folder picker](../folders). It needs `SIGN_KEYS`, and the APK must be signed with their `platform` key. Test build of 31 December 2026: the file in the image is byte for byte the one given.

## Random MAC address

`WIFI_OVERLAY=vince.wifi.mac.apk` adds the [overlay](../vendor/wifi-overlay) that gives every Wi-Fi network its own random MAC address. The file must be signed. The script refuses it with a kernel older than `vince14`, because Wi-Fi would not connect.

## List of system files

Vince compares the phone with `/product/etc/vince/system.sum`, a list signed with its own key (`system.sig`). Make it on the started phone after every change of the ROM, and only when you know that the phone is clean:

    rom/filelist.sh OUT_DIR KEY.p12 PASSWORD_FILE

If `OUT_DIR` has the list of the last write, the script shows everything that changed since then. Only the files you wrote yourself may appear. Then write both files to `/product/etc/vince` from recovery, mode 644, label `system_file`. Without them Vince leaves the check out. `rom/build.sh` does not make the list, because the shell user cannot read every file and only the phone shows which ones.

## Tested

On 30 December 2026 on Ubuntu 24.04, with throw-away keys. The first tests had no access to our ROM zip, so the official `Mi8937` build of 18 August stood in for it, signed with the published AOSP keys first.

| Checked | Result |
|---|---|
| `sign.sh` on all five images, RSA 2048 and RSA 4096 keys, 3 to 4 minutes | 191 apps, 35 APEX modules with 26 apps inside, two `mac_permissions.xml` and `otacerts.zip` signed, every signature verifies |
| Search for the bytes of the published keys in every file, APEX modules unpacked | 196 files before, only the CTS shim after |
| Mode, owner, label and date of all 10,765 files and folders, content of all others | unchanged |
| `/vendor` with 6 free blocks and an APEX with none | fits, with smaller signatures |
| Foreign app, second run, unsigned app, wrong, published, missing or repeated keys | kept, nothing to do, refused |
| `december.sh` with and without the phone build, then `sign.sh` on the result | 251 files, only 21 apps differ. "tablet" is gone where a phone build does not have it either |
| `sign.sh` on `system`, `system_ext`, `product` and `vendor` of our own ROM zip, 2 minutes | 187 apps, 35 APEX modules with 26 apps inside, two `mac_permissions.xml` and `otacerts.zip` signed; only `EuiccGoogle` keeps its own key |
| WebView 159.0.8154.80 into `/product`; wrong hash, wrong signer, not newer, no room | written, refused |
| `build.sh` from start to end with `DECEMBER`, `WIFI_OVERLAY` and `SIGN_KEYS`, 3 minutes | 1.14 GB zip. Unpacked and compared with the images of the test phone: no unexpected file, mode, owner or label |
| `build.sh` with `APPS`, `LAUNCHER_OVERLAY`, `WIFI_OVERLAY` and `SIGN_KEYS`, without the December files | built; every app is the same as the download, mode and label right |
| `build.sh` with every option and the 7 apps, kernel `vince20` and Vince 6.12, on 1 January 2027, under 6 minutes | 1.22 GB zip. `system` and `product` unpacked again from it: the same hashes as before packing, `e2fsck` clean, every app the same as the download, mode and label right. `product` has 680 MB free without the Google apps; the test phone with them has 382 |

The scripts in [`test`](test) run on GitHub with every change here: the recipe for a source tree on small made-up projects, the overlays made by both ways, the code added to three apps, the placeholders of the Turkish texts, the links between the documents, and single steps of the scripts above. `device-smoke.sh` compares a started phone with this repository and runs only on a computer with the phone.

Not tested: flashing the zip, our own keys, and whether Android accepts the new APEX modules at startup.

## From source

[`source`](source) has the same changes as patches for a full build. Nobody has built it yet.
