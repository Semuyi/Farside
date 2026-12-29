package hook.HyperBackscreen.bridge

import android.Manifest
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.core.net.toUri
import hook.HyperBackscreen.batteryring.LensMetric
import hook.HyperBackscreen.batteryring.LensSettings
import hook.HyperBackscreen.batteryring.usbInputWatts
import hook.HyperBackscreen.common.BackgroundTasks
import hook.HyperBackscreen.common.Constants
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/** 跨进程只传普通值。通知权限、计步权限和 USB 读数均由模块应用管理。 */
internal object RearPanelData {
    const val METHOD = "rear_panel_data"
    const val CHANGED = Constants.MODULE_PACKAGE + ".action.PANEL_DATA_CHANGED"
    const val MOTION_CHANGED = Constants.MODULE_PACKAGE + ".action.STEP_ACCESS_CHANGED"
    const val LIST = "list"
    const val DISMISS = "dismiss"
    const val DISMISS_ALL = "dismiss_all"
    const val REPLY = "reply"
    const val NOTICES = "notices"
    const val STEPS = "steps"
    const val USB = "usb"

    fun changed(context: Context) {
        runCatching { context.sendBroadcast(Intent(CHANGED).setPackage(Constants.TARGET_PACKAGE)) }
    }

    fun unlocked(context: Context): Boolean = runCatching {
        val lock = context.getSystemService(KeyguardManager::class.java) ?: return false
        !lock.isDeviceLocked && !lock.isKeyguardLocked
    }.getOrDefault(false)

    fun canShowMessages(context: Context) = unlocked(context) && RearNoticeListener.granted(context) &&
        PrefsBridge.readForUi(context, Constants.KEY_REAR_NOTIFICATIONS, false)

    @JvmStatic
    fun query(context: Context, command: String?, args: Bundle?): Bundle = runCatching {
        when (command) {
            LIST, DISMISS, DISMISS_ALL, REPLY -> {
                if (!canShowMessages(context)) return Bundle()
                val service = RearNoticeListener.connected ?: return Bundle()
                if (command == LIST) {
                    val page = service.page(args?.getInt("start") ?: 0)
                    if (canShowMessages(context) && service === RearNoticeListener.connected) page else Bundle()
                } else {
                    val id = args?.getString("id") ?: return Bundle()
                    val accepted = when (command) {
                        DISMISS_ALL -> service.dismissAll(id)
                        REPLY -> service.act(id, args.getString("reply") ?: return Bundle())
                        else -> service.act(id, null)
                    }
                    Bundle().apply { putBoolean("ok", accepted) }
                }
            }
            STEPS, NOTICES, USB -> {
                if (!PrefsBridge.readEnableBatteryRingForUi(context) ||
                    PrefsBridge.readBatteryLayoutForUi(context, Constants.KEY_BATTERY_RING_STYLE) != "info"
                ) return Bundle()
                val settings = LensSettings.read { PrefsBridge.readBatteryLayoutForUi(context, it) }
                when {
                    command == NOTICES && settings.needsNotifications && RearNoticeListener.granted(context) ->
                        RearNoticeListener.connected?.metrics(LensMetric.NOTIFICATIONS in settings,
                            LensMetric.COUNTDOWN in settings) ?: Bundle()
                    command == STEPS && LensMetric.STEPS in settings -> Bundle().apply {
                        today(context)?.let { putInt("steps", it) }
                    }
                    command == USB && LensMetric.USB_POWER in settings -> Bundle().apply {
                        usbPower()?.let { putFloat("watts", it) }
                    }
                    else -> Bundle()
                }
            }
            else -> Bundle()
        }
    }.getOrElse { Bundle() }

    /** 使用小米计步器的自然日区间，只统计步行和跑步。 */
    private fun today(context: Context): Int? {
        if (context.checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION) != PackageManager.PERMISSION_GRANTED ||
            context.checkSelfPermission("miui.permission.READ_STEPS") != PackageManager.PERMISSION_GRANTED) return null
        val zone = ZoneId.systemDefault()
        val date = LocalDate.now(zone)
        val start = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val cursor = context.contentResolver.query(
            "content://com.miui.providers.steps/item".toUri(), arrayOf("_steps", "_mode"),
            "_end_time >= ? AND _end_time < ?", arrayOf(start.toString(), end.toString()), null,
        ) ?: return null
        return cursor.use {
            val steps = it.getColumnIndexOrThrow("_steps")
            val mode = it.getColumnIndexOrThrow("_mode")
            var total = 0L
            while (it.moveToNext()) {
                if (it.getInt(mode) in 2..3) total += it.getInt(steps).coerceAtLeast(0)
            }
            total.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        }
    }

    /** 固定读取 USB 电源的三个只读节点，设备未开放应用读取权限时再用 Root。 */
    private fun usbPower(): Float? {
        val direct = runCatching {
            listOf("online", "current_now", "voltage_now").map { File(USB_PATH, it).readText().trim().toInt() }
        }.getOrNull()
        if (direct != null) return usbInputWatts(direct[0], direct[1], direct[2])
        val process = ProcessBuilder("su", "-c",
            "cat $USB_PATH/online $USB_PATH/current_now $USB_PATH/voltage_now").start()
        return try {
            if (!process.waitFor(1500, TimeUnit.MILLISECONDS) || process.exitValue() != 0) return null
            process.inputStream.bufferedReader().use {
                usbInputWatts(it.readLine().toInt(), it.readLine().toInt(), it.readLine().toInt())
            }
        } finally {
            process.destroyForcibly()
        }
    }

    private const val USB_PATH = "/sys/class/power_supply/usb"

    /** 背屏中心发起查询。访问服务和读数都在工作线程执行。 */
    fun request(context: Context, command: String, args: Bundle? = null, result: (Bundle) -> Unit) {
        val app = context.applicationContext ?: context
        try {
            BackgroundTasks.execute {
                val reply = runCatching {
                    app.contentResolver.call("content://${Constants.PANEL_PREFERENCE_AUTHORITY}".toUri(),
                        METHOD, command, args)
                }.getOrNull()
                Handler(Looper.getMainLooper()).post { runCatching { result(reply ?: Bundle()) } }
            }
        } catch (_: java.util.concurrent.RejectedExecutionException) {
            result(Bundle())
        }
    }
}
