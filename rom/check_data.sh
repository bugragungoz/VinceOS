#!/sbin/sh
# Exit 0 if the ext4 feature $1 is set on userdata. Reads only.
tune2fs -l /dev/block/by-name/userdata 2>/dev/null | grep '^Filesystem features:' | grep -qw "$1"
