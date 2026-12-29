package hook.HyperBackscreen.batteryring

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.BatteryManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.View
import hook.HyperBackscreen.BuildConfig
import hook.HyperBackscreen.bridge.RearPanelData
import hook.HyperBackscreen.common.BackgroundTasks
import hook.HyperBackscreen.common.Constants
import hook.HyperBackscreen.lyric.ProgressAnchor
import java.time.LocalTime

/** 按两个镜头的实际选项订阅数据。同一项只取一次，视图隐藏时释放全部订阅。 */
internal class LensSources(private val view: View, private val settings: LensSettings) {
    private val context = view.context
    private var active = false
    private var aod = false
    private var charging = false
    private var wired = false
    private var voltage = 0
    private var generation = 0
    private var powerGeneration = 0
    private var playback: RingPlayback? = null
    private var lastSteps = -1L
    private var lastNotice = -1L
    private val availability = mutableMapOf<LensMetric, Boolean>()
    var data = LensData(LocalTime.now(), System.currentTimeMillis(), SystemClock.elapsedRealtime())
        private set

    private val tick = Runnable { if (active) refreshTime() }
    private val powerTick = Runnable { if (active) readPower() }
    private fun report(metric: LensMetric, present: Boolean) {
        if (BuildConfig.DEBUG && metric in settings && availability.put(metric, present) != present) {
            Log.d(Constants.LOG_TAG, "Lens ${metric.key} available=$present")
        }
    }
    private val clock = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (!active) return
            if (intent.action != Intent.ACTION_TIME_TICK || LocalTime.now().let { it.hour == 0 && it.minute == 0 }) {
                data = data.copy(steps = null)
                readSteps()
                readNotices()
            } else if (SystemClock.elapsedRealtime() - lastSteps >= 60_000) readSteps()
            if (aod) readPower()
            refreshTime()
        }
    }
    private val signal = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (!active) return
            if (intent.action == RearPanelData.CHANGED) readNotices()
            if (intent.action == RearPanelData.MOTION_CHANGED) readSteps()
        }
    }

    fun start(inAod: Boolean) {
        if (active && inAod == aod) return
        aod = inAod
        if (!active) {
            active = true
            generation++
            if (LensMetric.MUSIC in settings) {
                playback = RingPlayback(context) {
                    if (active) {
                        data = data.copy(song = it)
                        report(LensMetric.MUSIC, it != null)
                        refreshTime()
                    }
                }.also { runCatching { it.start() } }
            }
            runCatching {
                context.registerReceiver(clock, IntentFilter(Intent.ACTION_TIME_TICK).apply {
                    addAction(Intent.ACTION_TIME_CHANGED)
                    addAction(Intent.ACTION_TIMEZONE_CHANGED)
                    addAction(Intent.ACTION_DATE_CHANGED)
                }, Context.RECEIVER_NOT_EXPORTED)
            }
            if (settings.needsNotifications || LensMetric.STEPS in settings) {
                runCatching {
                    context.registerReceiver(signal, IntentFilter(RearPanelData.CHANGED).apply {
                        addAction(RearPanelData.MOTION_CHANGED)
                    }, Constants.PERMISSION_SYNC_HOST, null, Context.RECEIVER_EXPORTED)
                }
            }
            readNotices()
            readSteps()
            if (BuildConfig.DEBUG) Log.d(Constants.LOG_TAG, "Lens sources attached: ${settings.top.key},${settings.bottom.key}")
        }
        refreshTime()
        readPower()
    }

    fun stop() {
        if (!active) return
        active = false
        generation++
        powerGeneration++
        view.removeCallbacks(tick)
        view.removeCallbacks(powerTick)
        runCatching { context.unregisterReceiver(clock) }
        runCatching { context.unregisterReceiver(signal) }
        playback?.stop()
        playback = null
        availability.clear()
        data = data.copy(notifications = null, steps = null, song = null, countdown = null, power = null, usbPower = null)
    }

    fun onBattery(isCharging: Boolean, milliVolts: Int, isWired: Boolean) {
        val changed = isCharging != charging || wired != isWired
        charging = isCharging
        wired = isWired
        voltage = milliVolts
        if (active && changed) readPower()
    }

    private fun refreshTime() {
        view.removeCallbacks(tick)
        val now = System.currentTimeMillis()
        data = data.copy(time = LocalTime.now(), wallMillis = now, elapsedMillis = SystemClock.elapsedRealtime())
        // 结束的通知可能继续保留在通知栏，及时选取下一项仍在运行的计时器。
        if (active && data.countdown?.let { now >= it.endsAt } == true) {
            data = data.copy(countdown = null)
            readNotices()
        }
        view.invalidate()
        if (aod || !active) return
        val moving = data.song?.let { it.anchor.playing && it.anchor.positionAt(data.elapsedMillis) < it.duration } == true
        if (LensMetric.HOUR in settings || moving || (data.countdown?.endsAt ?: 0L) > now) {
            view.postDelayed(tick, 1000L - now % 1000L)
        }
    }

    private fun readNotices() {
        if (!settings.needsNotifications) return
        val current = generation
        val request = ++lastNotice
        RearPanelData.request(context, RearPanelData.NOTICES) { result ->
            if (!active || current != generation || request != lastNotice) return@request
            val timer = if (result.containsKey("ends"))
                RingCountdown(result.getLong("started"), result.getLong("ends")) else null
            data = data.copy(countdown = timer, notifications = result.getInt("count", -1).takeIf { it >= 0 })
            refreshTime()
            report(LensMetric.NOTIFICATIONS, data.notifications != null)
            report(LensMetric.COUNTDOWN, timer != null)
        }
    }

    private fun readSteps() {
        if (LensMetric.STEPS !in settings) return
        lastSteps = SystemClock.elapsedRealtime()
        val current = generation
        RearPanelData.request(context, RearPanelData.STEPS) { reply ->
            if (!active || current != generation) return@request
            data = data.copy(steps = reply.getInt("steps", -1).takeIf { it >= 0 })
            view.invalidate()
            report(LensMetric.STEPS, data.steps != null)
        }
    }

    private fun readPower() {
        view.removeCallbacks(powerTick)
        val battery = charging && LensMetric.POWER in settings
        val usb = wired && LensMetric.USB_POWER in settings
        val current = ++powerGeneration
        if ((!battery && data.power != null) || (!usb && data.usbPower != null)) {
            data = data.copy(power = data.power.takeIf { battery }, usbPower = data.usbPower.takeIf { usb })
            view.invalidate()
        }
        if (!battery) report(LensMetric.POWER, false)
        if (!usb) report(LensMetric.USB_POWER, false)
        if (!battery && !usb) return
        val mv = voltage
        if (battery) runCatching {
            val manager = context.getSystemService(BatteryManager::class.java)
            BackgroundTasks.execute {
                val watts = runCatching {
                    chargingWatts(manager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW), mv)
                }.getOrNull()
                view.post {
                    if (active && current == powerGeneration) {
                        data = data.copy(power = watts)
                        report(LensMetric.POWER, watts != null)
                        view.invalidate()
                    }
                }
            }
        }
        if (usb) RearPanelData.request(context, RearPanelData.USB) { result ->
            if (active && current == powerGeneration) {
                data = data.copy(usbPower = result.getFloat("watts", -1f).takeIf { it >= 0f })
                view.invalidate()
                report(LensMetric.USB_POWER, data.usbPower != null)
            }
        }
        if (!aod) view.postDelayed(powerTick, 5000L)
    }
}

