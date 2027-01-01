# vince20: a small round

`vince19` plus patches 0181-0185. Only the boot image changes.

None of these is open to a normal app. They need the camera or sound service, or the sound processor, to send wrong values.

| Patch | What it does |
|---|---|
| 0181 | The register list that stops a camera stream is limited like the other lists. 0179 had left only the 16-bit limit |
| 0182 | A focus step of 0 no longer keeps the camera driver in an endless loop |
| 0183 | The sound model of the voice trigger must fit into its buffer. From Qualcomm |
| 0184 | The number of channels in a speaker event is checked. From Qualcomm |
| 0185 | The state of the speaker protection is checked before it is used as an index. From Qualcomm, and stricter than the original |

## What was read, on 1 January 2027

- CIP 4.19: `cip138` is still the newest, and the branch has nothing after it. `vince19` covers it.
- LineageOS msm8953, msm8937 and sm8250: no commits since 28 December 2026.
- The six Qualcomm sound fixes that `vince19` had left for later.
- The focus driver of the older camera code, by hand.

## Looked at and left out

| What | Reason |
|---|---|
| Voice trigger `2972cd2757` | Our source has its own check, which also allows the valid 4-byte reply. The newer fix would refuse that reply |
| Voice trigger `312431e92d`, `b94208325a` | The code they fix does not exist here |
| `HARDENED_USERCOPY_FALLBACK=n` | Still not tested. The kernel log cannot be read without root, see [vince19](kernel-vince19.md#for-the-next-build-hardened_usercopy_fallbackn) |

## What was built

[Workflow run 53133966180](https://github.com/bugragungoz/VinceOS/actions/runs/53133966180), commit `ebfb9cf`. Except for the name, the config is the one of `vince19`.

SHA-256 of `boot-vince.img`: `156d2945678f88990d82bef70f1c4961e79a3bd2efe99fdb1fa33f779371f51c`

On the phone since 1 January 2027. What was tested is in [STATUS](STATUS.md).

## Going back

Flash the boot image of `vince19` in OrangeFox.
