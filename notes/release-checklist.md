# Before something is published

Nothing has been published so far. Whether and what is published is the owner's decision each time; this list only keeps mistakes out of it. How the ROM itself is built, signed and flashed is in [build day](build-day.md).

## What may go out

| | |
|---|---|
| Source code, scripts, patches, documents | Yes, they are in the repository |
| `Vince.apk`, signed with the Vince key | Yes, with its version and SHA-256 |
| Kernel image of our own build | Only with the commit it was built from, and not as the ROM's whole `boot.img`: GPL-2.0 asks for the source |
| The phone app, the calculator, the calendar and the home screen with our patches | Only after a look at the licences; they contain the code of the ROM's apps |
| Our own ROM zip, built from source | Not yet. Only if the owner decides so and everything in [distribution](distribution.md#before-the-first-zip) is done |
| The original ROM zip, a zip from `rom/build.sh`, `vendor.img` alone, or any file of Google | **Never** |
| The draft release `rom-boot` | **Never**, it holds files of the original ROM. Leave it a draft |
| Keys, `*.p12`, `parola.txt`, `gradle.properties` with passwords | **Never** |
| Backups of partitions, logs, screenshots with names, numbers or addresses | **Never** |

## Checks

1. `git status` is clean, and `git show --stat` of every new commit has only files that belong there. `git add -A` once took a stray output file with a home path along.
2. `git grep -nE "/Users/|/home/|BEGIN .*PRIVATE KEY"` finds nothing that names a person or is a key.
3. All of `rom/test/*.sh` end without an error. Look at the lines with `skipped`: `added-code.sh` needs a JDK, `device-smoke.sh` the phone.
4. In `app/`: `./gradlew test lint assembleRelease`, 0 errors.
5. The workflows of the commit are green on GitHub.
6. What is published runs on the phone: `rom/test/device-smoke.sh` says `all good`. What was not tried on the phone is named as not tested.
7. [Changelog](../CHANGELOG.md) and [the one of the app](../app/CHANGELOG.md) have the version, and the [README](../README.md) does not promise more than was tested.

## Vince

1. `versionCode` is higher than the last one, `versionName` matches the changelog.
2. Signed with the Vince key. Another key means that no phone can update: compare `apksigner verify --print-certs` with the installed version.
3. It installs over the version before, and the settings are still there.

## Kernel

1. Built by the `kernel` workflow from a pushed commit, and started on the phone at least twice.
2. Its [report](kernel-vince22.md) says what was changed, what was tested and how to go back.

## Publishing

1. A tag on the pushed commit, and the SHA-256 of every file in the text.
2. The text says: one test phone, use at your own risk, installing the ROM wipes the phone.
3. Download the files again from GitHub and compare the SHA-256.
