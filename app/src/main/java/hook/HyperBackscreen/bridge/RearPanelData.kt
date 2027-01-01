package hook.HyperBackscreen.bridge

import android.Manifest
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import androidx.core.net.toUri
import hook.HyperBackscreen.batteryring.LensMetric
import hook.HyperBackscreen.batteryring.LensSettings
import hook.HyperBackscreen.batteryring.PowerSampling
import hook.HyperBackscreen.batteryring.usbInputWatts
import hook.HyperBackscreen.common.BackgroundTasks
import hook.HyperBackscreen.common.Constants
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.CompletableFuture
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
            LIST -> {
                if (!RearNoticeListener.granted(context) ||
                    !PrefsBridge.readForUi(context, Constants.KEY_REAR_NOTIFICATIONS, false)
                ) return Bundle().apply { putBoolean("accessRequired", true) }
                if (args?.getBoolean("locked") == true || !unlocked(context)) {
                    return Bundle().apply {
                        putString("lockscreenApps", PrefsBridge.readStringForUi(context,
                            Constants.KEY_REAR_NOTIFICATION_APPS, ""))
                    }
                }
                val service = RearNoticeListener.connect(context, fromPanel = true)
                    ?: return Bundle().apply { putBoolean("pending", true) }
                val page = service.page(args?.getInt("start") ?: 0)
                if (canShowMessages(context) && service === RearNoticeListener.connected) page
                else Bundle().apply { putBoolean("pending", true) }
            }
            DISMISS, DISMISS_ALL, REPLY -> {
                if (!canShowMessages(context)) return Bundle()
                val service = RearNoticeListener.connected ?: return Bundle()
                val id = args?.getString("id") ?: return Bundle()
                val accepted = when (command) {
                    DISMISS_ALL -> service.dismissAll(id)
                    REPLY -> service.act(id, args.getString("reply") ?: return Bundle())
                    else -> service.act(id, null)
                }
                Bundle().apply { putBoolean("ok", accepted) }
            }
            STEPS, NOTICES, USB -> {
                if (!PrefsBridge.readEnableBatteryRingForUi(context) ||
                    PrefsBridge.readBatteryLayoutForUi(context, Constants.KEY_BATTERY_RING_STYLE) != "info"
                ) return Bundle()
                val settings = LensSettings.read { PrefsBridge.readBatteryLayoutForUi(context, it) }
                when {
                    command == NOTICES && settings.needsNotifications && RearNoticeListener.granted(context) ->
                        RearNoticeListener.connect(context)?.metrics(LensMetric.NOTIFICATIONS in settings,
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

    private const val USB_PATH = "/sys/class/power_supply/usb"
    private var usbReader: UsbReader? = null
    private var retryAfter = 0L

    /** 每次收到空行读取一次固定节点，空闲超时覆盖 AOD 采样间隔。 */
    private const val USB_READER = """
        while read -t ${PowerSampling.USB_IDLE_SECONDS} sample; do
            read online < $USB_PATH/online &&
            read current < $USB_PATH/current_now &&
            read voltage < $USB_PATH/voltage_now || exit 1
            echo ${'$'}online
            echo ${'$'}current
            echo ${'$'}voltage
        done
    """

    private class UsbReader {
        val process = ProcessBuilder("su", "-c", USB_READER).start()
        private val input = process.inputStream.bufferedReader()

        fun sample(): Float? {
            process.outputStream.write('\n'.code)
            process.outputStream.flush()
            return usbInputWatts(input.readLine().toInt(), input.readLine().toInt(), input.readLine().toInt())
        }
    }

    @Synchronized
    private fun usbPower(): Float? {
        if (SystemClock.elapsedRealtime() < retryAfter) return null
        val reader = usbReader?.takeIf { it.process.isAlive }
        return try {
            if (reader == null) {
                fun read(name: String) = File(USB_PATH, name).readText().trim().toInt()
                runCatching {
                    return usbInputWatts(read("online"), read("current_now"), read("voltage_now"))
                }
            }
            val session = reader ?: UsbReader().also { usbReader = it }
            CompletableFuture.supplyAsync(session::sample).get(1500, TimeUnit.MILLISECONDS)
        } catch (_: Exception) {
            usbReader?.process?.destroyForcibly()
            usbReader = null
            if (reader == null) retryAfter = SystemClock.elapsedRealtime() + 10_000L
            null
        }
    }

    /** 背屏中心发起查询。访问服务和读数都在工作线程执行。 */
    fun request(context: Context, command: String, args: Bundle? = null, result: (Bundle) -> Unit) {
        val app = context.applicationContext ?: context
        try {
            val work = Runnable {
                val reply = runCatching {
                    val response = app.contentResolver.call("content://${Constants.PANEL_PREFERENCE_AUTHORITY}".toUri(),
                        METHOD, command, args)
                    val apps = response?.getString("lockscreenApps")
                    if (command == LIST && apps != null) {
                        LockscreenNotices.page(app, args?.getInt("start") ?: 0, apps)
                    } else response
                }.onFailure {
                    Log.w(Constants.LOG_TAG, "Rear panel: $command failed (${it.javaClass.simpleName})")
                }.getOrNull()
                Handler(Looper.getMainLooper()).post { runCatching { result(reply ?: Bundle()) } }
            }
            if (command == LIST) BackgroundTasks.executeNotice(work) else BackgroundTasks.execute(work)
        } catch (_: java.util.concurrent.RejectedExecutionException) {
            result(Bundle())
        }
    }
}
