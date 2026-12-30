# Vince

Companion app of the ROM (`vince.hub`, Android 13+). Java only, no root needed. English and Turkish.

| Feature | What it does | Needs |
| --- | --- | --- |
| Power mode | Three CPU limits, also as a quick settings tile | Shizuku, `init.vince.power.rc` in the ROM |
| Quick settings | USB and wireless debugging, ad-blocking DNS, animations and others | Shizuku |
| Battery protection | Restricts background work per app; Normal restores the original state | Shizuku |
| Charging info | Current, power, temperature, time left; level and heat alerts | Shizuku to turn on |
| Three-finger screenshot | Swipe down with three fingers | Shizuku |
| App lock | Fingerprint or screen lock before chosen apps | Shizuku |
| Antivirus | Compares apps and files with lists of known malware: every app right after it is installed, everything at a time you choose (03:00 every night by default). Asks before it removes anything | Shizuku for files and new apps, internet for the lists |
| Fraud guard | Shows who has a power that banking trojans use: SMS, notifications, accessibility, drawing over other apps, keyboards, seeing which app is open, installing apps, device administrator, default phone, SMS and home app, VPN, access to all files. Takes it back from any app not chosen and tells you | Shizuku |
| Internet access | One switch per app, for Wi-Fi and mobile data | Shizuku, LineageOS |
| Call filter | Silences or rejects calls by your own rules | Call screening role |
| Number lookup | Complaints from a Turkish complaint site, one request per tap | Internet |
| Security | Phone check, camera, microphone and USB block, risky app permissions, new-permission warning, idle Wi-Fi and Bluetooth off | Shizuku |
| Permission manager | Per app: allow, deny, or allow with empty data; shows the last use | Shizuku |
| Vibration strength | Three levels | Shizuku, `init.vince.power.rc` in the ROM |
| Hidden features | Shortcuts to settings that are hard to find | - |
| Apps with calls | Shows what voice and video calls in a chat app miss (microphone, camera, notifications, headset, the page of an incoming call) and gives it in one step | Shizuku |
| Freeze apps | Turns off apps you rarely use until you need them; shares its state with [Hail](https://github.com/aistra0528/Hail), which adds groups and automatic freezing | Shizuku |
| System parts | Switches for parts of the ROM few people need. Vince turns them off once after a fresh setup | Shizuku |

## Malware lists

The scanner is our own code. It downloads the lists and sends nothing about the phone.

| List | Finds | Protected by |
| --- | --- | --- |
| [Hypatia databases](https://github.com/MaintainTeam/HypatiaDatabases) | APKs and other files, by hash | the project's signature |
| [Stalkerware indicators](https://github.com/AssoEchap/stalkerware-indicators) by Echap, CC BY 4.0 | spyware, by package name and signing certificate | HTTPS |
| [android-sigma-rules](https://github.com/android-sigma-rules/rules), CC BY 4.0 | banking trojans and spyware, by name, certificate and hash | HTTPS |

## Bundled apps

Part of the ROM and opened from Vince. [`rom/apps.sh`](../rom/apps.sh) downloads the official releases and checks their
SHA-256; they are shipped unmodified. Shizuqu, SD Maid and Hail have no icon on the home screen.

| App | Version | Licence |
| --- | --- | --- |
| [Shizuqu](https://github.com/bugragungoz/shizuqu), a Shizuku fork | 13.7.0 | Apache-2.0 |
| [SD Maid SE](https://github.com/d4rken-org/sdmaid-se) (FOSS) | 2.3.0-rc0 | GPL-3.0 |
| [Material Files](https://github.com/zhanghai/MaterialFiles) | 1.7.5 | GPL-3.0 |
| [GrapheneOS Camera](https://github.com/GrapheneOS/Camera) | 95 | MIT |
| [Hail](https://github.com/aistra0528/Hail) | 1.11.0 | GPL-3.0 |
| [IR Blaster](https://github.com/iodn/android-ir-blaster) | 3.5.0 | GPL-3.0 |

## Build

Needs JDK 17 or later and Android SDK 36 (`ANDROID_HOME`).

    ./gradlew test lint
    ./gradlew assembleRelease

The APK is in `build/outputs/apk/release/`. It is unsigned unless these are set as environment variables or in
`~/.gradle/gradle.properties`: `VINCE_KEYSTORE`, `VINCE_KEYSTORE_PASSWORD`, `VINCE_KEY_ALIAS` and, if different,
`VINCE_KEY_PASSWORD`. Keep the key: without it, installed copies cannot be updated.

## Dialer interface

- `content://vince.hub.calls/check?number=` returns `level` (0 none, 1 suspect, 2 spam), `label` and `source` from
  local data. Only the preinstalled `com.android.dialer` may read it.
- `vince.hub.LOOKUP` with a `tel:` URI opens the lookup screen, `vince.hub.CALL_FILTER` the call filter.

## Limits

- The security check looks at permissions and settings. It cannot prove that an app is safe.
- App lock is a privacy screen, not encryption. It and the swipe stop when Shizuku stops.
- The fraud guard needs Shizuku too. An app has the access for up to a second before it is taken back. Screen recording is left to Android, see the [attack test](../docs/SECURITY.md#attack-test).
- Complaints are unverified and caller ID can be faked. No result does not mean a number is safe.
- A lookup sends the number to the complaint site named in the app. The site can change or refuse it; the browser button remains.
- The community spam list is optional, needs your own API key and is mostly German; Turkish coverage is unknown.
- Ad-blocking DNS sends address lookups to an outside provider, named in the app. 
- The antivirus finds only what is on its lists and does not replace Play Protect. Photos, music, videos and files over 500 MB are skipped.
