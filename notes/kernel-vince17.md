# vince17: security and stability fixes, third round

`vince16` plus patches 0113-0137, built with clang r563880c. On the phone since 31 December 2026; what was tested is in [STATUS](STATUS.md). Only the boot image changes.

The one to have: 0113. The fix for CVE-2026-143204 (any app could become root, 0042) had a hole of its own, closed upstream in September 2026.

## What was read, up to 30 December 2026

- CIP 4.19 `cip135..cip138`. `cip138` is the newest.
- The stable trees 5.10 to 7.4, for bugs that 4.19 has too, and mainline.
- Every later commit that names one of our 112 patches as its cause (`Fixes:`). Result: 0113. The other hits were already here.
- Trees of related MSM8953 phones with commits until 14 December 2026, LineageOS msm8937, sm6150 and sm8250. The Mi-Thorium tree could not be downloaded and was not read.
- The Android and Qualcomm bulletins of September to December 2026 were read for `vince13`; the result is in [that note](kernel-vince13.md#qualcomm-and-android-bulletins) and was not repeated.

## What changed

25 patches, about 170 lines added and 40 removed. Every patch names its source commit in the first line. "Same" means that the changed lines are those of the source commit.

| Patch | Source | Bug | Reached by | Against the original | Risk |
|---|---|---|---|---|---|
| 0113 | `53680d587b84` | Completes 0042: a closing socket got around the check | App | By hand, one line in another function | Low |
| 0114 | `e84bb99b8176` | IPv4 and IPv6 routes mixed up on receive, reads past the object | Same Wi-Fi | By hand, other files, same checks | Low |
| 0115, 0116 | `7932de9e38d9`, `0d32f3abca11` | Old acknowledgements accepted by TCP | Network | Same | Low |
| 0117 | `a1286e906de3` | Missing memory barrier: another core sees half-made memory data | App | Same | Low |
| 0118 | `746f39d25f4f` | USB endpoint left behind after a control transfer endpoint is removed | USB device | Same | Low |
| 0119, 0120 | `6d31e5fb5f44`, `42dc70c3005e` | Freed memory and a leak when a serial adapter or modem is unplugged | USB device | Same | Low |
| 0121 | `adf5fb3f171c` | Wrong data on USB storage | USB stick | Same | Medium: every USB host transfer |
| 0122 | `afbe653ed22c` | Clock read could mix old and new offsets | App | Same | Low |
| 0123 | `bbacc950c457` | File position race in shared memory files | App | Same | Low |
| 0124 | `21b719c188a4` | A blocked signal was delivered | App | Same | Medium: every signal |
| 0125 | `f138656ce932` | Freed memory while a kernel table is resized | App | Same | Low |
| 0126 | `da6c9ea0a66c` | IPv6 address check went on after the address was removed | Network | Same | Low |
| 0127 | `c5b4da1f403a` | Freed memory when a TCP handshake is repeated | Network | Same | Low |
| 0128 | `22fd3c29a5a3` | f2fs read the file size twice. `/data` is ext4 here, so only for other media | App | Same | None on this phone |
| 0129, 0130 | `63c35b8fce77`, `baf246d6680b` | Reads past the packet in USB network adapters | USB device | Size written out, `struct_size_t()` is missing in 4.19 | Low |
| 0131 | `7b32bee7db82` | A bad packet layout stopped the kernel; now the packet is dropped | Network | No debug warning | Low |
| 0132 | `b56599dde0a5` | Data after the end of a TCP connection was merged | Network | One of two places; 4.19 does not merge in the other | Low |
| 0133 | `4fcc808ff30d` | A core could still use the old page after a copy | App | Function has another name | Medium: every copied page |
| 0134 | `8967e16646a9` | USB microphone could report more data than fits | USB device | Same | Low |
| 0135 | `8a10a624996f` | Endless recursion in the Magic Mouse driver | USB or uhid device | By hand, same check | Low |
| 0136 | `da5ca75ba334` | Storage full: ext4 dropped unwritten data and `fsync` still said success | App | Loop is in another function | Low |
| 0137 | `ff7c9d941974` | The same for a failed change of a new file's blocks | App | Function has another name | Low |

Compared again with the originals: locks, use counts and error paths. A test tree with the exported patches is identical to the tree that was compiled, and the build has no warning in the changed files.

There is no risky branch. The only candidate was `eb65e8c7bd0a`, a new lock in f2fs against data loss after `fsync`, and `/data` on this phone is ext4.

## How to test

1. Copy `boot-vince.img` from the workflow run and write it as in the [kernel README](../kernel/README.md#flash).
2. `adb shell uname -r` shows `perf-vince17`. The phone starts, SELinux is enforcing.
3. Wi-Fi off and on ten times, also with the screen off. Mobile data if there is any. Hotspot. An IPv6 site. A VPN app.
4. USB: copy a file of 1 GB or more to a USB stick and back and compare `sha256sum`. This checks 0121. Then a USB sound card with microphone, and a USB network or serial adapter if there is one. Unplug each while in use.
5. Open about 20 apps, camera, video, a game, a browser with many tabs.
6. After a day: `adb shell dmesg | grep -iE "BUG|WARNING|refcount|use-after-free|rcu.*stall"` shows nothing that `vince16` does not show.

## Going back

Write the `vince16` boot image the same way. Nothing on disk changes with `vince17`, so no wipe and no other step is needed.

## Looked at and left out

### Related phones

| Commit | Reason |
|---|---|
| RPM interrupt, display null pointer, MTP open, camera segment size, video timeout, USB extcon state | Already here: 0027, 0005, 0007, 0008, 0111, 0110 |
| `49a27fee379e` call `psci_cpu_suspend_enter()` directly | Same function behind one more call. No bug |
| `fc2a21bbc77f` clear the camera status after an interrupt | No description and no known error on this phone. Look at it if the camera ever reports CAMIF errors |
| `51e7cbe88d14` room for extra data in NV12 buffers | Changes the buffer size that closed video libraries were built with. Fifth bug scan found no broken frames |
| `50eedeb9aa56` longer regulator names | Only matters for names over 63 characters; no such error is known here |
| `beed96b35f57` minidump number | Only removes a warning at start |
| `e83e92890d32` backlight | Newer power chip (PMI8998, PM660L) |

### CIP and stable

| Fixes | Reason |
|---|---|
| Binder `TF_UPDATE_TXN`, SCTP (this was wrong, it was on until `vince18`), Bluetooth, KSM, userfaultfd, GRO lists, saved SYN, socket migration | Not in this kernel, or off |
| IP fragments, IPv6 route walker, TCP default algorithm, tun, netlink groups | Need user namespaces or rights that apps do not have |
| `listen()` failure, IGMP, TCP collapse limit, window scale | Small leak, CPU time or function only |
| cfg80211 | Code is newer, or the Wi-Fi driver of this phone does not use it |
| USB gadget (FunctionFS), dwc3 | Only the system can reach it, or other code |
| Device mapper, SELinux policy, eMMC | Need root or run only at start |
| Crafted ext4, exFAT and FAT volumes | Newer code, or only wrong results without memory errors |
| `5f972f5bd870` ext4 lockup in `rmdir` | Needs folders that ignore case; `/data` here is made without that feature |
| `385b49a1f34b` ext4 lockup in writeback | Needs a change of the journal mode of a file, which apps may not do |
| `e5e883ffe523`, `efed900f9af2`, `7076636702a5` ext4 | Large attributes are off; 4.19 already stops at this error; only a wrong return value for project quota |
| ALSA core | Apps cannot open the sound devices |
| fork, perf, timers, arm64 batched unmap | 4.19 is written differently |

The list for `cip135..cip137` and the security round before this one is in the [kernel README](../kernel/README.md) and in [the vince13 note](kernel-vince13.md).

## Open questions for the owner

None. Flash when there is time for step 4 of the test.
