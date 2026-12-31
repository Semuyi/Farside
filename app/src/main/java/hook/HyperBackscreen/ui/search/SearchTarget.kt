package hook.HyperBackscreen.ui.search

import androidx.annotation.StringRes
import hook.HyperBackscreen.R
import hook.HyperBackscreen.ui.navigation.HomeRoute
import hook.HyperBackscreen.ui.navigation.HomeRoute.BatteryColor
import hook.HyperBackscreen.ui.navigation.HomeRoute.RearContent
import hook.HyperBackscreen.ui.navigation.HomeRoute.RearDesktop
import hook.HyperBackscreen.ui.navigation.HomeRoute.RearLyricDisplay
import hook.HyperBackscreen.ui.navigation.HomeRoute.RearScreenTiming
import hook.HyperBackscreen.ui.navigation.HomeRoute.RearWallpaper
import hook.HyperBackscreen.ui.navigation.HomeRoute.Settings
import hook.HyperBackscreen.ui.navigation.HomeRoute.Theme

/**
 * 功能页搜索能找到的设置项。[path] 是从主界面依次进入的页面（空表示就在功能页上），
 * 页面里对应的那一行用 `Modifier.searchAnchor(target)` 标出，跳转后滚动到它并高亮。
 *
 * [anchored] 为 false 的是整页入口，只打开页面。新增设置项时在这里登记，并给那一行加上锚点。
 */
