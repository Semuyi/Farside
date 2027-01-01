#!/system/bin/sh
[ "$BOOTMODE" = true ] && [ "$APATCH" != true ] || abort "! 请在系统内通过 KernelSU 或 Magisk 安装。"
case "$(getprop ro.product.device)" in
    popsicle|pandora) ;;
    *) abort "! 适用于小米 17 Pro（pandora）和 17 Pro Max（popsicle）。" ;;
esac
[ "$(getprop ro.build.version.sdk)" -ge 36 ] || abort "! 需要 Android 16 或更高版本。"
(cd "$MODPATH/mibackscreen_resources" && sha256sum -c ../resources.sha256 >/dev/null) ||
    abort "! 背屏增量资源校验失败。"
set_perm_recursive "$MODPATH" 0 0 0755 0644
for script in customize service uninstall; do
    set_perm "$MODPATH/$script.sh" 0 0 0755
done
ui_print "- 浮光、小狍和皮皮已校验，重启后可在背屏个性化的「创意时间」和「萌宠」中使用。"
ui_print "- 请在 LSPosed 中为 Farside 勾选主题商店。"
