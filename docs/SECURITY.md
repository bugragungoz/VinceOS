# Security

## What protects the phone

| | |
|---|---|
| Data | AES-256 file encryption. It protects you once you set a PIN or password. Content and names are encrypted; sizes, dates and the number of files are not |
| App keys | Stored in hardware through Keymaster 3.0 |
| SELinux | Enforcing, no exempt process |
| Root, `su`, debug build | None |
| Audio DSP | Closed to apps. The ROM lets every app open it, and this driver has been attacked before |
| Open TCP ports, proxy, VPN, device owner | None |
| Root certificates | 143 in the original ROM. 138 are in the Mozilla, Chrome or LineageOS lists. The other five (GLOBALTRUST 2020, four from CommScope) are real but no longer in those lists |

Checked on the test phone on 29 December 2026, before it got the December system files. Those add 6 root certificates and remove 36.

## What does not

- **Public signing keys.** The base ROM is signed with keys that anyone can download, so `rom/build.sh` asks for [your own](../rom/README.md#signing). An app signed with the platform key can get system rights. On the test phone the keys were replaced with private ones: there such an app gets no system rights and cannot replace a system app.
- **Unlocked bootloader.** Nobody checks the system files at startup, so someone with the phone in hand can change them. Vince notices many such changes later, see [system files](#system-files).
- **Shizuqu always runs.** Vince needs it, and it has the rights of the shell user. Every other app must ask first. An app allowed there gets more power than anything else the fraud guard watches. With the guard on, an app you did not choose on its page loses the access about 0.2 seconds after the tap, measured with an app of our own. That can be enough for one command, so remove such an app and restart the phone. Shizuqu ends for this and is back after about half a minute.
- **WebView does not update itself.** It shows web pages inside apps, and this ROM accepts only its own copy. Someone has to install a new one every month, see [WebView](../rom/README.md#webview).
- **Old firmware.** Xiaomi no longer updates the modem, other firmware and the closed drivers.
- **Missing Android patches.** The ROM and a zip from `rom/build.sh` have the patches of August 2026, unless `DECEMBER` is set, see [the ROM scripts](../rom/README.md). The bulletins of September to December fix critical bugs in the system, some of which work from a distance without a tap from the user. On the test phone the system files were replaced with those of the official LineageOS build of 23 December 2026; the patch date it shows is still August. With the plain zip: keep Bluetooth off when it is not used, keep apps and WebView up to date, and install apps only from known sources.
- **SD Maid takes one order from any app.** Its shortcut that scans and deletes has no permission check. It is off unless you turn it on in SD Maid, and it works only in the paid version.
- **The Wi-Fi address with an old kernel.** Every network gets its own random address, but only with kernel `vince14` or newer and the overlay, see [the ROM scripts](../rom/README.md#random-mac-address). Without them networks can recognise the phone. The address of a network stays the same, so that network knows the phone when it comes back.

## The base ROM

It was compared with an official LineageOS build of the same week, file by file. Nothing was found that does not belong there, see [the report](../notes/base-rom.md).

These checks lower the risk. They cannot prove that a community ROM is as safe as the maker's own.

## System files

Vince compares `/system`, `/system_ext`, `/product`, `/vendor` and `/odm` with a list in the ROM once a week. In the last two Android hides most programs from it, so of those it knows only the names. The list is signed with the key of Vince, so it cannot be changed without that key. It finds changed, added and removed files, changed links and programs that got other rights.

What it cannot do:

- It reports, it does not prevent.
- Someone who controls the whole system can also change what the check sees, or Vince itself.
- About 110 programs and settings files are closed to the shell user. Vince sees when one is added or removed, but not when its content changes. `/vendor`, the kernel, the recovery and the firmware are not compared either.
- The list was made from the running phone, not from an independent build. That comes with the first full build from source.

## Apps that check the device

Eleven banking and payment apps were opened: eight showed their sign-in form without a warning, two their welcome screen, and one asked for mobile data instead of Wi-Fi. Nobody signed in, so a block after sign-in is still possible. If an app complains, turn off developer options and USB debugging first.

Play Integrity gives no verdict, not even Basic. The Device level needs a locked bootloader, so an app that insists on it will not work here. This project does not bypass the check and does not make the phone look like another model. The ROM itself carries a Pixel 2 build fingerprint; that is the builder's choice and was left as it is.

Why not even Basic: on Android 13 and later Google wants key attestation signed by a key it put in the phone. A test app on this phone got a chain that ends in the public *Android Keystore Software Attestation Root*, with security level "software". The program in the security chip (`keymaster`, TZ.BF.4.0.5) lists its commands by name, and there is none for attestation or for loading such a key. The chip still stores keys in hardware, so encryption and app keys are not affected. No ROM or kernel change can add the missing key. What is left is using someone else's leaked key, which Google revokes and this project does not do.

## Attack test

On 30 December 2026 a harmless app of our own used the methods of current banking trojans on the phone. It had no internet permission and stored nothing. Every permission was given to it, as a tricked user would.

| Method | Vince 4.1 | Vince 4.5 | Vince 6.12.3 |
| --- | --- | --- | --- |
| Read SMS | refused | refused | taken back within 3 seconds |
| Read notifications, read the screen through accessibility | cut off after about a second | the same | notifications cut off after 0.9 seconds, screen after about one |
| Draw a fake form over another app | worked | refused | taken back within half a second |
| Act as the keyboard | worked | switched back | switched back after 0.9 seconds |
| See which app is open | worked | refused | taken back within half a second |
| Install further apps | allowed | refused | taken back within half a second |
| Device administrator, so that it cannot be uninstalled | worked, even `adb` could not remove it | taken back, app removed | taken back after 0.8 seconds, app removed |
| Become the default phone, SMS, home or call redirection app | worked | the old app is put back | home app put back after 0.1 seconds, others not repeated |
| Run a VPN after consent, so that all traffic passes through the app | worked | stopped within a second | permission taken back, running VPN not repeated |
| Access all files | worked | taken back within a second | taken back within half a second |
| Record the screen after consent | a banking app stays black, Android stops the recording when the phone is locked | the same | not repeated |
| Read the clipboard in the background | nothing returned | the same | not repeated |

The last column is from 1 January 2027, with two empty apps that only ask for the accesses. They were given from Android's settings or from a computer, and the times are single measurements. Vince's own pages also carry the flag that hides windows of other apps.

Android blocks installing from the file manager until the user allows that source.

What the guard takes back was open for a moment first, so notifications can still be read once. The default SMS and phone role also brings SMS access with it until the role is taken back, usually one to two seconds, four at worst in our runs. Android asks before it gives a role away: refuse there. It covers installed apps, not parts of the ROM, and it needs Shizuqu to start. If the Shizuqu server dies, the guard keeps running and the server is back within about 15 seconds. After a restart it starts about ten seconds after the home screen and then also takes back what was granted before. It cannot help against a flaw in Android itself.

## Lock test

On 1 January 2027 the phone got a PIN, and the calculator was locked with the app lock.

| Tried | Result |
|---|---|
| Open the app, also with a command from a computer | the lock is there after 0.5 to 1 second; until then the app can be seen |
| Wrong PIN | stays locked |
| Back from the lock, then open again | home screen, then locked again |
| Open it from recent apps after the screen was off | locked. The card still shows the last picture of the app; Vince says so on the lock page |
| Right PIN | opens, and stays open until the screen goes off |
| Screen off and on | **was open until Vince 6.12.3**, asks again since 6.12.4 |
| Reconnect an approved computer while the phone is locked | it connects. Nothing in the ROM stops this; turn off USB debugging when you do not need it |

## What the antivirus can and cannot find

It compares the checksums of files with lists of known malware, and the names and certificates of apps with lists of known spyware. It does not find anything new, or a known file with a single byte changed, and it does not watch what an app does. The EICAR test file shows that the scan works from the list to the deletion. It says nothing about how much real malware is found; that was not measured.

The usual way in is an app that the user is talked into installing and giving an access. There the fraud guard matters more, because it does not need to know the app. It cannot help if the user allows the app in Vince, or types a password into a fake app that asks for no access at all.

## Not tested

- The block for USB devices with a keyboard or a stick in hand. It writes one switch of the kernel, `deny_new_usb`, which was only read in the source.
- Fingerprint as the answer to the app lock.
- A running VPN, Shizuqu, and the default phone and SMS app with the current version. Each was taken back by an earlier one.
- An app that really draws over the pages of Vince. Only the flag against it was checked.
- The warning for an added root certificate, with a real one.
- A banking app in the private space.
- How much real malware the antivirus finds. No malware was put on the phone.
- Nobody from outside has examined the ROM. All tests were made by those who built it.

## Private space

Android's private space works on this ROM and is the extra encryption layer for a banking app: its own key and lock, and other apps do not see what is installed in it. Tested with an empty space and a test PIN: after locking, the key was gone from memory and the space did not start without the PIN. It uses the same encryption as the rest of the phone. An app outside with permission to list all apps did not find the one inside, whether the space was open or locked; it only sees that a second profile exists. The fraud guard and the antivirus of Vince do not look inside it. The banking app itself was not tried there.