/** 订阅背屏中心已有权限可见的媒体会话。只读取时长和进度。 */
private class RingPlayback(context: Context, private val update: (SongProgress?) -> Unit) {
    private val manager = context.getSystemService(MediaSessionManager::class.java)
    private val listener = ComponentName(context, Constants.TARGET_PACKAGE + ".smartassistant.SmartAssistantNotificationListenerService")
    private val handler = Handler(Looper.getMainLooper())
    private var controllers = emptyList<MediaController>()
    private var stopped = false
    private val callback = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = publish()
        override fun onMetadataChanged(metadata: MediaMetadata?) = publish()
        override fun onSessionDestroyed() = refresh()
    }
    private val sessions = MediaSessionManager.OnActiveSessionsChangedListener { bind(it.orEmpty()) }

    fun start() {
        manager.addOnActiveSessionsChangedListener(sessions, listener, handler)
        refresh()
    }

    private fun refresh() = bind(runCatching { manager.getActiveSessions(listener) }.getOrNull().orEmpty())

    private fun bind(list: List<MediaController>) {
        if (stopped) return
        controllers.forEach { runCatching { it.unregisterCallback(callback) } }
        controllers = list.toList()
        controllers.forEach { runCatching { it.registerCallback(callback, handler) } }
        publish()
    }

    private fun publish() {
        if (stopped) return
        val songs = controllers.mapNotNull { controller ->
            runCatching {
                val state = controller.playbackState ?: return@runCatching null
                val playing = state.state == PlaybackState.STATE_PLAYING
                if (!playing && state.state != PlaybackState.STATE_PAUSED && state.state != PlaybackState.STATE_BUFFERING)
                    return@runCatching null
                val duration = controller.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0
                if (duration <= 0 || state.position < 0) return@runCatching null
                SongProgress(ProgressAnchor(state.position, state.playbackSpeed,
                    state.lastPositionUpdateTime.takeIf { it > 0 } ?: SystemClock.elapsedRealtime(), playing), duration)
            }.getOrNull()
        }
        update(songs.firstOrNull { it.anchor.playing } ?: songs.firstOrNull())
    }

    fun stop() {
        stopped = true
        runCatching { manager.removeOnActiveSessionsChangedListener(sessions) }
        controllers.forEach { runCatching { it.unregisterCallback(callback) } }
        controllers = emptyList()
    }
}
