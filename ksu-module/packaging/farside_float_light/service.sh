#!/system/bin/sh
set -eu
MODDIR=$(cd "$(dirname "$0")" && pwd -P)
PARENT=/data/system/theme_magic/users/0
ROOT=$PARENT/farside_float_light
PREVIOUS=$PARENT/.farside_float_light.previous
TAG=FarsideFloatLight

active() {
    [ -f "$MODDIR/service.sh" ] && [ ! -e "$MODDIR/remove" ] &&
        [ ! -e "$MODDIR/.uninstalling" ] && [ ! -e "$MODDIR/disable" ] || exit 0
}

verify() {
    [ ! -L "$1" ] && (cd "$1" && sha256sum -c "$MODDIR/resources.sha256" >/dev/null 2>&1)
}

metadata() {
    chown -R "$(stat -c %u:%g "$PARENT")" "$1"
    find "$1" -type d -exec chmod 0755 {} +
    find "$1" -type f -exec chmod 0644 {} +
    restorecon -RF "$1"
}

count=0
while [ ! -d "$PARENT" ]; do
    active
    count=$((count + 1))
    [ "$count" -le 120 ] || { log -p e -t "$TAG" "Theme directory unavailable"; exit 1; }
    sleep 2
done
exec 9<"$MODDIR/service.sh"
flock -n 0 <&9
active
[ ! -L "$ROOT" ] && [ ! -L "$PREVIOUS" ] || exit 1
if [ ! -e "$ROOT" ] && [ -d "$PREVIOUS" ]; then mv "$PREVIOUS" "$ROOT"; fi
if verify "$ROOT" 2>/dev/null; then
    metadata "$ROOT"
    rm -rf "$PREVIOUS"
    log -p i -t "$TAG" "Rear presets verified"
    exit 0
fi

stage=$(mktemp -d "$PARENT/.farside_float_light.XXXXXXXX")
cleanup() {
    if [ ! -e "$ROOT" ] && [ -d "$PREVIOUS" ]; then mv "$PREVIOUS" "$ROOT"; fi
    rm -rf "$stage"
}
trap cleanup EXIT
trap 'exit 1' HUP INT TERM
cp -R "$MODDIR/mibackscreen_resources/." "$stage/"
verify "$stage" || { log -p e -t "$TAG" "Resource verification failed"; exit 1; }
metadata "$stage"
active
rm -rf "$PREVIOUS"
if [ -d "$ROOT" ]; then mv "$ROOT" "$PREVIOUS"; fi
mv "$stage" "$ROOT"
rm -rf "$PREVIOUS"
log -p i -t "$TAG" "Rear presets installed and verified"
