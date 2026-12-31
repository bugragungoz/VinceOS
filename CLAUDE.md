# Working on this repo

Read `notes/STATUS.md` first. It says what runs on the phone, what is open and what needs the owner.

## Rules from the owner

- Talk to the owner in Turkish, short and plain. Everything in the repo is in English.
- Keep the repo small and professional: short READMEs, plain sentences, no emoji, no hype, no Python tooling of our own.
- New features: propose, let the owner choose, then build. Bug fixes do not need to wait.
- Never bypass Play Integrity or make the phone look like another model. Root is not wanted for now.
- Never message anyone or open issues or pull requests in other people's repositories.
- No personal data in the repo: names, e-mail, serial, IMEI, network names, home paths. No ROM zips, APKs, keys or partition images either.
- The repo is public by the owner's choice. Do not publish releases.
- Spending money or opening accounts is up to the owner.

## Facts that cost time to learn

- Kernel: only Android clang r563880c produces a kernel that boots. Use the `kernel` workflow. The ROM's `boot.img` is in the draft release `rom-boot`.
- One risky kernel change per build, so an effect can be measured.
- The phone has no root. The `shell` user (through Shizuku) cannot read most of `/sys` or write `/dev/input`.
- `/vendor` is full; `/product` has about 600 MB free.
- Android rereads a system app's manifest only if its folder is newer than the cached copy.
- The Vince signing key is only on the owner's computer. Builds elsewhere stay unsigned.
- Nothing can be flashed or tested on the phone from the cloud. Say "not tested on the phone" until it is.

Commits end with a `Co-Authored-By` line.
