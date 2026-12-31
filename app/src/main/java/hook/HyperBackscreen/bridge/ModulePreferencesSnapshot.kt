package hook.HyperBackscreen.bridge

import android.content.SharedPreferences
import hook.HyperBackscreen.common.Constants
import java.io.Closeable

/**
 * App-process cache, updated by UI writes, the panel Provider and service reconciliation.
 *
 * 收录 [PrefRegistry] 里标记为 observed 的键；登记了却没在 [read] 里读取会让 PrefRegistryTest 失败。
 */
internal data class ModulePreferencesSnapshot(
    val disableLongPress: Boolean,
    val removeWallpaperLimit: Boolean,
    val enableAppCard: Boolean,
    val removeAppCardLimit: Boolean,
    val removeStickyNoteLimit: Boolean = PrefsBridge.DEFAULT_REMOVE_STICKY_NOTE_LIMIT,
    val fixRearCallButtons: Boolean = PrefsBridge.DEFAULT_FIX_REAR_CALL_BUTTONS,
    val rearNotifications: Boolean = PrefsBridge.DEFAULT_REAR_NOTIFICATIONS,
    val rearNotificationApps: String = "",
    val fixRearScreenApply: Boolean,
    val disableRearScreenCover: Boolean,
    val themeSettingsShortcut: Boolean,
    val settingsEntry: String = PrefsBridge.DEFAULT_SETTINGS_ENTRY,
    val disableDoubleTapWake: Boolean,
    val doubleTapWakeDisabledPackages: String,
    val enable18ProFeatures: Boolean,
    val enableBatteryRing: Boolean = false,
    val batteryColorIdle: String = "",
    val batteryColorCharging: String = "",
    val batteryColorLow: String = "",
    /** 百分比数字的三态颜色；空串 = 跟随电量环。 */
    val batteryPercentColorIdle: String = "",
    val batteryPercentColorCharging: String = "",
    val batteryPercentColorLow: String = "",
    val batteryPercentPosition: String = PrefsBridge.DEFAULT_BATTERY_PERCENT_POSITION,
    val batteryPercentOffsetX: String = PrefsBridge.DEFAULT_BATTERY_PERCENT_OFFSET_X,
    val batteryPercentOffsetXLeft: String = PrefsBridge.DEFAULT_BATTERY_PERCENT_OFFSET_X,
    val batteryPercentOffsetXRight: String = PrefsBridge.DEFAULT_BATTERY_PERCENT_OFFSET_X,
    val batteryPercentOffsetY: String = PrefsBridge.DEFAULT_BATTERY_PERCENT_OFFSET_Y,
    val batteryRingScale: String = PrefsBridge.DEFAULT_BATTERY_RING_SCALE,
    val batteryRingStroke: String = PrefsBridge.DEFAULT_BATTERY_RING_STROKE,
    val batteryPercentTextSize: String = PrefsBridge.DEFAULT_BATTERY_PERCENT_TEXT_SIZE,
    val batteryPercentTextWeight: String = PrefsBridge.DEFAULT_BATTERY_PERCENT_TEXT_WEIGHT,
    val batteryRingTrack: String = PrefsBridge.DEFAULT_BATTERY_RING_TRACK,
    val batteryRingStyle: String = PrefsBridge.DEFAULT_BATTERY_RING_STYLE,
    val ringTop: String = PrefsBridge.DEFAULT_RING_TOP,
    val ringBottom: String = PrefsBridge.DEFAULT_RING_BOTTOM,
    val ringShowValues: String = PrefsBridge.DEFAULT_RING_VALUES,
    val ringStepGoal: String = PrefsBridge.DEFAULT_RING_STEP_GOAL,
    val batteryLowThreshold: String = PrefsBridge.DEFAULT_BATTERY_LOW_THRESHOLD,
    val batteryChargeSweep: String = PrefsBridge.DEFAULT_BATTERY_CHARGE_SWEEP,
    val batteryPercentShadow: String = PrefsBridge.DEFAULT_BATTERY_PERCENT_SHADOW,
    val batteryMusicColor: String = PrefsBridge.DEFAULT_BATTERY_MUSIC_COLOR,
    val batteryMusicColorCharging: String = PrefsBridge.DEFAULT_BATTERY_MUSIC_COLOR_CHARGING,
    val batteryRingAod: String = PrefsBridge.DEFAULT_BATTERY_RING_AOD,
    val batteryRingAodStroke: String = PrefsBridge.DEFAULT_BATTERY_RING_AOD_STROKE,
    val autoWallpaperIntervalMinutes: String = PrefsBridge.DEFAULT_AUTO_WALLPAPER_INTERVAL_MINUTES,
    val autoWallpaperOrder: String = PrefsBridge.DEFAULT_AUTO_WALLPAPER_ORDER,
    val rearScreenOffTimeout: String = PrefsBridge.DEFAULT_REAR_SCREEN_OFF_TIMEOUT,
    val keepRearScreenOnInGame: Boolean = PrefsBridge.DEFAULT_KEEP_REAR_SCREEN_ON_IN_GAME,
    val lowBatterySaver: Boolean = PrefsBridge.DEFAULT_LOW_BATTERY_SAVER,
    val lowBatterySaverThreshold: String = PrefsBridge.DEFAULT_LOW_BATTERY_SAVER_THRESHOLD,
    val autoCastEnabled: Boolean = PrefsBridge.DEFAULT_AUTO_CAST_ENABLED,
    val autoCastOnlyCharging: Boolean = PrefsBridge.DEFAULT_AUTO_CAST_ONLY_CHARGING,
    val autoCastPackages: String = PrefsBridge.DEFAULT_AUTO_CAST_PACKAGES,
    val rearScreenScheduleEnabled: Boolean = PrefsBridge.DEFAULT_REAR_SCREEN_SCHEDULE_ENABLED,
    val rearScreenScheduleStart: String = PrefsBridge.DEFAULT_REAR_SCREEN_SCHEDULE_START,
    val rearScreenScheduleEnd: String = PrefsBridge.DEFAULT_REAR_SCREEN_SCHEDULE_END,
    val rearScreenScheduleMode: String = PrefsBridge.DEFAULT_REAR_SCREEN_SCHEDULE_MODE,
    val faceEnrollmentCompat: Boolean = PrefsBridge.DEFAULT_FACE_ENROLLMENT_COMPAT,
    val doubleTapSleepDisabledPackages: String = PrefsBridge.DEFAULT_DOUBLE_TAP_SLEEP_DISABLED_PACKAGES,
    val musicWidgetWhitelistPackages: String = PrefsBridge.DEFAULT_MUSIC_WIDGET_WHITELIST_PACKAGES,
    val rearAppWidgets: String = PrefsBridge.DEFAULT_REAR_APP_WIDGETS,
    val rearVideoResume: Boolean = PrefsBridge.DEFAULT_REAR_VIDEO_RESUME,
    val rearVideoUnlockLimits: Boolean = PrefsBridge.DEFAULT_REAR_VIDEO_UNLOCK_LIMITS,
    val rearVideoKeepAudio: Boolean = PrefsBridge.DEFAULT_REAR_VIDEO_KEEP_AUDIO,
    val enableRearLyric: Boolean = PrefsBridge.DEFAULT_ENABLE_REAR_LYRIC,
    val rearLyricInAod: Boolean = PrefsBridge.DEFAULT_REAR_LYRIC_IN_AOD,
    val rearLyricSource: String = PrefsBridge.DEFAULT_REAR_LYRIC_SOURCE,
    val rearLyricStyle: String = PrefsBridge.DEFAULT_REAR_LYRIC_STYLE,
    val rearLyricApps: String = PrefsBridge.DEFAULT_REAR_LYRIC_APPS,
    val rearMusicCard: Boolean = PrefsBridge.DEFAULT_REAR_MUSIC_CARD,
    val rearMusicCardColor: String = PrefsBridge.DEFAULT_REAR_MUSIC_CARD_COLOR,
    val rearMusicCardProgress: Boolean = PrefsBridge.DEFAULT_REAR_MUSIC_CARD_PROGRESS,
) {
    companion object {
        /** One in-memory snapshot, with no Binder call or cache write during observation. */
        fun read(preferences: SharedPreferences): ModulePreferencesSnapshot {
            val values = preferences.all
            fun value(key: String): Any? {
                val pending = PrefsBridge.PENDING_UI_PREFIX + key
                return values[if (values.containsKey(pending)) pending else key]
            }
            fun boolean(key: String, default: Boolean = PrefRegistry.defaultBoolean(key)) =
                value(key) as? Boolean ?: default
            fun string(key: String) = value(key) as? String ?: PrefRegistry.defaultString(key)
            return ModulePreferencesSnapshot(
                disableLongPress = boolean(Constants.KEY_DISABLE_LONG_PRESS_EDIT),
                removeWallpaperLimit = boolean(Constants.KEY_REMOVE_WALLPAPER_LIMIT),
                enableAppCard = boolean(Constants.KEY_ENABLE_APP_CARD),
                enable18ProFeatures = boolean(Constants.KEY_ENABLE_18_PRO_FEATURES),
                enableBatteryRing = boolean(Constants.KEY_ENABLE_BATTERY_RING),
                removeAppCardLimit = boolean(Constants.KEY_REMOVE_APP_CARD_LIMIT),
                removeStickyNoteLimit = boolean(Constants.KEY_REMOVE_STICKY_NOTE_LIMIT),
                fixRearCallButtons = boolean(Constants.KEY_FIX_REAR_CALL_BUTTONS),
                rearNotifications = boolean(Constants.KEY_REAR_NOTIFICATIONS),
                rearNotificationApps = string(Constants.KEY_REAR_NOTIFICATION_APPS),
                fixRearScreenApply = boolean(Constants.KEY_FIX_REAR_SCREEN_APPLY),
                disableRearScreenCover = boolean(Constants.KEY_DISABLE_REAR_SCREEN_COVER),
                themeSettingsShortcut = boolean(Constants.KEY_THEME_SETTINGS_SHORTCUT),
                settingsEntry = PrefsBridge.normalizeSettingsEntry(string(Constants.KEY_SETTINGS_ENTRY)),
                disableDoubleTapWake = boolean(Constants.KEY_DISABLE_DOUBLE_TAP_WAKE),
                doubleTapWakeDisabledPackages = string(Constants.KEY_DOUBLE_TAP_WAKE_DISABLED_PACKAGES),
                doubleTapSleepDisabledPackages = string(Constants.KEY_DOUBLE_TAP_SLEEP_DISABLED_PACKAGES),
                musicWidgetWhitelistPackages = string(Constants.KEY_MUSIC_WIDGET_WHITELIST_PACKAGES),
                rearAppWidgets = string(Constants.KEY_REAR_APP_WIDGETS),
                batteryColorIdle = string(Constants.KEY_BATTERY_COLOR_IDLE),
                batteryColorCharging = string(Constants.KEY_BATTERY_COLOR_CHARGING),
                batteryColorLow = string(Constants.KEY_BATTERY_COLOR_LOW),
                batteryPercentColorIdle = string(Constants.KEY_BATTERY_PERCENT_COLOR_IDLE),
                batteryPercentColorCharging = string(Constants.KEY_BATTERY_PERCENT_COLOR_CHARGING),
                batteryPercentColorLow = string(Constants.KEY_BATTERY_PERCENT_COLOR_LOW),
                batteryPercentPosition = string(Constants.KEY_BATTERY_PERCENT_POSITION),
                batteryPercentOffsetX = string(Constants.KEY_BATTERY_PERCENT_OFFSET_X),
                batteryPercentOffsetXLeft = string(Constants.KEY_BATTERY_PERCENT_OFFSET_X_LEFT),
                batteryPercentOffsetXRight = string(Constants.KEY_BATTERY_PERCENT_OFFSET_X_RIGHT),
                batteryPercentOffsetY = string(Constants.KEY_BATTERY_PERCENT_OFFSET_Y),
                batteryRingScale = string(Constants.KEY_BATTERY_RING_SCALE),
                batteryRingStroke = string(Constants.KEY_BATTERY_RING_STROKE),
                batteryPercentTextSize = string(Constants.KEY_BATTERY_PERCENT_TEXT_SIZE),
                batteryPercentTextWeight = string(Constants.KEY_BATTERY_PERCENT_TEXT_WEIGHT),
                batteryRingTrack = string(Constants.KEY_BATTERY_RING_TRACK),
                batteryRingStyle = string(Constants.KEY_BATTERY_RING_STYLE),
                ringTop = string(Constants.KEY_RING_TOP),
                ringBottom = string(Constants.KEY_RING_BOTTOM),
                ringShowValues = string(Constants.KEY_RING_VALUES),
                ringStepGoal = string(Constants.KEY_RING_STEP_GOAL),
                batteryLowThreshold = string(Constants.KEY_BATTERY_LOW_THRESHOLD),
                batteryChargeSweep = string(Constants.KEY_BATTERY_CHARGE_SWEEP),
                batteryPercentShadow = string(Constants.KEY_BATTERY_PERCENT_SHADOW),
                batteryMusicColor = string(Constants.KEY_BATTERY_MUSIC_COLOR),
                batteryMusicColorCharging = string(Constants.KEY_BATTERY_MUSIC_COLOR_CHARGING),
                batteryRingAod = string(Constants.KEY_BATTERY_RING_AOD),
                batteryRingAodStroke = string(Constants.KEY_BATTERY_RING_AOD_STROKE),
                autoWallpaperIntervalMinutes = string(Constants.KEY_AUTO_WALLPAPER_INTERVAL_MINUTES),
                autoWallpaperOrder = string(Constants.KEY_AUTO_WALLPAPER_ORDER),
                rearScreenOffTimeout = string(Constants.KEY_REAR_SCREEN_OFF_TIMEOUT),
                keepRearScreenOnInGame = boolean(Constants.KEY_KEEP_REAR_SCREEN_ON_IN_GAME),
                lowBatterySaver = boolean(Constants.KEY_LOW_BATTERY_SAVER),
                lowBatterySaverThreshold = string(Constants.KEY_LOW_BATTERY_SAVER_THRESHOLD),
                autoCastEnabled = boolean(Constants.KEY_AUTO_CAST_ENABLED),
                autoCastOnlyCharging = boolean(Constants.KEY_AUTO_CAST_ONLY_CHARGING),
                autoCastPackages = string(Constants.KEY_AUTO_CAST_PACKAGES),
                rearScreenScheduleEnabled = boolean(Constants.KEY_REAR_SCREEN_SCHEDULE_ENABLED),
                rearScreenScheduleStart = string(Constants.KEY_REAR_SCREEN_SCHEDULE_START),
                rearScreenScheduleEnd = string(Constants.KEY_REAR_SCREEN_SCHEDULE_END),
                rearScreenScheduleMode = string(Constants.KEY_REAR_SCREEN_SCHEDULE_MODE),
                // 迁移：新键从未写过时沿用「修复背屏壁纸应用失败」，
                // 与 PrefsBridge.readFaceEnrollmentCompatForUi 的回退保持一致。
                faceEnrollmentCompat = boolean(
                    Constants.KEY_FACE_ENROLLMENT_COMPAT,
                    default = boolean(Constants.KEY_FIX_REAR_SCREEN_APPLY),
                ),
                rearVideoResume = boolean(Constants.KEY_REAR_VIDEO_RESUME),
                rearVideoUnlockLimits = boolean(Constants.KEY_REAR_VIDEO_UNLOCK_LIMITS),
                rearVideoKeepAudio = boolean(Constants.KEY_REAR_VIDEO_KEEP_AUDIO),
                enableRearLyric = boolean(Constants.KEY_ENABLE_REAR_LYRIC),
                rearLyricInAod = boolean(Constants.KEY_REAR_LYRIC_IN_AOD),
                rearLyricSource = string(Constants.KEY_REAR_LYRIC_SOURCE),
                rearLyricStyle = string(Constants.KEY_REAR_LYRIC_STYLE),
                rearLyricApps = string(Constants.KEY_REAR_LYRIC_APPS),
                rearMusicCard = boolean(Constants.KEY_REAR_MUSIC_CARD),
                rearMusicCardColor = string(Constants.KEY_REAR_MUSIC_CARD_COLOR),
                rearMusicCardProgress = boolean(Constants.KEY_REAR_MUSIC_CARD_PROGRESS),
            )
        }

        /** The caller marshals invalidation to the UI thread and reads then, not in this callback. */
        fun observe(preferences: SharedPreferences, invalidate: Runnable): Closeable {
            val keys = PrefRegistry.OBSERVED_KEYS
            val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                if (key == null || key in keys || key.removePrefix(PrefsBridge.PENDING_UI_PREFIX) in keys) {
                    invalidate.run()
                }
            }
            preferences.registerOnSharedPreferenceChangeListener(listener)
            // Keep the listener strongly referenced until disposal (SharedPreferences holds it weakly).
            return Closeable { preferences.unregisterOnSharedPreferenceChangeListener(listener) }
        }
    }
}
