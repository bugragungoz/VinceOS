# Included by device/xiaomi/vince/device.mk.

# Power modes, Shizuku at boot, link protection
PRODUCT_PACKAGES += \
    init.vince.power.rc \
    init.vince.rc

# Vince and the apps it opens. Their authors signed them.
PRODUCT_PACKAGES += \
    Vince \
    Shizuqu \
    SDMaid \
    MaterialFiles \
    VinceFolders \
    GrapheneCamera \
    IRBlaster \
    VLC \
    LocalSend

# Android unpacks compressed libraries only for apps outside the system.
PRODUCT_COPY_FILES += \
    $(call find-copy-subdir-files,*.so,vendor/vince/apps/Shizuqu/lib/arm64,$(TARGET_COPY_OUT_PRODUCT)/app/Shizuqu/lib/arm64) \
    $(call find-copy-subdir-files,*.so,vendor/vince/apps/MaterialFiles/lib/arm64,$(TARGET_COPY_OUT_PRODUCT)/app/MaterialFiles/lib/arm64) \
    $(call find-copy-subdir-files,*.so,vendor/vince/apps/VLC/lib/arm64,$(TARGET_COPY_OUT_PRODUCT)/app/VLC/lib/arm64)

# Overlays: hidden icons, random Wi-Fi MAC address, Material 3 colours, Turkish texts
PRODUCT_PACKAGES += \
    vince.launcher.hide \
    vince.wallpaper \
    vince.wifi.mac \
    $(foreach f,$(wildcard vendor/vince/overlays/vince.material.*),$(notdir $(f))) \
    $(foreach f,$(wildcard vendor/vince/overlays/*.turkish),$(notdir $(f)))

# vendor/lineage takes this file instead of its own.
$(call soong_config_set,lineage_bootanimation,prebuilt_file,vendor/vince/bootanimation.zip)
