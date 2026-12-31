# Included by device/xiaomi/vince/BoardConfig.mk.
TARGET_KERNEL_CONFIG_EXT := vendor/vince/vince.config
TARGET_FS_CONFIG_GEN += vendor/vince/config.fs
BOARD_VENDOR_SEPOLICY_DIRS += vendor/vince/sepolicy
# The device tree keeps 900 MB of product free for Google apps. With our apps that is more than the super partition has.
BOARD_PRODUCTIMAGE_PARTITION_RESERVED_SIZE := 629145600
