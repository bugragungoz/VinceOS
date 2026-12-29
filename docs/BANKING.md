# Banking apps

Tested on 28 December 2026 without root and with apps from Play Store. Nobody signed in to an account, so a block after sign-in is still possible.

| App | Result |
|---|---|
| Garanti BBVA | Sign-in form, after the [keystore fix](FIXES.md#hardware-keystore-was-missing-) |
| Yapı Kredi, Vakıfbank, Ziraat, Enpara, Papara, DenizBank, Halkbank | Sign-in form, no warning |
| Akbank, İşCep | Welcome screen, sign-in form not tried |
| QNB | Asks for mobile data instead of Wi-Fi, not tried with a SIM |

Play Integrity gives no verdict, not even Basic. The Device level needs a locked bootloader, so an app that insists on it will not work here. This project does not bypass the check and does not make the phone look like another model. The ROM itself carries a Pixel 2 build fingerprint; that is the builder's choice and was left as it is.

Why not even Basic: on Android 13 and later Google wants key attestation signed by a key it put in the phone. A test app on this phone got a chain that ends in the public *Android Keystore Software Attestation Root*, with security level "software". The program in the security chip (`keymaster`, TZ.BF.4.0.5) lists its commands by name, and there is none for attestation or for loading such a key. The chip still stores keys in hardware, so encryption and app keys are not affected. No ROM or kernel change can add the missing key. What is left is using someone else's leaked key, which Google revokes and this project does not do.

## Checked for banking, 29 December 2026

| Check | Result |
|---|---|
| Garanti BBVA and WhatsApp signatures | Same as the fingerprints on the companies' own sites (`/.well-known/assetlinks.json`) |
| Root, `su`, debug build | None |
| SELinux | Enforcing, no exempt process |
| Open TCP ports, proxy, VPN, device owner | None |
| Root certificates | 143. 138 are in the Mozilla, Chrome or LineageOS lists. The other five (GLOBALTRUST 2020, four from CommScope) are real but no longer in those lists |
| ROM signing key | Replaced with private keys on the test phone. A zip from `rom/build.sh` still has the **public** ones, see [why](FIXES.md#still-open) |

On the test phone, an app signed with the public platform key gets no system rights and cannot replace a system app. With the public keys still in place, the security page in Vince only reports such an app.

These checks lower the risk. They cannot prove that a community ROM is as safe as the maker's own.

If a bank complains, turn off developer options and USB debugging first.
