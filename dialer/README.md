# Dialer

Patches for the ROM's own phone app (Lineage Dialer, `com.android.dialer`):

- **Automatic call recording.** Starts when a call connects, ends when it drops. Files go to `Recordings/Call recordings` as AAC, 16 kHz, 64 kbit/s. Stopping it by hand keeps it off for that call. The recorder only reads call audio; nothing is played or sent to the other party.
- **Spam warning.** Unknown callers are checked against Vince's list. A match gets the Dialer's built-in red warning with Vince's text on the call screen, the notification and the call log.
- **Look up.** An action on the incoming call notification, the expanded call log entry and in Settings opens Vince's number search. Shown for numbers that are not in contacts.

## Build

Needs bash, `patch`, `unzip`, JDK 17+, the Android SDK (build-tools 35+, platform 36+), `smali.jar` and `baksmali.jar` ([3.0.10](https://github.com/baksmali/smali/releases/tag/3.0.10), `fat-release`), and the ROM's `/product/priv-app/Dialer/Dialer.apk`.

```
dialer/build.sh Dialer.apk SMALI_DIR vince-dialer.apk
```

`patches/` holds the smali diffs, `src/` the added code, `stubs/` the signatures it compiles against. The build stops if a patch no longer fits; rebuild from the new `Dialer.apk` after every ROM update.

## Install

Replace `/product/priv-app/Dialer/Dialer.apk` from recovery and delete the `oat` folder next to it. Then `touch` the `Dialer` folder, otherwise Android keeps using the old manifest. The stock signing block is kept, so permissions and data survive. The signature no longer matches the content, so `adb install` rejects the file.

## Limits

- Vince must be installed and signed with the certificate in `Hub.java`; otherwise the warning and lookup stay off.
- No warning for contacts, emergency numbers or hidden callers, or if Vince takes longer than 1.5 s. Call log entries wait 0.3 s and are remembered for 10 minutes.
- Recording follows the ROM's country list. Making Google's phone app the default turns all of this off.

## Status

Tested on 28 December 2026 with a fake phone line: warning on the call screen and in the call log, lookup from the notification and the call log, automatic recording. A real SIM call has not been tested, so both voices in the recording are not confirmed yet.

`test/build.sh OUT.apk` builds the fake call app. Register its line once, then ring:

```
adb shell telecom register-phone-account vince.dialertest/.FakeLine test 0 Test
adb shell telecom set-phone-account-enabled vince.dialertest/.FakeLine test 0
adb shell am start -n vince.dialertest/.CallActivity --es number 02120000000
```
