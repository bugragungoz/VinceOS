# Other kernels

Kernels for `vince` and for phones with the same chip, compared with ours on 1 January 2027. The question was which real bug fixes we miss. Root, overclocking, other voltages, faster charging, a 1000 Hz timer and screen colour mods were left out from the start.

CIP, the stable trees and the Qualcomm bulletins are read for every round of our own; see [vince19](kernel-vince19.md) and [vince20](kernel-vince20.md). `cip138` is still the newest CIP release.

## What was read

| Kernel | Newest commit | |
|---|---|---|
| [SHANDZIN msm8953](https://github.com/SHANDZIN/kernel_motorola_msm8953), 4.19.325 | 31 December 2026 | Same chip, Motorola. The only other 4.19 tree with steady work of its own |
| [fruzz3 msm8953](https://github.com/fruzz3/android_kernel_xiaomi_msm8953), branch `daisy-4.19` | 1 December 2026 | Same chip, Mi A2 Lite |
| [LineageOS msm8953](https://github.com/LineageOS/android_kernel_qcom_msm8953), branch `lineage-20`, 4.9 | 25 December 2026 | Same chip, older kernel, same Wi-Fi driver |
| [Mi-Thorium](https://github.com/Mi-Thorium/kernel_msm-4.19) | October 2026 | Nothing new since `vince18` |
| [halibw msm8953](https://github.com/halibw/kernel_msm8953_4.19) | February 2024 | Nothing new since `vince18` |
| [biarindeh vince](https://github.com/biarindeh/kernel_xiaomi_vince-4.19) | 15 December 2026 | One commit without history, so its changes cannot be read one by one |

## Taken into [vince21](kernel-vince21.md)

| Fix | Why |
|---|---|
| SHANDZIN `35153ff6b` | Two requests for memory speed went to the same clock, and one overwrote the other. Our source had the same line |
| SHANDZIN `ea86fb5ae` | A camera driver wrote past the end of a list when its address range was full, and reported success after a failed mapping |

## Looked at and left out

| Fix | Reason |
|---|---|
| LineageOS `6607afe24`, 5 GHz networks are not found | Only the scan that runs in the Wi-Fi chip is cut to 8 channels. `gEnableDirectedScanOffload=0` turns it off here, and the phone finds networks at 5220 and 5560 MHz |
| LineageOS `bba1430be`, crash with WPA3 access points | The copy stays inside both buffers in our source. The change also drops the saved answer of every network without a key list. Worth another look if the phone ever restarts while joining a WPA3 network |
| LineageOS `e53a52ede`, `b87f92709`, real-time mutex | Already in the source ours is built from |
| LineageOS `22923c012`, `d01f0478f`, `f80cc6775` | Building with newer headers; NFC, which the phone does not have |
| SHANDZIN `62afb62e6`, `88e956719` and fruzz3 `54ea706a3`, cache syncs of camera buffers | Patch 0008 solves it at the cause: the buffers are mapped as one piece |
| SHANDZIN `92d4e883c`, Wi-Fi events before sleep | At worst one extra pass through an empty queue |
| SHANDZIN `7282e6414`, time limit of the voltage meter | Only matters when the meter does not answer at all. The shorter limit could end a slow reading |
| SHANDZIN `d170837b7`, answers of the secure world | Matters only when an app passes overlapping buffers. Nothing on the phone is known to do that |
| SHANDZIN `640941389`, camera buffers | Small leaks when the camera service passes wrong values. Real, but the change also touches the focus and JPEG code; left for the next round |
| SHANDZIN `eca67e452`, `bae5f19e3` | The memory split of that phone's cameras; names of debug files |
| fruzz3 `62d4ce192`, USB debugging late after a start | It removes code that our charger driver never had |
| fruzz3 `53c58dcf7`, flash | The switch is the last entry in the device tree here, as the old code expects |

Nothing was copied without reading it against our own source, and nothing was sent to these projects.
