# Contributing

Reports from other `vince` phones help most, because everything so far was tested on one.

## Report a problem

Look at [what is still open](FIXES.md#still-open), then use the [form](https://github.com/bugragungoz/VinceOS/issues/new/choose). Vince can write a problem report without personal data; read it before you send it. For a security problem that others could use, name only the part it is in, not the steps: the form is public.

Please do not report problems of this ROM to LineageOS or to the makers of the base ROM.

## Send a change

- One subject for each pull request. Say what was wrong, and what you tested on a phone. "Not tested on the phone" is a fine answer, a guess is not.
- A patch from another project keeps its author and names its source.
- Shell scripts pass `shellcheck` and have a test in [`rom/test`](../rom/test). For the app, run `./gradlew testDebugUnitTest lintRelease` in `app`.
- Write plain English. Texts on the screen also need Turkish.

## What does not get in

- Root, a way around Play Integrity, or another phone's identity to fool apps
- Closed source apps, and firmware, keys, ROM zips or APKs as files in the repo
- Anything that sends data about the phone without being asked
