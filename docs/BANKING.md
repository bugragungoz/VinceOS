# Banking apps

Tested on 28 December 2026 without root and with apps from Play Store. Nobody signed in to an account, so a block after sign-in is still possible.

| App | Result |
|---|---|
| Garanti BBVA | Sign-in form, after the [keystore fix](FIXES.md#hardware-keystore-was-missing-) |
| Yapı Kredi, Vakıfbank, Ziraat, Enpara, Papara, DenizBank, Halkbank | Sign-in form, no warning |
| Akbank, İşCep | Welcome screen, sign-in form not tried |
| QNB | Asks for mobile data instead of Wi-Fi, not tried with a SIM |

Play Integrity gives no verdict, not even Basic. The Device level needs a locked bootloader, so an app that insists on it will not work here. This project does not bypass the check and does not make the phone look like another model. The ROM itself carries a Pixel 2 build fingerprint; that is the builder's choice and was left as it is.

## Checked for banking, 29 December 2026

| Check | Result |
|---|---|
| Garanti BBVA and WhatsApp signatures | Same as the fingerprints on the companies' own sites (`/.well-known/assetlinks.json`) |
| Root, `su`, debug build | None |
| SELinux | Enforcing, no exempt process |
| Open TCP ports, proxy, VPN, device owner | None |
| Root certificates | 143. 138 are in the Mozilla, Chrome or LineageOS lists. The other five (GLOBALTRUST 2020, four from CommScope) are real but no longer in those lists |
| ROM signing key | **Public.** The largest open risk, see [why](FIXES.md#still-open) |

The security page in Vince reports any app that is signed with the ROM's key. That finds such an app, it does not stop it. The fix is a ROM signed with private keys.

These checks lower the risk. They cannot prove that a community ROM is as safe as the maker's own.

If a bank complains, turn off developer options and USB debugging first.
