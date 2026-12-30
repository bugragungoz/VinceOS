# Security

## What protects the phone

| | |
|---|---|
| Data | AES-256 file encryption. It protects you once you set a PIN or password |
| App keys | Stored in hardware through Keymaster 3.0 |
| SELinux | Enforcing, no exempt process |
| Root, `su`, debug build | None |
| Audio DSP | Closed to apps. The ROM lets every app open it, and this driver has been attacked before |
| Open TCP ports, proxy, VPN, device owner | None |
| Root certificates | 143. 138 are in the Mozilla, Chrome or LineageOS lists. The other five (GLOBALTRUST 2020, four from CommScope) are real but no longer in those lists |

Checked on the test phone on 29 December 2026.

## What does not

- **Public signing keys.** The base ROM is signed with keys that anyone can download, and a zip from `rom/build.sh` still has them. An app signed with the platform key can get system rights. On the test phone the keys were replaced with private ones: there such an app gets no system rights and cannot replace a system app.
- **Unlocked bootloader.** Nobody checks the system files at startup, so someone with the phone in hand can change them.
- **Old firmware.** Xiaomi no longer updates the modem, other firmware and the closed drivers.
- **Missing Android patches.** The ROM and a zip from `rom/build.sh` have the patches of August 2026. The bulletins of September to December fix critical bugs in the system, some of which work from a distance without a tap from the user. On the test phone the system files were replaced with those of the official LineageOS build of 23 December 2026; the patch date it shows is still August. With the plain zip: keep Bluetooth off when it is not used, keep apps and WebView up to date, and install apps only from known sources.
- **The real Wi-Fi address is used.** Networks can recognise the phone, because a random address does not work with this Wi-Fi driver, see [fixes](FIXES.md#wi-fi-settings-did-not-load-).

These checks lower the risk. They cannot prove that a community ROM is as safe as the maker's own.

## Apps that check the device

Eleven banking and payment apps were opened: eight showed their sign-in form without a warning, two their welcome screen, and one asked for mobile data instead of Wi-Fi. Nobody signed in, so a block after sign-in is still possible. If an app complains, turn off developer options and USB debugging first.

Play Integrity gives no verdict, not even Basic. The Device level needs a locked bootloader, so an app that insists on it will not work here. This project does not bypass the check and does not make the phone look like another model. The ROM itself carries a Pixel 2 build fingerprint; that is the builder's choice and was left as it is.

Why not even Basic: on Android 13 and later Google wants key attestation signed by a key it put in the phone. A test app on this phone got a chain that ends in the public *Android Keystore Software Attestation Root*, with security level "software". The program in the security chip (`keymaster`, TZ.BF.4.0.5) lists its commands by name, and there is none for attestation or for loading such a key. The chip still stores keys in hardware, so encryption and app keys are not affected. No ROM or kernel change can add the missing key. What is left is using someone else's leaked key, which Google revokes and this project does not do.
