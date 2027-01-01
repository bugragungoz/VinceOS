# Build day

Steps for the first full build from [`rom/source`](../rom/source), signing at home, data wipe and first flash. Written on 31 December 2026.

**Never tried** marks a step nobody has done with this recipe. Nothing here was tested on the phone.

These steps write only to `boot`, `system` and `cust` (the two parts of `super`), `oem` (used as `/metadata`) and `userdata`. They never write to recovery, bootloader, modem or `persist`, never need EDL mode and never lock the bootloader.

## Is it ready?

Ready to try. Two errors that would have stopped every build and three in the signing script are fixed. What is left can only be found by compiling.

### Fixed on this branch

| Error | When it would have shown |
|---|---|
| Two `BoardConfig.mk` for `vince`; ours is now `BoardConfigVince.mk` | `breakfast`, after the download |
| The device tree uses the SELinux type `vendor_sensors_dbg_prop`, which only `userdebug` and `eng` builds have; ours is `user` | during `m`, at the vendor policy |
| `sign-build.sh` and `pins.sh` were not executable | at home |
| `sign-build.sh` stopped because the build does not name `avbtool` | at home |
| The zip could be flashed on `mido`, `ysl` and other phones of the family, which our kernel options and overlays do not fit. Now only `vince` | never by itself; `check-zip.sh` looks for it |
| `sign-build.sh` left the public platform key in `mac_permissions.xml` | at home; its own check stops there |

### Open, by severity

**High: can stop the build or the first start**

1. Most code was not compiled. About 230 C and C++ files of the device were, each by itself, without linking (see the table). Linking, Java, Kotlin and Rust, among them the patched SystemUI and Launcher3, and the camera service were not. An error there appears after minutes or hours. Keep the machine until the zip is checked.
2. The analysis of the build (`m nothing`) passed only on a reduced tree: 16 GB of memory are not enough for the complete one. Left out were mainly tests, apps and large projects that have nothing to do with the device, and one check (dexpreopt) was off because of that. On the complete tree it got as far as: every module finds the modules it needs. The server does the rest in the first half hour.
3. The first start with encryption, Keymaster 3.0 and new keys from a build was never seen. On the phone the same settings were made by hand.
4. The old state can come back only from the raw images made before the wipe. Restoring them was never tried.

**Medium: something may not work**

