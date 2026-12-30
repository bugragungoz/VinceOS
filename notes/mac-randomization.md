# vince14: random MAC addresses on Wi-Fi

`vince10` plus patch 0108, and an overlay that turns the setting on. It does not contain `vince11` to `vince13`. In `vince15` it is together with the security fixes of `vince13`. Tested on the phone on 30 December 2026: Wi-Fi connects, another device on the network sees the random address, Wi-Fi off and on 10 of 10, hotspot works. Not tested: router restart, a night of standby.

## Cause

The address changed in Linux, but not in the Wi-Fi chip. Line numbers are for `imren0x/msm-4.19` at `dd9b202f7`, below `drivers/staging/prima/CORE`.

1. Android sets a random address when Wi-Fi starts, before each connection and after each disconnect (`ClientModeImpl.java`, `configureRandomizedMacAddress`).
2. The Wi-Fi HAL normally takes `wlan0` down, sets the address and brings it up again (`hardware/interfaces/wifi/aidl/default/wifi_iface_util.cpp:53`). The device tree turns this off: `WIFI_AVOID_IFACE_RESET_MAC_CHANGE := true` (`mithorium-common/BoardConfigCommon.mk:255`), added in 2021 to repair the hotspot. The address is set while `wlan0` is up.
3. `__hdd_set_mac_address()` (`HDD/src/wlan_hdd_main.c:9287`) only writes `macAddressCurrent` and `dev_addr` (lines 9343, 9344).
4. The SME session and the self station in the firmware get their address only when the interface opens: `hdd_init_station_mode()` (`wlan_hdd_main.c:9640`), `csrRoamOpenSession()` (`SME/src/csr/csrApiRoam.c:16345` and `16365`), `WDI_ProcessAddSTASelfReq()` (`WDI/CP/src/wlan_qct_wdi.c:12354`). They keep the old one.
5. Authentication and association use the session's address (`MAC/src/pe/lim/limSendManagementFrames.c:3899` and `2631`), so the access point sees the old address. `wpa_supplicant` calculates the WPA keys with the new one. The keys differ and the 4-way handshake fails.

This comes from reading the source. No log of a failed connection was available, and the HAL in the ROM was not inspected, only the source it should be built from.

A second bug in the same function: lines 9335-9342 replace the first entry of the address table that does *not* match. After a few changes a new hotspot can get the address of `wlan0`.

## Other trees

| Tree | Driver function | Setting |
|---|---|---|
| LineageOS msm8937 (24.0), msm8953 (21), Motorola sdm632 (23.0), Fairphone 3 (22.2) | Identical to ours | Off |
| Newer branches of `imren0x/msm-4.19` | Identical to ours | |
| Project-Nightcord `mithorium-common`, `lineage-23.2` | | Turned on in `5ae527184706` on 20 August 2026, one day after our ROM. The HAL option is still there. Off in its `lineage-24.0` |

No tree with a working setup and no ready fix was found. A build from [`rom/source`](../rom/source) uses that commit, so it needs patch 0108 to connect.

Scans are separate: the driver already supports a random address for scans (`gEnableMacAddrSpoof=1`, `HDD/src/wlan_hdd_cfg80211.c:9335`) if the firmware reports it. Nothing was changed there. Whether it works on this phone was not checked.

## Fix

If `wlan0` is open, the driver stops the background scan, closes its session, changes the address and opens the session again. This removes the old address from the firmware and adds the new one, with the same code that runs when Wi-Fi is turned off and on. Android does not see `wlan0` go down. The table search is corrected too.

Rebuilding the HAL without the option was not chosen: it could break the hotspot again.

## Risk

- With the overlay missing, Android does not change the address of `wlan0`, so the new code does not run in normal use.
- Each change costs a short session restart. If the firmware does not answer, it can block network settings for up to 15 seconds. The driver then keeps the old address and reports an error.
- Reconnecting with the screen off (patch 0041) uses the new code too and must be tested again.
- The hotspot has its own function with the same table bug. It works today and was left alone.
- Networks that know the phone by its address (MAC filter, fixed IP) see a new device. Use "device MAC" for them.

## Test

Before going to recovery, keep the current `vince10` image at hand and build the overlay:

```
vendor/wifi-overlay/build.sh "$ANDROID_HOME/platforms/android-36/android.jar" out
```

Sign `out/vince.wifi.mac.apk` like the [Turkish texts](../translations).

Optional check of the cause, on the computer, in the ROM's vendor image: this text must be missing from the Wi-Fi HAL (`vendor/bin/hw/android.hardware.wifi*`). If it is there, the HAL does take `wlan0` down and the cause above is wrong.

```
grep -c "wait for driver ready failed" android.hardware.wifi*
```

1. Flash the `boot-vince.img` of the `vince14` build as in [kernel](../kernel/README.md#flash). `adb shell uname -r` must end in `vince14`. Wi-Fi must connect as before.
2. Note the real address: `adb shell ip link show wlan0`.
3. In OrangeFox, mount Product writable, then:

   ```
   adb push vince.wifi.mac.apk /product/overlay/vince.wifi.mac.apk
   adb shell "chmod 644 /product/overlay/vince.wifi.mac.apk; chcon u:object_r:system_file:s0 /product/overlay/vince.wifi.mac.apk; ls -lZ /product/overlay"
   ```

4. Start Android. The first command must show `[x]`, the second turns on Wi-Fi details in the log:

   ```
   adb shell cmd overlay list com.android.wifi.resources
   adb shell cmd wifi set-verbose-logging enabled
   ```

5. Connect. In the network's details, Privacy must be on "randomized MAC". `ip link show wlan0` must show another address than in step 2, and **the router's device list must show the same new one**. The router is the real proof.
6. Turn Wi-Fi off and on, 5 times. It must connect each time, in about 6 seconds.
7. Switch to "device MAC" and back. Both must connect.
8. Screen off, router off and on: back within about 10 seconds, as with `vince9`.
9. Hotspot next to Wi-Fi, then Wi-Fi alone again. `ip link` must not show one address twice.
10. Leave it for a night. `adb shell dmesg | grep -iE "wlan|wcnss|session"` must not show "session did not close" or "Failed to open the session again".

If it does not connect, save these before going back. They contain network names and addresses, so do not put them in the repo:

```
adb logcat -d -b all > wifi-log.txt
adb shell dmesg > wifi-dmesg.txt
adb shell ip link > wifi-link.txt
```

In the log, look for `SetMacAddress succeeded` (address accepted) and for `4-Way Handshake failed` or a wrong password message (addresses still differ).

At the end: `adb shell cmd wifi set-verbose-logging disabled`.

## Go back

Quick, without flashing: "device MAC" for the network. Complete: delete `/product/overlay/vince.wifi.mac.apk` in recovery, start Android, and flash `vince10`. Remove the overlay first or together with the kernel, because Wi-Fi does not connect with the overlay and `vince10`.

After a good test, add the overlay to `rom/build.sh` and correct [FIXES](../docs/FIXES.md) and [STATUS](STATUS.md).
