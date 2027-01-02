# How VinceOS gets to other people

**The goal (owner, 2 January 2027): one finished zip that anybody with this phone flashes from OrangeFox.** Nothing is published yet, and the owner decides again before each release. This is not legal advice.

## Two ways

| | Patch the original zip | Our own zip, built from source |
|---|---|---|
| Work for the user | Linux, 5 to 12 GB, several parts to build first | Download and flash |
| Needs the original zip | Yes, exactly that one file | No |
| Security patches | August 2026, December with more work | The newest |
| Signing keys | The user's own | Ours, never published |
| Passes on files of Xiaomi and Qualcomm | No | Yes |

The script stays for people who want to do everything themselves. For everybody else only the second way makes sense.

## What publishing a zip means

- **Android and LineageOS** allow it (Apache-2.0 and similar).
- **The kernel** allows it if its source is published too (GPL-2.0). Ours is in [`kernel`](../kernel). The zip must name the commit.
- **Closed files of Xiaomi and Qualcomm** have no licence for this. Nearly every custom ROM contains them, and the builds of LineageOS too. Makers usually tolerate it, but that is not a permission. The realistic risk is that a company asks to have the file removed.
- **Google apps** stay out. The user flashes them.
- **Free of charge:** no sale, no advertising, no download in return for a donation.
- **Apps in the ROM** keep their licences and their makers are named.
- **A request to take a file down** is followed at once.
- **Names:** the ROM is called VinceOS and does not present itself as an official LineageOS or Xiaomi product.

## What the user does

1. Flash the ROM in OrangeFox.
2. Flash NikGapps Core, only if Google apps are wanted. [Not possible later](../docs/INSTALL.md#google-apps).
3. Format Data, restart.

No computer and no typed command. Android turns on encryption and fs-verity itself at the first start, because both are in the `fstab` of our source build. This follows from Android's code and has not been tried on the phone.

Two cases may need more, and the first build has to show it:

- **Another ROM was on the phone.** Its unfinished updates in `/metadata` can stop the first start. Wipe Metadata in OrangeFox, if it offers that.
- **Data is `f2fs`.** Android turns on both features by itself only on `ext4`. The `f2fs` line stays in the `fstab`; change Data to `ext4` in OrangeFox.

## Before the first zip

1. Built from source, with our own keys and the newest patches.
2. Flashed on the test phone as a whole zip, with wiped data. Calls, SMS, fingerprint and GPS work.
3. Used every day for two weeks without a fault that loses data or stops the phone.
4. Every step of the [release checklist](release-checklist.md).
5. There is a plan for security updates. A ROM without them should not be offered to others.
6. The three steps above were enough on the test phone, once with and once without Google apps.
7. The signed list of system files is in the zip, and Vince does not report the Google apps as foreign. Vince can already tell the Google apps apart (6.15, tested on the phone with the 53 files of NikGapps Core). Open: the list is made on a phone after the flash, so it is not yet in the zip itself. Plan, not tried:
   - Build with two empty files, `system.sum` and `system.sig`, in `/product/etc/vince`, so that their owner and label are already known to the image tools.
   - Sign, flash that zip on the test phone without Google apps, and make the list there.
   - Put the two files into the **same** signed target files and make only the `product` image and the zip again. The list leaves these two files out, so it still fits. Another build or other keys need a new list.
8. An update over an older zip was tried with data and Google apps in place.

## If the makers of the base ROM do not like it, or it disappears

- Their code is open source or published for building. A licence that was given for a version stays valid for it. They are credited in the [README](../README.md#credits), and problems are not sent to them.
- If they ask us to leave their name or files out, we do so where we can.
- A build from source does not need their zip.
- `rom/source/save.sh` copies the 15 repositories that only they publish, 430 MB, at the commits we use. On 2 January 2027 a copy was made, and one repository was fetched from it and compared: the same. The copy is not published.
