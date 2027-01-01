# How VinceOS gets to other people

Nothing is published yet, and whether it will be is the owner's decision. This is the plan for it. It is not legal advice.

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
- **Names:** the ROM is called VinceOS and does not present itself as an official LineageOS or Xiaomi product.

## Before the first zip

1. Built from source, with our own keys and the newest patches.
2. Flashed on the test phone as a whole zip, with wiped data. Calls, SMS, fingerprint and GPS work.
3. Used every day for two weeks without a fault that loses data or stops the phone.
4. Every step of the [release checklist](release-checklist.md).
5. There is a plan for security updates. A ROM without them should not be offered to others.

## If the makers of the base ROM do not like it, or it disappears

- Their code is open source or published for building. A licence that was given for a version stays valid for it. They are credited in the [README](../README.md#credits), and problems are not sent to them.
- If they ask us to leave their name or files out, we do so where we can.
- A build from source does not need their zip.
- `rom/source/save.sh` copies the 15 repositories that only they publish, 430 MB, at the commits we use. On 2 January 2027 a copy was made, and one repository was fetched from it and compared: the same. The copy is not published.
