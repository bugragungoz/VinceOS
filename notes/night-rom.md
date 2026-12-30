# Night task 3: full build from source

30 December 2026. Branch `claude/night-rom`. Nothing was built, flashed or tested on the phone. No image was uploaded.

## Fixed

| File | Problem | Now |
|---|---|---|
| `rom/build.sh` | Stopped without a word if the kernel had no `vince` version or `aapt2` could not read the WebView | says why |
| `rom/build.sh` | Took any zip as Dialer or Vince, so swapped files gave a broken image | checks the package and that the dialer is the patched one |
| `rom/build.sh` | Unsigned Vince, texts or overlays went in unnoticed; Android ignores them | stops |
| `rom/build.sh` | Dropped lines of `changed.txt` whose path only contained a signed path | compares whole paths |
| `rom/build.sh`, `sign.sh`, `december.sh` | `debugfs` always reports success, so a full disk gave cut files | any message of `debugfs` stops the script |
| `rom/december.sh` | Deleted its folder while background jobs still wrote to it; newer builds could not be used | waits; `DECEMBER_SHA` can be set |
| `system/shizuku.sh` | If Shizuku did not stay up, copied its libraries to flash and wrote to the log every 15 seconds, for ever | copies once per boot, waits longer after each failure (up to 16 minutes) |
| `rom/source/apply.sh` | Could not run twice, and refused a synced tree, because the camera folder inside `vince` counted as a local change | runs again safely |
| `rom/source` | Had 5 patches and the kernel; the rest of the repo was missing | complete, see its [README](../rom/source/README.md) |

## Checked

- `shellcheck` on all scripts. What it still reports is on purpose: `A && B || die`, sourced files and variables inside subshells.
- Extracting a small ext4 image: complete, onto a full disk (stops), as a normal user (stops if the image cannot be read).
- The APK checks with the stock dialer, Vince, swapped, and unsigned files.
- `shizuku.sh` with stand-ins for `pm`, `pidof` and `sleep`: 7 failed starts, one copy, pauses of 15, 30, 60 … 960 seconds, back to normal after a good start.
- `december.sh` from start to end with the builds of 23 and of 30 December. The official `Mi8937` build of 18 August stood in for our ROM, which is not in the cloud.
- The recipe: list in its README.

`build.sh` was not run from start to end after the changes, because our ROM zip is not here. Please run it once at home before the next flash.

## Newer official builds

23.2 builds of 30 December 2026 exist for `gta4xl` and `violet`; `vince` and `Mi8937` have none since August. The patch level is still 2026-12-01. `december.sh` works with them and gives the same files, byte for byte, as with 23 December. Nothing to do until the January patches arrive.

## Known and not fixed

- `rom/ext4.sh`, `replace` check for unwritten blocks: `! extents … | grep -q Uninit` runs with `pipefail`. If the list were longer than a pipe holds (64 KB) and the match came early, the check would pass wrongly. The files we write have a few extents, so it does not happen now. Fix: count the matches with `grep -c`.
- The same pattern in `build.sh` (label check), `sign.sh` and the two overlay scripts can only stop wrongly, not pass wrongly. The output there is short.
- `sign-build.sh` was run only with stand-ins for Android's tools.

## Unknown

- Whether the build succeeds. Most likely trouble: Mi-Thorium audio, display and media code against the newer LineageOS, and the size of `/product`.
- Whether the dialer patches fit a dialer built from the December sources.
- Whether the hardware keystore works with encryption on the first start.

## Decisions for the owner

1. Rent a server for one build (about 32 cores, 128 GB, 600 GB)? Colab Pro is not enough: 226 GB of disk instead of 400, sessions of 12 hours.
2. Keep the Pixel 2 fingerprint of the device tree, or use the phone's own?
3. The result needs **Format Data** on the phone.

## Ideas

- A `source` workflow that only syncs the changed projects and runs `apply.sh`, so that a broken patch is seen early.
- `december.sh` could check the build date in the zip and warn if it is older than the last one used.

## To check on the phone

1. `adb shell cat /data/local/tmp/vince-shizuku.log` after a restart: one "starting" line.
2. `adb shell ls -l /data/local/tmp/vince-shizuku/lib/arm64`: `libshizuku.so` is there and executable.
3. `adb shell pidof shizuku_server` prints a number, and Vince shows Shizuku as running.
