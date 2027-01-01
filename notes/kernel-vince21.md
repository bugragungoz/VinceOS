# vince21: faster memory

`vince20` plus patches 0186 and 0187. Only the boot image changes. Both were found while [comparing other kernels](other-kernels.md).

| Patch | What it does |
|---|---|
| 0186 | The memory bus has two clocks: one for requests that count always, one for requests that count only while the processor is awake. The device tree named the first one twice, so each request overwrote the other and the processor often got a slower memory than it had asked for. By L1ghtzin, for a Motorola phone with the same chip |
| 0187 | When the address range of the camera's scratch buffers is full, the driver no longer writes past the end of its list, and a failed mapping is no longer reported as a success. Only the camera service can get there. By SHANDZIN, from the same kernel |

## Measured

The time to read a 150 MB file four times from memory, screen on, 12 runs each, milliseconds. Three rounds with `vince21`, and two with `vince20` in between.

| | vince20, median | vince21, median |
|---|---|---|
| One reader | 843, 843 | 626, 629, 628 |
| Four readers at once | 1414, 1452 | 1043, 920, 989 |

About a quarter to a third less time. With `vince20` the runs also differed more from each other.

Not faster: filling memory (the same within 2 %), reading with the screen off, and the cold start of five apps, where the differences go both ways and stay within the noise. The original author saw the clock go from 100 to 931 MHz. That is not what happened here: the clock cannot be read without root, but `vince20` was never that slow.

Not measured: battery use. The memory may now run faster while the phone is in use, and the second clock may rest when the processor sleeps.

## What was built

[Workflow run 53143101970](https://github.com/bugragungoz/VinceOS/actions/runs/53143101970), commit `674d85b`. Except for the name, the config is the one of `vince20`.

SHA-256 of `boot-vince.img`: `cdd67190be902839599be1f2e7d64a92d409fde302787effa74db99a3d2803a4`

On the phone since 1 January 2027. Tested: one start each of this build and the one before it, which had only 0186; then SELinux enforcing, encryption, Wi-Fi, a photo, and [`rom/test/device-smoke.sh`](../rom/test/device-smoke.sh) without a finding. The speed was measured again with this final build.

## Going back

Flash the boot image of `vince20` in OrangeFox.
