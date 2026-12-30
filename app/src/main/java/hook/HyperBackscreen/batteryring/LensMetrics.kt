package hook.HyperBackscreen.batteryring

import androidx.annotation.StringRes
import hook.HyperBackscreen.R
import hook.HyperBackscreen.common.Constants
import hook.HyperBackscreen.lyric.ProgressAnchor
import java.time.LocalTime
import kotlin.math.roundToInt

internal enum class LensMetric(
    val key: String,
    @get:StringRes val title: Int,
    @get:StringRes val hint: Int,
    val color: Int,
) {
    BATTERY("battery", R.string.ring_metric_battery, R.string.ring_hint_battery, 0xFFFFFFFF.toInt()),
    MUSIC("music", R.string.ring_metric_music, R.string.ring_hint_music, 0xFFC59AFF.toInt()),
    DAY("day", R.string.ring_metric_day, R.string.ring_hint_day, 0xFF6DCBFF.toInt()),
    HOUR("hour", R.string.ring_metric_hour, R.string.ring_hint_hour, 0xFF58E3DA.toInt()),
    STEPS("steps", R.string.ring_metric_steps, R.string.ring_hint_steps, 0xFF9BE66F.toInt()),
    POWER("power", R.string.ring_metric_power, R.string.ring_hint_power, 0xFF5EEBB0.toInt()),
    USB_POWER("usb_power", R.string.ring_metric_usb_power, R.string.ring_hint_usb_power, 0xFF63DAFA.toInt()),
    COUNTDOWN("timer", R.string.ring_metric_timer, R.string.ring_hint_timer, 0xFFFFB55E.toInt()),
    NOTIFICATIONS("notifications", R.string.ring_metric_notifications, R.string.ring_hint_notifications, 0xFFFF82A8.toInt()),
    OFF("off", R.string.ring_metric_off, R.string.ring_hint_off, 0);

    companion object {
        @JvmStatic fun normalized(raw: String?): String? = entries.firstOrNull { it.key == raw }?.key
        fun from(raw: String?, default: LensMetric) = entries.firstOrNull { it.key == raw } ?: default
    }
}

internal data class LensSettings(
    val top: LensMetric = LensMetric.BATTERY,
    val bottom: LensMetric = LensMetric.DAY,
    val showValues: Boolean = true,
    val stepGoal: Int = DEFAULT_GOAL,
) {
    // 两款机型的几何路径都从下方镜头开始。
    fun metric(index: Int): LensMetric = if (index == 0) bottom else top
    operator fun contains(metric: LensMetric) = top == metric || bottom == metric
    val needsNotifications get() = LensMetric.NOTIFICATIONS in this || LensMetric.COUNTDOWN in this

    companion object {
        const val MIN_GOAL = 1000
        const val MAX_GOAL = 50000
        const val DEFAULT_GOAL = 8000

        @JvmStatic fun normalizedGoal(raw: String?): String? =
            raw?.toIntOrNull()?.coerceIn(MIN_GOAL, MAX_GOAL)?.toString()

        fun read(read: (String) -> String?) = LensSettings(
            top = LensMetric.from(read(Constants.KEY_RING_TOP), LensMetric.BATTERY),
            bottom = LensMetric.from(read(Constants.KEY_RING_BOTTOM), LensMetric.DAY),
            showValues = read(Constants.KEY_RING_VALUES) != "0",
            stepGoal = normalizedGoal(read(Constants.KEY_RING_STEP_GOAL))?.toInt() ?: DEFAULT_GOAL,
        )
    }
}

internal data class LensReading(val fraction: Float, val text: String) {
    companion object {
        val Unavailable = LensReading(0f, "–")
        fun ratio(value: Long, maximum: Long, text: String): LensReading =
            if (maximum <= 0 || value < 0) Unavailable
            else LensReading((value.toFloat() / maximum).coerceIn(0f, 1f), text)
    }
}

internal data class SongProgress(val anchor: ProgressAnchor, val duration: Long)

/** 倒计时使用通知声明的结束时间和首次发布时间，暂停或结束后清空。 */
internal data class RingCountdown(val startedAt: Long, val endsAt: Long) {
    fun reading(now: Long): LensReading {
        if (startedAt <= 0 || startedAt >= endsAt || now !in startedAt until endsAt) return LensReading.Unavailable
        val left = endsAt - now
        val seconds = 1 + (left - 1) / 1000
        val text = if (seconds >= 3600) "${seconds / 3600}h${twoDigits(seconds / 60 % 60)}"
            else "${seconds / 60}:${twoDigits(seconds % 60)}"
        return LensReading.ratio(left, endsAt - startedAt, text)
    }
}

private fun twoDigits(n: Long) = n.toString().padStart(2, '0')

