# Banking apps

Tested on 28 December 2026 without root and with apps from Play Store. Nobody signed in to an account, so a block after sign-in is still possible.

| App | Result |
|---|---|
| Garanti BBVA | Sign-in form, after the [keystore fix](FIXES.md#hardware-keystore-was-missing-) |
| Yapı Kredi, Vakıfbank, Ziraat, Enpara, Papara, DenizBank, Halkbank | Sign-in form, no warning |
| Akbank, İşCep | Welcome screen, sign-in form not tried |
| QNB | Asks for mobile data instead of Wi-Fi, not tried with a SIM |

Play Integrity gives no verdict, not even Basic. The Device level needs a locked bootloader, so an app that insists on it will not work here. This project does not bypass the check and does not make the phone look like another model. The ROM itself carries a Pixel 2 build fingerprint; that is the builder's choice and was left as it is.

If a bank complains, turn off developer options and USB debugging first.