internal enum class SearchTarget(
    val path: List<HomeRoute>,
    @get:StringRes val titleRes: Int,
    @get:StringRes val summaryRes: Int? = null,
    val anchored: Boolean = true,
    val aliases: List<String> = emptyList(),
) {
    ENABLE_18_PRO(emptyList(), R.string.home_enable_18_pro_features_title),

    REAR_SCREEN_TIMING(listOf(RearScreenTiming), R.string.rear_screen_timing_title, anchored = false),
    SCREEN_OFF_TIMEOUT(listOf(RearScreenTiming), R.string.rear_screen_off_timeout_title),
    KEEP_ON_IN_GAME(listOf(RearScreenTiming), R.string.keep_rear_screen_on_in_game_title),
    LOW_BATTERY_SAVER(listOf(RearScreenTiming), R.string.low_battery_saver_title, R.string.low_battery_saver_summary,
        aliases = listOf("低电量", "节能", "省电", "battery saver")),
    SCREEN_SCHEDULE(listOf(RearScreenTiming), R.string.rear_screen_schedule_title),
    DOUBLE_TAP_WAKE(listOf(RearScreenTiming), R.string.rear_double_tap_wake_section),
    DOUBLE_TAP_SLEEP(listOf(RearScreenTiming), R.string.rear_double_tap_sleep_section),

    REAR_WALLPAPER(listOf(RearWallpaper), R.string.rear_wallpaper_title, anchored = false),
    DISABLE_LONG_PRESS(listOf(RearWallpaper), R.string.home_disable_long_press_title),
    AUTO_WALLPAPER(listOf(RearWallpaper), R.string.auto_wallpaper_interval_title),
    REMOVE_WALLPAPER_LIMIT(listOf(RearWallpaper), R.string.home_remove_wallpaper_limit_title),
    FIX_APPLY(listOf(RearWallpaper), R.string.home_fix_apply_title),
    VIDEO_RESUME(listOf(RearWallpaper), R.string.rear_video_resume_title),
    VIDEO_UNLOCK_LIMITS(listOf(RearWallpaper), R.string.rear_video_unlock_limits_title, R.string.rear_video_unlock_limits_summary),
    VIDEO_KEEP_AUDIO(listOf(RearWallpaper), R.string.rear_video_keep_audio_title, R.string.rear_video_keep_audio_summary),

    REAR_CONTENT(listOf(RearContent), R.string.rear_content_title, R.string.rear_content_summary, anchored = false),
    REMOVE_APP_CARD_LIMIT(listOf(RearContent), R.string.home_remove_app_card_limit_title),
    REMOVE_STICKY_NOTE_LIMIT(
        listOf(RearContent), R.string.home_remove_sticky_note_limit_title,
        R.string.home_remove_sticky_note_limit_summary,
        aliases = listOf("背屏便签", "背屏便笺", "背屏便利贴", "sticky notes"),
    ),
    DISABLE_REAR_COVER(listOf(RearContent), R.string.config_disable_rear_cover_title),
    FACE_ENROLLMENT_COMPAT(listOf(RearContent), R.string.face_enrollment_compat_title, R.string.face_enrollment_compat_summary),
    MUSIC_CARD(listOf(RearContent), R.string.rear_music_card_title, R.string.rear_music_card_summary),
    MUSIC_CARD_COLOR(listOf(RearContent), R.string.rear_music_card_color_title, R.string.rear_music_card_color_mipalette),
    MUSIC_CARD_PROGRESS(listOf(RearContent), R.string.rear_music_card_progress_title, R.string.rear_music_card_progress_summary),
    MUSIC_WHITELIST(listOf(RearContent), R.string.music_widget_whitelist_title),
    REAR_LYRIC(listOf(RearContent), R.string.rear_lyric_title, R.string.rear_lyric_summary),
    LYRIC_SOURCE(listOf(RearContent), R.string.rear_lyric_source_title),
    LYRIC_IN_AOD(listOf(RearContent), R.string.rear_lyric_in_aod_title, R.string.rear_lyric_in_aod_summary),
    LIVE_UPDATE(listOf(RearContent), R.string.rear_live_update_title),
    CALL_BUTTONS(listOf(RearContent), R.string.rear_call_buttons, R.string.rear_call_buttons_summary,
        aliases = listOf("电话", "来电", "接电话", "拒绝来电", "挂电话", "接听", "拒接", "挂断", "免提", "通话按钮")),
    NOTIFICATIONS(listOf(RearContent), R.string.rear_notice_title, R.string.rear_notice_summary,
        aliases = listOf("消息", "通知权限", "通知使用权", "通知应用", "快捷回复")),
    REAR_WIDGETS(listOf(RearContent), R.string.rear_widgets_title),

    LYRIC_DISPLAY(listOf(RearContent, RearLyricDisplay), R.string.rear_lyric_display_title, R.string.rear_lyric_display_summary, anchored = false),
    LYRIC_SUBTITLE(listOf(RearContent, RearLyricDisplay), R.string.rear_lyric_subtitle_title, R.string.rear_lyric_subtitle_auto_summary),
    LYRIC_SIZE(listOf(RearContent, RearLyricDisplay), R.string.rear_lyric_size_title),
    LYRIC_ALIGN(listOf(RearContent, RearLyricDisplay), R.string.rear_lyric_align_title),
    LYRIC_EMPTY(listOf(RearContent, RearLyricDisplay), R.string.rear_lyric_empty_title),
    LYRIC_APPS(listOf(RearContent, RearLyricDisplay), R.string.rear_lyric_apps_choose, R.string.rear_lyric_offset_title),

    REAR_DESKTOP(listOf(RearDesktop), R.string.rear_apps_title, R.string.rear_apps_summary, anchored = false),
    DESKTOP_DENSITY(listOf(RearDesktop), R.string.rear_desktop_density_title, R.string.rear_desktop_density_summary),
    CAST_DENSITY(listOf(RearDesktop), R.string.rear_cast_density_title, R.string.rear_cast_density_summary),
    AVOID_CAMERA(listOf(RearDesktop), R.string.rear_avoid_camera_title, R.string.rear_avoid_camera_summary),
    DISPLAY_RESET(listOf(RearDesktop), R.string.rear_display_reset_title, R.string.rear_display_reset_summary),
    REAR_CAST(listOf(RearDesktop), R.string.rear_cast_title, R.string.rear_cast_tile_usage_summary),
    CAST_SLEEP_MAIN(listOf(RearDesktop), R.string.rear_cast_sleep_main_title, R.string.rear_cast_sleep_main_summary),
    AUTO_CAST(listOf(RearDesktop), R.string.auto_cast_title, R.string.auto_cast_summary,
        aliases = listOf("自动投放", "自动投屏", "auto cast")),
    REAR_RECORD(listOf(RearDesktop), R.string.rear_record_title),
    REAR_RECORD_SHELL(listOf(RearDesktop), R.string.rear_record_shell_title, R.string.rear_record_shell_summary),

    BATTERY_RING(listOf(BatteryColor), R.string.function_battery_color_title, anchored = false,
        aliases = listOf("背屏电量环", "双镜头信息环", "上方镜头", "下方镜头", "充电功率", "USB 输入功率",
            "音乐进度", "未清通知", "倒计时", "当天进度", "小时进度", "运动步数", "当日步数", "battery ring", "steps", "countdown")),

    MODULE_ENTRY(listOf(Settings), R.string.config_module_entry_title),
    APP_CARD_ENTRY(listOf(Settings), R.string.config_enable_app_card_title, R.string.config_enable_app_card_summary),
    HIDE_LAUNCHER_ICON(listOf(Settings), R.string.config_hide_launcher_icon),
    LANGUAGE(listOf(Settings), R.string.config_language_title),
    BACKUP(listOf(Settings), R.string.config_backup_action_title),
    RESTORE(listOf(Settings), R.string.config_restore_action_title, R.string.config_restore_action_summary),

    THEME(listOf(Settings, Theme), R.string.theme_title, anchored = false),
    MONET(listOf(Settings, Theme), R.string.theme_monet_title, R.string.theme_monet_summary),
    KEY_COLOR(listOf(Settings, Theme), R.string.theme_key_color_title),
    TOP_BAR_BLUR(listOf(Settings, Theme), R.string.theme_top_bar_blur_title, R.string.theme_top_bar_blur_summary),
    BOTTOM_BAR_STYLE(listOf(Settings, Theme), R.string.config_bottom_bar_style_title),
    BOTTOM_BAR_BLUR(listOf(Settings, Theme), R.string.config_bottom_bar_blur_title),
    FUNCTION_COUNT(listOf(Settings, Theme), R.string.config_show_function_count_title, R.string.config_show_function_count_summary),
    SWIPE_BACK(listOf(Settings, Theme), R.string.theme_swipe_back_title, R.string.theme_swipe_back_summary),
    PAGE_SCALE(listOf(Settings, Theme), R.string.theme_page_scale_title, R.string.theme_page_scale_summary);

    /** 这一项所在的页面；就在功能页上时是 [HomeRoute.Main]。 */
    val page: HomeRoute get() = path.lastOrNull() ?: HomeRoute.Main

    /**
     * 这一行只在某个开关打开时出现（音乐卡片、歌词、Monet 开关下的子选项）：找不到它时改为高亮这个开关。
     */
    val fallback: SearchTarget?
        get() = when (this) {
            MUSIC_CARD_COLOR, MUSIC_CARD_PROGRESS -> MUSIC_CARD
            LYRIC_SOURCE, LYRIC_IN_AOD -> REAR_LYRIC
            KEY_COLOR -> MONET
            else -> null
        }

    fun visibleTarget(music: Boolean, lyric: Boolean, monet: Boolean): SearchTarget = when (fallback) {
        MUSIC_CARD -> if (music) this else MUSIC_CARD
        REAR_LYRIC -> if (lyric) this else REAR_LYRIC
        MONET -> if (monet) this else MONET
        else -> this
    }

    val groupKey: String?
        get() = when (this) {
            SCREEN_OFF_TIMEOUT, KEEP_ON_IN_GAME -> "sleep"
            SCREEN_SCHEDULE -> "schedule"
            LOW_BATTERY_SAVER -> "low_battery"
            DOUBLE_TAP_WAKE, DOUBLE_TAP_SLEEP -> "double_tap"
            DISABLE_LONG_PRESS, AUTO_WALLPAPER, REMOVE_WALLPAPER_LIMIT, FIX_APPLY -> "wallpaper"
            VIDEO_RESUME, VIDEO_UNLOCK_LIMITS, VIDEO_KEEP_AUDIO -> "video_wallpaper"
            REMOVE_APP_CARD_LIMIT, REMOVE_STICKY_NOTE_LIMIT, CALL_BUTTONS, DISABLE_REAR_COVER,
            FACE_ENROLLMENT_COMPAT -> "content_options"
            MUSIC_CARD, MUSIC_CARD_PROGRESS, MUSIC_CARD_COLOR, MUSIC_WHITELIST -> "card"
            REAR_LYRIC, LYRIC_SOURCE, LYRIC_IN_AOD -> "lyric"
            NOTIFICATIONS -> "notification_center"
            LIVE_UPDATE -> "notifications"
            REAR_WIDGETS -> "widgets"
            LYRIC_SUBTITLE, LYRIC_SIZE, LYRIC_ALIGN, LYRIC_EMPTY -> "style"
            LYRIC_APPS -> "apps_header"
            DESKTOP_DENSITY, CAST_DENSITY, AVOID_CAMERA, DISPLAY_RESET -> "density"
            REAR_CAST, CAST_SLEEP_MAIN, AUTO_CAST -> "cast_usage"
            REAR_RECORD, REAR_RECORD_SHELL -> "recording"
            MONET, KEY_COLOR -> "color"
            TOP_BAR_BLUR, BOTTOM_BAR_STYLE, BOTTOM_BAR_BLUR, FUNCTION_COUNT -> "bars"
            SWIPE_BACK, PAGE_SCALE -> "interaction"
            MODULE_ENTRY, APP_CARD_ENTRY, HIDE_LAUNCHER_ICON, LANGUAGE, BACKUP, RESTORE -> "settings"
            ENABLE_18_PRO -> "function"
            else -> null
        }

    companion object {
        /** 路径里每一页的标题，用来显示「背屏内容 › 歌词显示」。 */
        @StringRes
        fun pageTitleRes(route: HomeRoute): Int? = when (route) {
            RearScreenTiming -> R.string.rear_screen_timing_title
            RearWallpaper -> R.string.rear_wallpaper_title
            RearContent -> R.string.rear_content_title
            RearLyricDisplay -> R.string.rear_lyric_display_title
            RearDesktop -> R.string.rear_apps_title
            BatteryColor -> R.string.function_battery_color_title
            Settings -> R.string.settings_title
            Theme -> R.string.theme_title
            else -> null
        }
    }
}
