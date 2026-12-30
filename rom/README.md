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

System, system_ext and recovery are not touched, unless the build is signed (below). `out/changed.txt` lists the hash of every changed file.

The zip loses the original signature, so signature checking in recovery must be off. The ROM and its vendor files have no license that allows redistribution. Share the script, not the zip, unless the authors agree.

## WebView

The ROM has WebView 151. To put a newer one in, set `WEBVIEW`:

```
WEBVIEW=webview.apk rom/build.sh ...
```

Two kinds of files are accepted, and only if they are newer than the one in the ROM:

- `webview.apk` from the [LineageOS repository](https://github.com/LineageOS/android_external_chromium-webview_prebuilt_arm64). It is signed with Chromium's test key, which is public, so the signature proves nothing and the script compares the SHA-256. It knows 159.0.8154.80. For a later one, set `WEBVIEW_SHA` to the `oid sha256` that the repository shows for `webview.apk`.
- `product/app/webview/webview.apk` out of an official LineageOS build. That one has the LineageOS release key.

The script stops if `/product` has no room. The old compiled code of the WebView is removed, and Android makes it again.

## Signing

The ROM is signed with public keys, so anybody can make an app that the phone takes for a part of the system. `sign.sh` replaces these signatures with your own:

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

- Apps signed by anybody else stay as they are, for example Vince and the dialer. Unsigned apps are an error, so sign Vince, the dialer and the [translations](../translations) first.
- `com.android.apex.cts.shim` stays as it is, because Android checks its hash.
- Mode, owner, label and date of every file stay. If a bigger signature does not fit, the app is signed with v1 and v3, or with v3 alone. Android 9 and later reads v3.
- At the end everything is read again and verified. `signed.txt` lists what was signed with which key, what was kept, and which apps have a smaller signature.
- Not changed: recovery with its own `otacerts.zip`, and `ro.build.version.incremental`. A phone that comes from the public keys needs a new value there, see [status](../notes/STATUS.md#signing-keys).

`avbtool` is not in Ubuntu. It is one file from Android:

```
sudo apt install apksigner zipalign aapt openssl
curl "https://android.googlesource.com/platform/external/avb/+/refs/tags/android-16.0.0_r4/avbtool.py?format=TEXT" | base64 -d > avbtool
```

## December patches

`december.sh` collects the files with the December 2026 security patches from two official LineageOS builds and compiles what depends on them:

```
sudo rom/december.sh ROM.zip AUGUST.zip DECEMBER.zip PHONE.zip out
sudo rom/sign.sh out/files KEYS_DIR
```

It writes files, not a zip. They still have to be copied into the images. `PHONE.zip` is optional: the December build is for a tablet and says so in its texts. Apps whose code is the same in the phone build are taken from there, `out/phone.txt` lists them. Nothing else comes from it, because it is made for a newer processor.

The files of 30 December 2026 on the test phone were made with these steps, but signed and mixed with the phone build by hand. Steps and limits: [notes](../notes/gta4xl-december.md), what was kept and checked: [status](../notes/STATUS.md).

## From source

[`source`](source) has the same changes as patches for a full build. Nobody has built it yet.