5. Bluetooth. The maintainer of the sister device had a 23.2 build in January 2026 whose [Bluetooth failed because of signing](https://t.me/mi_msm8937/1152). The cause was not published. `sign-build.sh` gives Bluetooth its own key everywhere; test it first.
6. The patched dialer, calculator and calendar are put in at signing. The patches fit the apps of the official 23.2 build of 30 December, which has the same sources as ours, but the apps of our own build may differ. If one does not fit, its `build.sh` stops; leave that file out of `patched`.
7. A restore of a Vince backup after a data wipe was never tried.
8. The list of system files (`system.sum`) does not match a new build. Vince leaves the check out until there is a new list.

**Low**

9. The size of the images is an estimate, with about 310 MB to spare, see [below](#size). If they do not fit, the build stops with a clear message.
10. The device tree sets a Pixel 2 fingerprint. The owner decided on 2 January 2027 to keep it. Without it Google will probably call the phone uncertified, and the Play Store may refuse the account until the owner registers the phone with Google.

### Checked without a build

| | |
|---|---|
| 324 pinned commits and all 859 AOSP projects at `android-16.0.0_r4` | all can be fetched |
| `repo init` as documented, `repo sync` of the 7 changed projects, `apply.sh` twice | every patch fits. The kernel patches were checked again on 1 January 2027: all 189 fit the pinned commit |
| `breakfast vince user` with the build files of all 1183 projects | passes |
| `m nothing` on a reduced tree, with missing modules allowed | passes, with all `Android.mk` files of the device, sound, display, media and the vendor files |
| Dry run of `m target-files-package otatools-package` on that tree | 43976 steps up to the finished file; the 20 files it misses come from the parts left out |
| Code of the device compiled with clang r563880c and the flags of Soong: sound, display, media, GPS, fingerprint, power, health, USB, vibrator, lights, memtrack, `dumpstate`, `fastboot`, `libinit`, camera shim | every file compiles |
| 48 app overlays of this repo with `aapt2` | compile, no text is lost |
| 1926 packages of the product | all have a module |
| 776 files that the product copies | all exist |
| SELinux: platform, `system_ext` and the whole policy with neverallow rules, as a `user` build | compiles, no permissive domain, no unknown type in the label files |
| HAL versions of the device against the framework matrix of its level (7) | all allowed, Keymaster 3.0 too |
| The 7 downloaded apps against Android's check for signed APKs | pass |
| The kernel built with the command line of LineageOS, its old GNU tools and the settings files of the device tree, on 1 January 2027 | compiles. Every setting is the same as in the kernel on the phone, and the image differs by 103 bytes in size. `kernel/rom-build.sh` repeats it |
| The six patched Java and Kotlin files of SystemUI and Launcher3, each by itself, with and without the patch | the patches add no error. Without the rest of the tree some type errors can stay hidden |
| Turning the `.p12` keys into the layout of the signing scripts | all nine pairs fit |
| `check-zip.sh` on two real zips of this kind | finds what is wrong with them for us, and nothing else |
| Dialer, calculator and calendar patches on the apps of the official build of 30 December | all fit and compile |
| `sign.sh`, and `sign-build.sh` with Android's own signing code, small synthetic images and throw-away keys | every app, module and `mac_permissions.xml` gets the right key |

Not covered by the signing test: building the images again, `ota_from_target_files` and the real keys.

### Size

The partitions together may have 3753 MB. The figures come from the official 23.2 build of 30 December for `gta4xl`, a tablet with the same processor type:

| | MB | |
|---|---|---|
| `system` | 1104 | 1156 in that build, with our free space of 42 instead of 94 |
| `system_ext` | 487 | 539, changed the same way |
| `product` | 1400 | 545 in use, about 225 for our apps, 629 kept free |
| `vendor`, `odm` | below 450 | all vendor files of the device tree, more than one phone gets |
| Sum | 3440 | |

## Time and disk

Order the day so that the phone is wiped only after the zip is checked. With 16 cores or more, signing and flashing can follow in the evening; with a slow line at home, plan two days.

| Step | Time | Disk | Basis |
|---|---|---|---|
| Set up the server | 15 min | 5 GB | guess |
| `repo sync` | 0.5 to 2 h | 150 to 200 GB | one 23.2 builder: 200 GB. Time depends on the line, guess |
| `apps.sh`, `apply.sh` | 5 min | 1 GB | measured here: under 2 min |
| `m nothing` | 10 to 30 min | 5 GB | guess. Needs 25 to 40 GB of memory |
| `m` | 16 threads: 3 h. 32 threads: 1.5 to 2 h. 6 cores: 6 h | 120 GB, and up to 50 GB ccache | 3 h and 120 GB: that builder. 6 h: Google. 32 threads: calculated from both |
| Download to home | 4 to 6 GB; 15 min at 50 Mbit/s | 6 GB | guess from similar builds |
| `sign-build.sh` | 20 to 60 min | 20 GB | guess. Only signing small images was measured |
| Backup of the phone | 1 to 2 h | size of `userdata` (up to 64 GB) and 4 GB | guess, about 15 MB/s over USB 2 |
| Flash, format, first start | 30 min | | guess; the present ROM took 85 s for its first start |
| Setting up again | 1 to 3 h | | guess |

Sources: [Google](https://source.android.com/docs/setup/start/requirements), [builder](https://github.com/ishwarchandra-dev/lineage-23-amogus_doha), more in [source/notes.md](source/notes.md).

## 1. Before the day

- [ ] Build and sign `Vince.apk` with your key. The key stays at home.
- [ ] Put the keys into the layout of `rom/sign.sh`, see [below](#keys).
- [ ] Check that the key folder is complete and that there is a second copy of it on another disk. Without these keys the phone can never be updated without a wipe.
- [ ] Have the ROM zip that runs now, its NikGapps zip and an OrangeFox image on the computer.
- [ ] Make a Vince backup and one of the ROM's own backup, write down the passwords, copy both to the computer.
- [ ] Charge the phone to at least 80 %.
- [ ] Run `rom/source/check.sh` once more in an empty folder. It takes a minute.

### Keys

The signing scripts want `ROLE.pk8` and `ROLE.x509.pem`. Keys kept as `.p12` files with a password file are turned into that with the commands here. The result is not encrypted: put it on an encrypted disk, and delete it after the zip is checked.

```
umask 077; mkdir KEYS_DIR
for r in platform media shared networkstack bluetooth sdk_sandbox nfc release; do
    n=$r; [ $r != release ] || n=releasekey
    openssl pkcs12 -in P12_DIR/$n.p12 -passin file:PASSWORD_FILE -nocerts -nodes | openssl pkcs8 -topk8 -nocrypt -outform DER -out KEYS_DIR/$r.pk8
    cp P12_DIR/$n.x509.pem KEYS_DIR/$r.x509.pem
done
openssl pkcs8 -topk8 -nocrypt -in P12_DIR/apex_payload.pem -passin file:PASSWORD_FILE -outform DER -out KEYS_DIR/apex.pk8
cp P12_DIR/apex.x509.pem KEYS_DIR/apex.x509.pem
```

`sign-build.sh` checks each pair before it starts. The certificate of the modules must stay the same in every later build, like the others. Make it only once, and keep it and its copy next to the `.p12` files:

```
[ -e P12_DIR/apex.x509.pem ] || openssl req -x509 -new -key P12_DIR/apex_payload.pem -passin file:PASSWORD_FILE -days 10000 -subj /CN=apex -out P12_DIR/apex.x509.pem
```

## 2. Server

Ubuntu 24.04 x86-64, 16 cores or more, 64 GB RAM, 400 GB of free disk on one SSD. 32 GB RAM is the lowest that has worked elsewhere, with 32 GB of swap. The owner rents and pays; [`rom/source`](../rom/source#machine) has an example with price and date.

As root:

```
apt update
apt install -y bc bison build-essential ccache curl flex g++-multilib gcc-multilib git git-lfs gnupg gperf imagemagick kmod protobuf-compiler python3-protobuf lib32readline-dev lib32z1-dev libdw-dev libelf-dev libgnutls28-dev lz4 libsdl1.2-dev libssl-dev libxml2 libxml2-utils lzop pngcrush rsync schedtool squashfs-tools erofs-utils xsltproc xxd zip unzip zlib1g-dev tmux
sysctl -w kernel.apparmor_restrict_unprivileged_userns=0
adduser --disabled-password --gecos "" build
```

The packages are the list of the [LineageOS wiki](https://wiki.lineageos.org/devices/FP5/build/) plus `unzip` and `tmux`. The `sysctl` line lets the build use its sandbox on Ubuntu 24.04.

## 3. Sources

The build does not run as root. Change to the new user and start `tmux`; after a lost connection, `su - build` and `tmux attach` bring everything back:

```
su - build
tmux
```

All commands up to step 5 run there. **Never tried** as a whole; `repo init` and a sync of 7 projects were.

```
mkdir -p ~/bin && curl -fsS https://storage.googleapis.com/git-repo-downloads/repo > ~/bin/repo && chmod +x ~/bin/repo
export PATH=~/bin:$PATH
git config --global user.name build && git config --global user.email build@localhost
git lfs install
git clone https://github.com/bugragungoz/VinceOS ~/VinceOS
mkdir ~/lineage && cd ~/lineage
repo init -u https://github.com/LineageOS/android.git -b 34807ee765957d43e81407d7f8cf03fdf77f7009 --git-lfs --depth=1
mkdir -p .repo/local_manifests
cp ~/VinceOS/notes/source/vince.xml ~/VinceOS/rom/source/pins.xml .repo/local_manifests/
repo sync -c -j8 --no-tags
```

If `repo sync` stops with errors, run it again; for "429" or "rate limit" use `-j4`.

The browser component comes through git-lfs. This must show a file of many megabytes, not of 130 bytes:

```
ls -lL external/chromium-webview/prebuilt/arm64/*.apk
```

## 4. Build

Copy the signed `Vince.apk` over, from the computer at home. `SERVER` is the address of the server:

```
scp Vince.apk root@SERVER:/home/build/
ssh root@SERVER chown build:build /home/build/Vince.apk
```

Then, on the server, still in `~/lineage`:

```
~/VinceOS/rom/apps.sh ~/apps
~/VinceOS/rom/source/apply.sh . ~/apps ~/Vince.apk
export USE_CCACHE=1 CCACHE_EXEC=$(command -v ccache); ccache -M 50G
source build/envsetup.sh
breakfast vince user
m nothing
```

**Never tried from here on.** `m nothing` finds missing modules without compiling. When it passes:

```
m selinux_policy
m bootimage
m target-files-package otatools-package 2>&1 | tee ~/build.log
```

The first two take a few minutes and fail early where the device code is most likely to. If something stops:

- Read the first line with `FAILED:` in `~/build.log`, and `out/error.log`.
- "Killed" or no message at all: memory. Use `m -j8 ...`.
- A new shell needs `source`, `breakfast` and the ccache line again. `m` goes on where it stopped.
- Put a fix into `rom/source/patches`, not only on the server. After a change there or in `kernel/patches`, `apply.sh` stops at each changed project and prints the `reset` command for it. Run that and `apply.sh` again.

## 5. Take it home

```
mkdir ~/result
find out \( -name 'lineage_vince-target_files*.zip' -o -name otatools.zip \) -exec ls -l {} +
```

There should be one of each. If there are more, take the newest. Then:

```
cp TARGET_FILES ~/result/lineage_vince-target_files.zip
cp OTATOOLS ~/result/otatools.zip
cp ~/build.log ~/result/
cd ~/result && sha256sum *
```

At home:

```
scp -r root@SERVER:/home/build/result .
cd result && sha256sum *
```

The sums must be the same. Keep the server until step 7 is done, then delete it: it costs money until then.

## 6. Sign

At home, on Linux or WSL, in a folder on the Linux disk with 25 GB free. Needs a JDK 17 or newer, `openssl`, `unzip`, `zip`, `patch`, and for the patched apps the Android SDK in `ANDROID_HOME` and the smali files of [dialer](../dialer/README.md#build) in `SMALI_DIR`. **Never tried** with a real build or the real keys.

Copy the two zips into a clone of this repo and run it there. Do not commit in that clone: `otatools` holds files that do not belong in the repo. `SMALI_DIR` and `KEYS_DIR` are your folders:

```
unzip -q otatools.zip -d otatools
mkdir stock patched
for a in priv-app/Dialer/Dialer app/ExactCalculator/ExactCalculator app/Etar/Etar; do unzip -p lineage_vince-target_files.zip PRODUCT/$a.apk > stock/${a##*/}.apk; done
dialer/build.sh stock/Dialer.apk SMALI_DIR patched/Dialer.apk
calculator/build.sh stock/ExactCalculator.apk SMALI_DIR patched/ExactCalculator.apk
calendar/build.sh stock/Etar.apk SMALI_DIR patched/Etar.apk
rom/test/added-code.sh dialer patched/Dialer.apk
rom/test/added-code.sh calculator patched/ExactCalculator.apk
rom/test/added-code.sh calendar patched/Etar.apk
PATCHED=patched rom/source/sign-build.sh lineage_vince-target_files.zip otatools KEYS_DIR vince.zip
```

It also writes `vince-recovery.img`. **Do not flash that one**; OrangeFox stays.

## 7. Check the zip before anything is wiped

```
rom/source/check-zip.sh vince.zip KEYS_DIR/release.x509.pem
```

- [ ] It ends with `all good`. It checks what the zip writes, the phone it is for, the sizes, the kernel, the patch dates of system and boot image, and the certificate. One line with `WRONG` is a reason to stop.
- [ ] `sign-build.sh` ended with two SHA-256 sums and no `error:`.

The zip holds a `recovery.img`. That is normal: the flash script does not use it, and OrangeFox stays.

## 8. Back up the phone

**Not in PowerShell:** its `>` can damage binary files without a word, and it has no `<`. Use Linux, WSL or Git Bash, here and in [Go back](#go-back). In Git Bash run `export MSYS_NO_PATHCONV=1` first.

In OrangeFox, without a wipe before. Nothing is written to the phone here. On the computer, in a private folder that never goes into the repo:

First unmount Data, so that it does not change while it is read. The second command must print nothing; if it prints a line, unmount Data in the menu of OrangeFox or restart it.

```
adb shell "umount /sdcard; umount /data; umount /metadata"
adb shell "mount | grep -E 'userdata|mmcblk0p50|mmcblk0p30| /data | /metadata '"
echo ok | adb shell -T cat
```

The last one must print `ok`. [Go back](#go-back) writes the images the same way.

```
for p in persist modemst1 modemst2 fsg boot recovery cust system oem userdata; do adb exec-out "cat /dev/block/by-name/$p" > $p.img; done
for p in persist modemst1 modemst2 fsg boot recovery cust system oem userdata; do adb shell "blockdev --getsize64 /dev/block/by-name/$p; sha256sum /dev/block/by-name/$p"; done
ls -l *.img
sha256sum *.img
```

- [ ] Sizes and sums are the same, `userdata` too. A shorter image means that the copy broke off; make it again.
- [ ] `system.img` has 3221225472 and `cust.img` 536870912 bytes.
- [ ] Files, photos, the ROM's own backup and the Vince backup are copied as normal files too. An image of encrypted data opens only on this phone and only with the old system.
- [ ] Codes of two-step sign-in apps are moved or their recovery codes are written down.

`persist`, `modemst1`, `modemst2` and `fsg` belong to this phone only. They are a safety copy; nothing below writes them back.

## 9. Wipe and flash

**Never tried** with a zip of our own. Until step 3 nothing is lost.

1. In OrangeFox, put `vince.zip` on an SD card, and the NikGapps Core zip (Android 16, arm64) if Google apps are wanted. Without a card use "ADB sideload" for one after the other. `/tmp` is in memory: use it only if `adb shell df -h /tmp` shows clearly more free space than both files need. Compare `sha256sum` on the phone with the computer.
2. Turn off everything in the settings of OrangeFox that changes the boot image or itself after a flash (Magisk, "disable verity", "disable forced encryption", reinstalling OrangeFox).
3. Flash `vince.zip`. If it ends with an error, do not restart; read `/tmp/recovery.log`, then see [Go back](#go-back).
4. Flash NikGapps right after it. It cannot be added after the first start. An "out of space" error leaves the ROM intact; use a smaller package. Core takes about 280 MB, nearly all of it in `product`, where 629 MB are kept free. Make the list of system files (`system.sum`) only after this, or Vince reports the Google files as added.
5. Wipe, Format Data, type `yes`.
6. Restart to system. Android turns on encryption and fs-verity itself: `fs_mgr` runs `tune2fs` for `fileencryption=` and `fsverity` in our `fstab`. **Never tried.** This is also what other people will do, so try it first. If it returns to OrangeFox, do by hand what Android should have done:

```
adb shell "umount /sdcard; umount /data; umount /metadata"
adb shell "mount | grep -E 'userdata|mmcblk0p50|mmcblk0p30| /data | /metadata '"
```

The second command must print nothing. If it prints a line, stop here: the next commands would damage a mounted file system.

```
adb shell "tune2fs -O encrypt,verity /dev/block/by-name/userdata && e2fsck -fy /dev/block/by-name/userdata"
adb shell "tune2fs -l /dev/block/by-name/userdata | grep features"   # has encrypt and verity
adb shell "mke2fs -t ext4 -b 4096 -O metadata_csum,64bit -F /dev/block/by-name/oem"
```

   Then restart again.

`tune2fs` must work on ext4. If it says "Bad magic number", OrangeFox made f2fs: change the file system of Data to ext4 there and repeat 5 and 6.

7. After the first start, `adb shell getprop ro.crypto.type` says `file`, and the log has no `fs-verity` error.

## 10. First start

The first start may take up to 10 minutes. The present ROM took 85 seconds. If it is still on the animation after 15 minutes, or returns to OrangeFox, collect the reason before trying anything:

```
adb shell "cat /sys/fs/pstore/*" > pstore.txt
adb pull /tmp/recovery.log
```

A `user` build has no `adb` until USB debugging is turned on. After the setup:

```
rom/test/device-smoke.sh
adb shell getprop ro.build.version.security_patch # 2026-12-01
```

The script only reads. It compares security settings, overlays, apps, system files and SELinux refusals with this repository. Directly after a wipe two of its lines are expected to be wrong: Shizuku until Vince has started it, and the system files until the new list is made in step 11.

By hand, the likeliest problems first: Bluetooth on, off and with a device; setting a screen lock, restarting and unlocking; Wi-Fi on 5 GHz and after sleep; sound and microphone; photo and video; fingerprint; signal and SIM; a second restart. Then set up fs-verity as in [FIXES](../docs/FIXES.md).

Set by hand on the present phone, so not there after the wipe: navigation by gestures (a new user starts with three buttons), the default browser and SMS app, and everything of apps that are installed later. Vince turns off the [system parts](../app/README.md) once Shizuku runs; until then there are two cameras, a simple browser and an old SMS app.

In the system update settings leave "update recovery" off. It would replace OrangeFox.

## 11. Restore Vince

**Never tried after a data wipe.**

1. Set a screen lock first, then open Vince and follow First steps until Shizuku runs.
2. Copy the backup file to the phone, open Backup in Vince and restore it with its password. It carries the settings of Vince, not apps or files.
3. Compare: app lock, call filter, fraud guard, internet access, battery protection. Permissions of apps that are not installed yet cannot come back; install the apps first or restore again later.
4. Restore apps and files with the ROM's own backup.
5. When all is right, make the new list of system files, see [`rom/README.md`](../rom/README.md#list-of-system-files).

## Go back

OrangeFox is untouched, so it starts with volume up and power. **Never tried**, all of it.

| Situation | Way back |
|---|---|
| The zip did not flash, data not formatted yet | Write back `boot`, `cust` and `system` as below. The data was not touched |
| Only the kernel is bad | Write a known kernel for this ROM to `boot`, see [kernel](../kernel#flash) |
| The new ROM does not start, start over with the old one | Flash the old ROM zip and its Google apps, then step 5 and the commands of step 6 of the flash. Files come from the normal copies |
| Everything as it was | Write back `boot`, `cust`, `system`, `oem` and `userdata`, all five from the same backup |

Always write `cust` and `system` together; they are two halves of `super`. In OrangeFox, unmount everything first and wait 20 seconds:

```
adb shell "umount /sdcard /data /metadata /system_root /vendor /product /system_ext"
adb shell "mount | grep -E '/dev/block/(dm-|by-name|mmcblk0)'"   # nothing you are going to write
for p in cust system boot; do adb shell -T "dd of=/dev/block/by-name/$p bs=1M conv=notrunc" < $p.img; done
adb shell "sync; sha256sum /dev/block/by-name/cust /dev/block/by-name/system /dev/block/by-name/boot"
```

If the sums do not match the backup, a partition was still in use: restart OrangeFox and write it again. Add `oem` and `userdata` in the same way for the last row.

The old data opens only with the old system. The new one has the newer patch date, and keys it has touched do not work on the old one; that is why `userdata` has to come from the image.

Never run `flash_all_lock.bat`. Never write `persist`, `modemst1`, `modemst2` or `fsg` of another phone.
