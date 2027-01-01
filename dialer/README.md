# Dialer

Patches for the ROM's own phone app (Lineage Dialer, `com.android.dialer`):

- **Automatic call recording.** Starts when a call connects, ends when it drops. Files go to `Recordings/Call recordings` as AAC, 16 kHz, 64 kbit/s. Stopping it by hand keeps it off for that call. The recorder only reads call audio; nothing is played or sent to the other party.
- **Spam warning.** Unknown callers are checked against Vince's list. A match gets the Dialer's built-in red warning with Vince's text on the call screen, the notification and the call log.
- **Recordings tab.** The fourth tab of the main screen lists the recordings by day. Tap one to play it, share it, cut out a part, rename or delete it. A cut is saved as a new file without encoding again; the original stays. Settings names the folder and opens the same tab.
- **Who is it?** A button under the number of an unknown caller. It shows what the website chosen in Vince says about the number. If automatic lookup is on in Vince, the answer is fetched while the phone rings. No button for contacts, hidden callers and emergency numbers, or without a website.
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
- Two calls in turn give a new file after each change. In a conference the file keeps the number of the call that was recorded first; if that party leaves, a new file starts.
- When about 100 MB of storage is left, a recording does not start, and a running one is ended properly. The Dialer shows a message in both cases. A part is not cut out then either.

## Status

Tested on the phone on 28 December 2026 with a fake phone line: warning on the call screen and in the call log, lookup from the notification and the call log, automatic recording. On 31 December also: a conference that one party leaves, two hidden callers, recording stopped by hand. With a very small limit a recording ended properly and the message appeared; the storage itself was not filled. The recordings tab was tested the same day: play, cut, rename, delete and the share sheet, in light and dark. On 1 January 2027 again with a new recording, also a damaged one. With the fake line the recording is shorter than the call, because the modem carries no voice and the sound driver refuses most reads. "Who is it?" was tested while ringing, in a call, with the answer fetched before, and offline with a second try; not with a contact as the caller. A real SIM call has not been tested, so both voices in the recording are not confirmed yet.

`test/recording/run.sh` plays these cases against the recording code on the computer; with `android.jar` as argument it also tests the recordings tab. `test/build.sh OUT.apk` does the same and builds the fake call app. Register its line once, then ring:

```
adb shell telecom register-phone-account vince.dialertest/.FakeLine test 0 Test
adb shell telecom set-phone-account-enabled vince.dialertest/.FakeLine test 0
adb shell am start -n vince.dialertest/.CallActivity --es number 02120000000
```

Without `--es number` the caller is hidden. A second call while the first is answered shows call waiting, and "Merge" on the call screen makes a conference.

## Interface to Vince

- `content://vince.hub.calls/check?number=` returns `level` (0 none, 1 suspect, 2 spam), `label` and `source` from
  local data. Only the preinstalled `com.android.dialer` may read it.
- `content://vince.hub.calls/ask?number=` returns `ready` and `text`. With `wait=1` it waits for the answer of the website;
  without it the lookup only starts if the user turned on automatic lookup.
- `vince.hub.LOOKUP` with a `tel:` URI opens the lookup screen, `vince.hub.CALL_FILTER` the call filter.
