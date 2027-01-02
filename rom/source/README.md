# ROM from source

A recipe for a complete LineageOS 23.2 for `vince` with everything from this repo. **Nobody has built it yet**, and nothing here is tested on the phone. What was checked is [below](#checked). The steps for the first build, from the server to the way back, are in [build day](../../notes/build-day.md).

There are two reasons to do this. The current ROM is signed with keys that anyone can download, and its security patches are from August 2026; this one has those of December (level 2026-12-01). The build machine never needs our keys: it builds with test keys, and the result is signed at home.

| File | |
|---|---|
| [`vince.xml`](../../notes/source/vince.xml) | Device tree, kernel and vendor files, each at a fixed commit |
| `save.sh` | Copies the sources that only the makers of the base ROM publish, in case they disappear |
| `pins.xml` | Every LineageOS project at the commit of the official builds of 30 December 2026. `pins.sh` makes it |
| `patches` | Changes in existing projects: encryption, Keymaster 3.0, Wi-Fi overlay folder, headset microphone, hardware VP9, GPS assistance, device permissions, data roaming, app drawer, vibration of notifications and of the brightness slider, SELinux policy of a `user` build, and 20 [fixes for Android itself](../../notes/other-roms.md#fixes-from-lunaris) |
| `vendor-vince` | Goes to `vendor/vince`: Vince and the [apps](../README.md#apps) it opens as system apps, the [folder picker](../../folders), power modes, Shizuku at boot, overlays, Turkish texts, SELinux rules, kernel options |
| `apply.sh` | Puts all of this and the [kernel patches](../../kernel/patches) into the tree |
| `check.sh` | Checks that the patches fit the pinned commits |
| `sign-build.sh` | Signs the result with your keys |
| `add-list.sh` | Puts the signed [list of system files](../README.md#list-of-system-files) into the zip, see [the steps](../../notes/distribution.md#before-the-first-zip) |
| `check-zip.sh` | Checks the finished zip before the phone is wiped |

The patched [dialer](../../dialer), [calculator](../../calculator) and [calendar](../../calendar) are made from the finished APKs, so they come in at the signing step.

## Machine

Ubuntu 24.04 x86-64 with 64 GB RAM and 400 GB of disk, as [Google](https://source.android.com/docs/setup/start/requirements) and [LineageOS](https://wiki.lineageos.org/devices/FP5/build/) ask. One [builder](https://github.com/ishwarchandra-dev/lineage-23-amogus_doha) of 23.2 used 200 GB for the sources and 120 GB for the result and needed 2 h 51 min on 16 threads. Google names 6 hours for 6 cores. The download comes on top.

**Google Colab Pro cannot do it.** A runtime has about 226 GB of disk, often 2 CPU cores (about 23 hours for this build) and normally ends after 12 hours, with everything on it. Google Drive is too slow and does not keep links and file modes. The kernel alone fits, and the `kernel` workflow builds that already.

A rented server with 16 cores, 64 GB and enough disk works, for example a [Hetzner CCX53](https://www.hetzner.com/cloud/general-purpose/) (32 cores, 128 GB, 600 GB; EUR 0.73 per hour before tax on 28 December 2026). It costs money until it is deleted, not only while it runs.

## On the build machine

Install the [LineageOS build packages](https://wiki.lineageos.org/devices/FP5/build/) and `repo`. Work inside `tmux`, so that a lost connection does not stop anything; `tmux attach` brings it back.

```
git clone <this repo> ~/VinceOS
mkdir ~/lineage && cd ~/lineage
repo init -u https://github.com/LineageOS/android.git -b 34807ee765957d43e81407d7f8cf03fdf77f7009 --git-lfs --depth=1
mkdir -p .repo/local_manifests
cp ~/VinceOS/notes/source/vince.xml ~/VinceOS/rom/source/pins.xml .repo/local_manifests/
repo sync -c -j8 --no-tags
```

Copy the signed `Vince.apk` to the machine; it needs no key for that. Then:

```
~/VinceOS/rom/apps.sh ~/apps
~/VinceOS/rom/source/apply.sh . ~/apps ~/Vince.apk
export USE_CCACHE=1 CCACHE_EXEC=$(command -v ccache); ccache -M 50G
source build/envsetup.sh
breakfast vince user
m target-files-package otatools-package
```

Every step can be repeated. After a stop, `repo sync`, `apply.sh` and `m` go on where they were; run `source` and `breakfast` again in a new shell. If the machine runs out of memory, use `m -j8`. If only the boot animation changed, delete `out/soong/.intermediates/vendor/lineage/bootanimation` first: the build does not notice it.

Download two files and check them before you delete the machine:

```
find out -name 'lineage_vince-target_files*.zip' -o -name otatools.zip
```

Do not flash this state: test keys are public too.

## At home

`KEYS_DIR` is the folder of [`rom/sign.sh`](../README.md#signing). About 25 GB of free space is needed next to `vince.zip`, also for temporary files.

```
unzip -q otatools.zip -d otatools
mkdir stock patched
for a in priv-app/Dialer/Dialer app/ExactCalculator/ExactCalculator app/Etar/Etar; do unzip -p lineage_vince-target_files.zip PRODUCT/$a.apk > stock/${a##*/}.apk; done
dialer/build.sh stock/Dialer.apk SMALI_DIR patched/Dialer.apk
calculator/build.sh stock/ExactCalculator.apk SMALI_DIR patched/ExactCalculator.apk
calendar/build.sh stock/Etar.apk SMALI_DIR patched/Etar.apk
PATCHED=patched rom/source/sign-build.sh lineage_vince-target_files.zip otatools KEYS_DIR vince.zip
```

The three `build.sh` need the [tools of the dialer](../../dialer/README.md#build). They stop if a patch does not fit. `patched` may hold any of the three apps; without `PATCHED` the stock ones stay.

## On the phone

- Back up first. New keys and encryption both need **Format Data**.
- Keep OrangeFox and leave "update recovery" in the system update settings off. `sign-build.sh` also writes `vince-recovery.img`, a recovery that accepts zips with your key; it was never tried and is not needed.
- Then check `mount | grep ' /data '`, the hardware keystore, calls, camera, Wi-Fi at 5 GHz and Shizuku at boot, and turn on fs-verity as in [FIXES](../../docs/FIXES.md).

## Newer patches

Take `product/etc/build-manifest.xml` out of a newer official 23.2 build and use the `android` commit in it for `repo init`. Then, before the local manifests are in place:

```
rom/source/pins.sh ~/lineage build-manifest.xml > rom/source/pins.xml
```

`apply.sh` stops if a patch no longer fits. `check.sh` finds that out without a synced tree; the `rom` workflow runs it after every change here.

## Checked

On 30 December 2026:

| | |
|---|---|
| All 305 pinned LineageOS commits and all from `vince.xml` | exist |
| `repo` reads the three manifests together | 1183 projects |
| The changed projects synced, `apply.sh` run twice | every patch applies, the second run changes nothing |
| `Android.bp` | accepted by Soong's own test setup with all files in place |
| `config.fs` | accepted by Android's generator |
| SELinux rules | macros expand; the same rules compile against the ROM's policy in `build.sh` |

On 31 December 2026, with the build files of all 1183 projects:

| | |
|---|---|
| All 859 AOSP projects | can be fetched at the tag |
| `breakfast vince user` | passes |
| Packages and copied files of the product | all exist |
| SELinux policy of a `user` build, with neverallow rules | compiles |
| HAL versions | allowed by the framework matrix |
| `sign-build.sh` | with Android's own signing code and a small fake build: right keys for every app, module and `mac_permissions.xml` |

Not checked: a full sync, a complete compile, linking, the real size of the images, signing a real build. The code of the device compiles file by file. More in [build day](../../notes/build-day.md#is-it-ready).

## Open

- The device tree sets a Pixel 2 build fingerprint, like the current ROM. It stays (owner, 2 January 2027).
- The device tree is pinned to 25 August 2026. A later commit needs a repository that is not public.
