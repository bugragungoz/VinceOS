# Night task 4: dialer and documents

30 December 2026. Branch `claude/night-dialer-docs`. Nothing here was tested on the phone.

## Dialer, fixed

| Problem | Now |
|---|---|
| Automatic recording gave up after its first success, so nothing was recorded when the Dialer ended the file while a call went on: one party left a conference, or a second hidden caller hung up | starts again as long as a call is active |
| Recording stopped by hand started again when that call joined a conference | stays off, also for the calls inside the conference |
| An error while stopping (full storage, very short call) could leave the recorder and the microphone open | the recorder is always released |
| Without the microphone permission it tried again several times | one try |
| The Settings row looked up contacts on the main thread | in the background |

New test: `dialer/test/recording/run.sh`, 16 cases, runs in the `dialer` workflow. All pass; the old code fails four of them. The fake call app can now make conferences and hidden callers.

**No sound to the other side.** The recording code uses only `MediaRecorder` with the source `VOICE_CALL`; it has no player or tone generator. Android itself can play a recording tone, but only if the carrier settings ask for it. The default is off and no carrier file in AOSP turns it on. To check with the SIM in use:

```
adb shell dumpsys carrier_config | grep play_call_recording_tone
```

## Dialer, known and not changed

- Starting a recording and creating its file run on the main thread, as in the original Dialer.
- If the storage fills up during a call, the file can be unplayable and no message is shown.
- If the call screen crashes, a hidden unfinished file stays until Android removes it.
- When recording starts again, it makes a second file.

Built on 31 December: free space is checked before recording, and a recording ends properly with a message before the storage is full.

## Test on the phone

1. Install the new `vince-dialer.apk` as in [the dialer README](../dialer/README.md#install), and the test app from `dialer/test/build.sh`.
2. One call with a number: one file, playable.
3. A second call while the first is active, then "Merge", then let one party leave: recording goes on.
4. Two hidden callers, the second hangs up first: the first is still recorded.
5. Stop recording by hand, then merge: stays off.
6. Afterwards record a voice memo. It works only if the microphone is free.
7. To go back, put the old `Dialer.apk` in place, delete `oat` and `touch` the folder.

## Documents, fixed

- README: rewritten as a ROM page. New: the finished zip was never flashed, unsigned files are ignored by Android, untested items, licences per folder.
- Install guide: the check for Shizuqu looked at the service, which runs even when the server does not.
- Security: the count of root certificates was from before the December files; `SIGN_KEYS` and `DECEMBER` were not mentioned.
- All links inside the repository work. The linked repositories exist (checked with git). GitHub web pages could not be opened from here.
- 4K video and sensors are listed as working, but the only record is an earlier version of the README. Please confirm.

## Licences and credits

- Apache-2.0 and GPL-2.0 texts are there. The translations for Material Files and Etar follow GPL-3.0, the one for the camera MIT. Those two licence texts are missing and should be added to `translations/`, which this task may not touch.
- The bundled apps are not in the repository. Whoever passes on a finished zip must also offer the source of the GPL apps and of the kernel.

## Search for personal data

Current files and all branches, about 1050 versions of files.

| Searched | Found |
|---|---|
| Private keys, access tokens, passwords | none |
| IMEI, serial numbers, MAC addresses, network names, coordinates | none |
| Home folders and computer names | none |
| Phone numbers | one example number with a real Turkish mobile prefix and ascending digits, in app texts and tests |
| Name and private e-mail address | not in any file, but **in the author line of commits**, together with links to Claude sessions |
| Brand names used as examples | banks and chat apps in the app's code and tests. In the history also in invented SMS samples and in a removed page with results per bank |
| E-mail addresses in kernel patches | the public addresses of the patch authors; they must stay |
| Pictures | no metadata, nothing personal visible |

The search used patterns, so a name written in plain text can be missed.

## Before the repository could be public

1. The commit history shows the owner's name and private address. Either accept that or publish a fresh repository with one first commit and a `noreply` address. Rewriting this one is the owner's decision.
2. A fresh repository also leaves behind the removed bank page, the SMS samples and the old branches.
3. Do not copy the draft release `rom-boot`: it has the ROM's `boot.img` and Dialer.
4. Add the GPL-3.0 and MIT texts.
5. Replace the example phone number, and decide whether brand names stay in the app.
6. Check the complaint site's terms before offering the lookup to others.
7. Flash the finished zip once on a phone that may be wiped.
