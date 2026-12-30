# ROM from source

Draft. The patches apply to the pinned commits, but nothing here has been built or tested on the phone.

The reason to do this is the keys: the current ROM is signed with keys that anyone can download. The build machine never needs ours. It builds with test keys, and the result is signed at home.

`apply.sh` puts the fixes from [`rom/build.sh`](../build.sh) into the sources:

| Project | Change |
|---|---|
| mithorium-common | Keymaster 3.0 only, 5 GHz Wi-Fi overlay in its own folder, headset microphone in internet calls |
| vince | `/data` encryption, [power modes](../../vendor/init.vince.power.rc), [Shizuku at boot](../../system/init.vince.rc) |
| kernel | Everything in [kernel/patches](../../kernel/patches) |

Not included: the patched [Dialer](../../dialer). It is made from the finished APK, so it comes after the build, see below.

## On the build machine

Ubuntu 24.04 x86-64, 64 GB RAM, 600 GB disk, 16 threads or more. Expect about 3 hours for a build on 16 threads, plus the download. Set up the [LineageOS build packages](https://wiki.lineageos.org/devices/FP5/build/) and `repo` first.

```
mkdir lineage && cd lineage
repo init -u https://github.com/LineageOS/android.git -b lineage-23.2 --git-lfs --depth=1
mkdir -p .repo/local_manifests
cp ~/vince-lineage/notes/source/vince.xml .repo/local_manifests/
repo sync -c -j8 --no-tags
```

One more patch comes from the ROM's builder and lets old Qualcomm modules find the kernel headers:

```
git clone https://github.com/Project-Nightcord/manifesto ~/manifesto
git -C ~/manifesto checkout c0db5b0b0c9152306ab396e58b6e13c1b16812b8
git -C build/make apply ~/manifesto/build/make/*.patch
```

Then:

```
~/vince-lineage/rom/source/apply.sh .
source build/envsetup.sh
breakfast vince user
m target-files-package otatools-package
```

Download `lineage_vince-target_files*.zip` and `otatools.zip` from `out/`, then delete the machine. Do not flash this unsigned state: test keys are public too.

## At home

1. Make the keys once, on the home computer, and keep a backup offline: [Signing Builds](https://wiki.lineageos.org/signing_builds), "Generating keys manually". The APEX keys are needed as well.
2. Unpack `otatools.zip`, add its `bin` folder to `PATH` and run the two commands from the same page, `sign_target_files_apks` and `ota_from_target_files`.
3. Check that the certificate is ours: `unzip -p signed-ota_update.zip META-INF/com/android/otacert | openssl x509 -noout -fingerprint -sha256`. It must not start with `6F:C7:FA:AD`, the public key of the current ROM.

## On the phone

- Back up first. New keys and encryption both need **Format Data**.
- Use the recovery from the same build, so that it formats `/data` with encryption.
- Then check `mount | grep ' /data '`, the hardware keystore, Wi-Fi at 5 GHz and Shizuku at boot, and turn on fs-verity as in [FIXES](../../docs/FIXES.md).
- For the patched Dialer, run `dialer/build.sh` on the signed `Dialer.apk` from this build and install it as in [dialer](../../dialer). Its patches were made for the ROM of 19 August 2026 and may need new line positions.

## Open

- `lineage-23.2` is not pinned, so a later sync can bring changes that break the build. After the first good build, save the result of `repo manifest -r`.
- The device tree sets a Pixel 2 build fingerprint, like the current ROM. Keep or remove it: owner's choice.
- The device tree is pinned to 25 August 2026. A later commit needs a repository that is not public.
