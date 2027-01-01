# Questions

**Where is the download?**
There is none: the project is in the test phase and a finished zip has never been flashed. The original ROM also contains files of Xiaomi and Qualcomm that this project may not pass on. [`rom/build.sh`](../rom) makes the zip from the original one on your own computer.

**Does it work on my phone?**
Only on `vince`: Redmi 5 Plus, in some countries sold as Redmi Note 5. Not on the Redmi Note 5 Pro (`whyred`) or the Redmi 5 (`rosy`).

**Do banking apps work?**
Eleven were opened, and eight showed their sign-in form without a warning. Nobody has signed in yet, so a block after that is possible. Contactless payment will most likely not work, see [security](SECURITY.md#apps-that-check-the-device).

**Can Play Integrity be fixed?**
Not honestly. The security chip of this phone cannot sign the proof Google wants, and this project does not fake it.

**Is it rooted?**
No. Vince works through [Shizuqu](https://github.com/bugragungoz/shizuqu), which starts with the phone and has the rights of `adb`, not of root.

**Can I root it?**
Not with what is in this repo. The kernel has no KernelSU, `KPROBES` is off and [`kernel/build.sh`](../kernel) stops if root code is turned on. You can change that in your own copy. KernelSU supports kernels like this 4.19 only up to version 0.9.5, so plan for manual work. It has not been tried on VinceOS, and with root the protections described in [security](SECURITY.md) no longer hold.

**Are Google apps included?**
No. Flash NikGapps Core right after the ROM, before the first start, see [install](INSTALL.md#flash). It holds only the Play Store, Play services and the sync of contacts and calendar, about 280 MB. Larger packages bring apps that the ROM already has. Google then updates its parts itself.

The Play Store and push messages work with it. Apps that insist on Play Integrity do not, see [security](SECURITY.md).

**Can I update without a wipe?**
From a zip made by `build.sh` to a newer one it should work, but this has not been tested. The original ROM's own updates undo every change, and your encrypted data will not open.

**Why does it say August 2026 as the patch level?**
Because that is the date of the original build. The December system files can be added when building, see [the ROM scripts](../rom/README.md#december-patches); the date shown stays the same for now.

**Is call recording heard by the other side?**
The phone app plays no tone and no message. This was not checked on a real SIM call yet. In many countries you have to tell the other person, so check the law first.

**Something does not work.**
Look at [what is still open](FIXES.md#still-open), then [report it](https://github.com/bugragungoz/VinceOS/issues/new/choose).