/** 根据 Health 服务的电流方向计算净充电功率，排除反向电流。 */
internal fun chargingWatts(currentMicroAmps: Int, voltageMilliVolts: Int, negativeWhenCharging: Boolean = false): Float? {
    val charging = if (negativeWhenCharging) -currentMicroAmps.toLong() else currentMicroAmps.toLong()
    if (charging !in 1L..50_000_000L || voltageMilliVolts !in 1000..20000) return null
    return (charging * voltageMilliVolts / 1_000_000_000f).takeIf { it <= 300f }
}

/** USB 电源节点分别使用微安和微伏，电池广播提供的电压则是毫伏。 */
internal fun usbInputWatts(online: Int, currentMicroAmps: Int, voltageMicroVolts: Int): Float? {
    if (online != 1 || currentMicroAmps !in 1..20_000_000 || voltageMicroVolts !in 3_000_000..50_000_000) return null
    return (currentMicroAmps.toLong() * voltageMicroVolts / 1_000_000_000_000f).takeIf { it <= 300f }
}

internal object PowerSampling {
    private const val AOD_INTERVAL_MS = 10_000L
    const val USB_IDLE_SECONDS = AOD_INTERVAL_MS / 1000 + 5

    fun intervalMs(aod: Boolean) = if (aod) AOD_INTERVAL_MS else 1000L
}

/** 有效读数保留三个采样周期，短暂的零值或读取失败不延长有效期。 */
internal class PowerSample {
    private var watts: Float? = null
    private var expiresAt = 0L

    fun update(value: Float?, now: Long, aod: Boolean = false) {
        if (value != null && value > 0f && value <= 300f) {
            watts = value
            expiresAt = now + 3 * PowerSampling.intervalMs(aod)
        }
    }

    /** 唤醒后等待新读数期间沿用有效值，最长保留三个亮屏周期。 */
    fun onWake(now: Long) {
        expiresAt = minOf(expiresAt, now + 3 * PowerSampling.intervalMs(false))
    }

    fun value(now: Long): Float? = watts?.takeIf { now < expiresAt }

    fun clear() {
        watts = null
    }
}

private fun powerReading(watts: Float?): LensReading {
    if (watts == null || !watts.isFinite() || watts <= 0f) return LensReading.Unavailable
    val hundredths = (watts * 100).roundToInt()
    val text = if (hundredths < 1000) {
        if (hundredths == 0) "<0.01W" else "${hundredths / 100}.${twoDigits(hundredths % 100L)}W"
    } else {
        val tenths = (watts * 10).roundToInt()
        "${tenths / 10}.${tenths % 10}W"
    }
    return LensReading((watts / 100f).coerceAtMost(1f), text)
}

internal data class LensData(
    val time: LocalTime,
    val wallMillis: Long,
    val elapsedMillis: Long,
    val song: SongProgress? = null,
    val steps: Int? = null,
    val power: Float? = null,
    val usbPower: Float? = null,
    val countdown: RingCountdown? = null,
    val notifications: Int? = null,
) {
    fun reading(metric: LensMetric, goal: Int, battery: Float): LensReading = when (metric) {
        LensMetric.BATTERY -> LensReading((battery / 100f).coerceIn(0f, 1f), "${battery.roundToInt()}%")
        LensMetric.DAY -> LensReading.ratio(time.toSecondOfDay().toLong(), 86400,
            "${twoDigits(time.hour.toLong())}:${twoDigits(time.minute.toLong())}")
        LensMetric.HOUR -> LensReading.ratio((time.minute * 60 + time.second).toLong(), 3600,
            "${twoDigits(time.minute.toLong())}:${twoDigits(time.second.toLong())}")
        LensMetric.MUSIC -> song?.takeIf { it.duration > 0 && it.anchor.position >= 0 }?.let {
            val position = it.anchor.positionAt(elapsedMillis).coerceIn(0L, it.duration)
            LensReading.ratio(position, it.duration, "${(100.0 * position / it.duration).roundToInt()}%")
        } ?: LensReading.Unavailable
        LensMetric.STEPS -> steps?.let { LensReading.ratio(it.toLong(), goal.toLong(), it.toString()) }
            ?: LensReading.Unavailable
        LensMetric.POWER -> powerReading(power)
        LensMetric.USB_POWER -> powerReading(usbPower)
        LensMetric.COUNTDOWN -> countdown?.reading(wallMillis) ?: LensReading.Unavailable
        LensMetric.NOTIFICATIONS -> notifications?.let { LensReading.ratio(it.toLong(), 10, it.toString()) }
            ?: LensReading.Unavailable
        LensMetric.OFF -> LensReading.Unavailable
    }

    companion object {
        fun example(goal: Int) = LensData(
            time = LocalTime.of(14, 23, 36), wallMillis = 601000L, elapsedMillis = 0L,
            song = SongProgress(ProgressAnchor(86000L, 1f, 0L, false), 200000L),
            steps = (goal * 0.72f).roundToInt(), power = 38.5f, usbPower = 46.2f,
            countdown = RingCountdown(1000L, 1501000L), notifications = 4,
        )
    }
}
