# vince22: two camera fixes

`vince21` plus patches 0188 and 0189. Only the boot image changes.

Neither is open to a normal app: the camera service would have to send wrong values.

| Patch | What it does |
|---|---|
| 0188 | The list of shared buffers of a camera stream is released once, whatever count the service gives. An error while reading it no longer leaves a lock held, which would have stopped the camera until a restart, and is no longer reported as success |
| 0189 | A focus position below zero is refused. It read memory before the start of the focus table |

Both come from a change in [SHANDZIN's kernel](https://github.com/SHANDZIN/kernel_motorola_msm8953) for Motorola phones with the same processor, `640941389`. They were written again for our source; the check in the third focus function is our own.

## Left out of the same change

| What | Reason |
|---|---|
| Size of the buffers in the JPEG copier | A real fix, but for `CONFIG_MSM_JPEGDMA`. It is off, and the phone has no such hardware |
| Order of `media_device_init` | Runs once at the start. The ROM's camera service finds the cameras with the present order |
| Order of steps when the focus driver closes, a swapped field, more log lines | No fault behind them was found |

## What was built

[Workflow run 53148777249](https://github.com/bugragungoz/VinceOS/actions/runs/53148777249), commit `ed681b3`. Except for the name, the config is the one of `vince21`.

SHA-256 of `boot-vince.img`: `16c2fc6eed7c7efeb1408ee0675c09af7eb666cce34c0691ca6242d709e095f0`

On the phone since 1 January 2027. What was tested is in [STATUS](STATUS.md).

## Going back

Flash the boot image of `vince21` in OrangeFox.
