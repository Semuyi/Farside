#!/system/bin/sh
# ============================================================================
# 支持的管理器
#
#   KernelSU 系：官方 KernelSU 与 KernelSU-Next / Wild KSU / SukiSU-Ultra /
#                ReSukiSU / MKSU / RKSU 等分支，它们都继承 ksud 的安装环境，
#                一律设 KSU=true。
#   Magisk 系：官方 Stable / Beta / Canary 与 Kitsune Mask、Magisk Alpha 等
#                分支，都不设 KSU / APATCH。
#   APatch 未验证，安装时中止。
#
# 为什么不能靠 MAGISK_VER 判断「是不是 Magisk」：KernelSU 把它固定为
# v25.2 / 25200，APatch 固定为 v27.0 / 27000（两边官方文档都写明是为兼容
# 按 Magisk 版本判断的老模块）。所以 MAGISK_VER 有值不等于 Magisk，正确写法
# 是 KSU → APatch → 其余按 Magisk 兜底。
#
# 下面的提示语会原样显示给用户：说清现在是什么情况、接下来该怎么办。
# ============================================================================

MODID=mibackscreen_18_personalization

if [ "$BOOTMODE" != "true" ]; then
    abort "! 现在像是从 recovery 里刷入的。这个模块要用开机后的 KernelSU 或 Magisk 管理器来装：先重启回系统，在管理器里选「从本地安装」再选这个包。"
fi

if [ "$APATCH" = "true" ]; then
    abort "! 这台手机上装的是 APatch，这个模块目前只适配了 KernelSU 和 Magisk，APatch 上装不上也用不了。先别装了，换成 KernelSU 或 Magisk 再来。"
fi

if [ "$KSU" = "true" ]; then
    MOD_MANAGER=KernelSU
else
    MOD_MANAGER=Magisk
fi

DEVICE="$(getprop ro.product.device)"
MODEL="$(getprop ro.product.vendor.marketname)"
[ -n "$MODEL" ] || MODEL="$(getprop ro.product.marketname)"
[ -n "$MODEL" ] || MODEL="$(getprop ro.miui.marketname)"
case "$MODEL" in
    sdk_*|"") MODEL="$(getprop ro.product.model)" ;;
esac
ANDROID_VER="$(getprop ro.build.version.release)"
[ -n "$ANDROID_VER" ] || ANDROID_VER="未知"
SDK="$(getprop ro.build.version.sdk)"
# ro.mi.os.version.incremental 是完整版本号，如 OS4.0.10.0.XPBCNXM；
# 旧系统没有这个属性时退回 ro.build.version.incremental（同一串）。
HYPER_VER="$(getprop ro.mi.os.version.incremental)"
[ -n "$HYPER_VER" ] || HYPER_VER="$(getprop ro.build.version.incremental)"

ui_print "- 管理器：$MOD_MANAGER"
ui_print "- 机型：$MODEL（$DEVICE）"
if [ -n "$HYPER_VER" ]; then
    ui_print "- 系统：HyperOS $HYPER_VER，Android $ANDROID_VER（API ${SDK:-未知}）"
else
    ui_print "- 系统：Android $ANDROID_VER（API ${SDK:-未知}），HyperOS 版本读不出来"
fi

case "$DEVICE" in
    popsicle|pandora)
        ;;
    *)
        abort "! 当前设备为 $DEVICE，模块适用于小米 17 Pro（pandora）和 17 Pro Max（popsicle）。"
        ;;
esac

case "$SDK" in
    ''|*[!0-9]*)
        ;;
    *)
        if [ "$SDK" -lt 36 ]; then
            abort "! 这台手机是 Android $ANDROID_VER（API $SDK），模块要 Android 16（API 36）及以上才跑得起来。系统太旧了，先升级系统再装。"
        fi
        ;;
esac

# 取版本号里的数字段：OS4.0.10.0.XPBCNXM → 4.0.10.0。
HYPER_NUM="$(printf '%s\n' "$HYPER_VER" | sed -n 's/^[A-Za-z]*\([0-9][0-9]*\.[0-9][0-9]*\.[0-9][0-9]*\.[0-9][0-9]*\).*/\1/p')"
V1=0; V2=0; V3=0; V4=0
if [ -n "$HYPER_NUM" ]; then
    IFS=. read -r V1 V2 V3 V4 <<EOF
$HYPER_NUM
EOF
    case "$V1" in ''|*[!0-9]*) V1=0 ;; esac
    case "$V2" in ''|*[!0-9]*) V2=0 ;; esac
    case "$V3" in ''|*[!0-9]*) V3=0 ;; esac
    case "$V4" in ''|*[!0-9]*) V4=0 ;; esac
