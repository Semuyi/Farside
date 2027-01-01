#!/system/bin/sh
set -eu
MODDIR=${0%/*}
: > "$MODDIR/.uninstalling"
exec 9<"$MODDIR/service.sh"
flock 0 <&9
PARENT=/data/system/theme_magic/users/0
rm -rf "$PARENT/farside_float_light" "$PARENT/.farside_float_light.previous"
log -p i -t FarsideFloatLight "Rear presets removed"