fi

# 4.0.10.0 起按系统实际提供的资源判断。
TOO_NEW=0
if [ "$V1" -gt 4 ]; then TOO_NEW=1; fi
if [ "$V1" -eq 4 ]; then
    if [ "$V2" -gt 0 ]; then TOO_NEW=1; fi
    if [ "$V2" -eq 0 ] && [ "$V3" -gt 10 ]; then TOO_NEW=1; fi
    if [ "$V2" -eq 0 ] && [ "$V3" -eq 10 ] && [ "$V4" -ge 0 ]; then TOO_NEW=1; fi
fi

has_preset() {
    for base in /product /system; do
        data="$base/etc/precust_theme/theme/.data"
        [ -s "$data/meta/rearscreen/$1.mrm" ] &&
            [ -s "$data/content/rearscreen/$1.mrc" ] &&
            grep -Fq "$1" "$base/media/rearscreen/template/normal/rearScreen.json" 2>/dev/null && return 0
    done
    return 1
}
missing=0
for id in 315e51f4-611c-4214-b8f0-6300cf17e64e b0337e5d-516d-4fa6-8a1e-0722116cfd81 ff37b3ed-214a-483c-a196-33889cafc2d9; do
    has_preset "$id" || missing=$((missing + 1))
done

# 已安装的完整包仍需覆盖升级，以更新模块目录中的预设。
if [ "$TOO_NEW" = "1" ] && [ "$missing" = "0" ] && [ ! -f "/data/adb/modules/$MODID/service.sh" ]; then
    abort "! 当前系统 $HYPER_VER 已包含浮光和 NFC 版小狍、皮皮，可直接使用系统预设。"
fi
if [ "$TOO_NEW" = "1" ] && [ "$missing" = "0" ]; then
    ui_print "- 更新已安装的完整包，保留系统已有的预设。"
elif [ "$TOO_NEW" = "1" ]; then
    ui_print "- 系统 $HYPER_VER 在浮光和 NFC 版小狍、皮皮中缺少 $missing 套，继续安装完整资源。"
elif [ -n "$HYPER_NUM" ]; then
    ui_print "- HyperOS 版本低于 4.0.10.0，这个模块用得上"
else
    ui_print "- 读不出 HyperOS 版本号，按低于 4.0.10.0 的旧系统处理，继续安装"
fi

if [ ! -d "$MODPATH/mibackscreen_resources" ]; then
    abort "! 安装包缺少 mibackscreen_resources 目录（背屏资源），请重新下载完整包并通过管理器安装。"
fi

if [ ! -d "$MODPATH/appcard_entries" ]; then
    abort "! 安装包里没有 appcard_entries 目录（应用卡索引），包还是不完整。重新下载一个完整的模块包再试。"
fi

rm -rf "$MODPATH/product" "$MODPATH/system" 2>/dev/null
rm -rf "/data/adb/metamodule/mnt/$MODID" 2>/dev/null
rm -rf "/data/adb/modules/meta-overlayfs/mnt/$MODID" 2>/dev/null
set_perm_recursive "$MODPATH" 0 0 0755 0644
set_perm "$MODPATH/customize.sh" 0 0 0755
set_perm "$MODPATH/service.sh" 0 0 0755
set_perm "$MODPATH/post-fs-data.sh" 0 0 0755
set_perm "$MODPATH/uninstall.sh" 0 0 0755
set_perm "$MODPATH/status.sh" 0 0 0755
set_perm "$MODPATH/action.sh" 0 0 0755
set_perm "$MODPATH/logpack.sh" 0 0 0755
set_perm "$MODPATH/fix-perms.sh" 0 0 0755
set_perm "$MODPATH/fix-regperm.sh" 0 0 0755
set_perm "$MODPATH/clear-reareye.sh" 0 0 0755
set_perm "$MODPATH/fix-aiapp.sh" 0 0 0755
set_perm "$MODPATH/restore-appcards.sh" 0 0 0755
set_perm "$MODPATH/lib.sh" 0 0 0755
set_perm "$MODPATH/appinfo_utils.sh" 0 0 0644
set_perm "$MODPATH/appinfo_txn.sh" 0 0 0644
[ -d "$MODPATH/webroot" ] && set_perm_recursive "$MODPATH/webroot" 0 0 0755 0644

ui_print "- 文件都放好了，重启一次手机，开机后会自动把背屏资源同步过去"
ui_print "- 重启后点模块卡片可以打开状态面板；没有 WebUI 宿主的话点「操作」也能看诊断"
