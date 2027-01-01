package hook.HyperBackscreen.bridge

import android.app.Notification
import android.app.NotificationManager
import android.app.RemoteInput
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import hook.HyperBackscreen.BuildConfig
import hook.HyperBackscreen.common.BackgroundTasks
import hook.HyperBackscreen.common.Constants
import hook.HyperBackscreen.common.PackageListCodec

/** 系统授权后提供当前通知。变更广播不携带通知数据，打开面板时才提取正文。 */
class RearNoticeListener : NotificationListenerService() {
    private val handler = Handler(Looper.getMainLooper())
    private val signal = Runnable { RearPanelData.changed(this) }
    private val tokens = NoticeActions()
    private fun StatusBarNotification.stamp() = NoticeStamp(key, postTime, packageName)

    override fun onListenerConnected() {
        connected = this
        reconnect.connected()
        if (BuildConfig.DEBUG) Log.d(Constants.LOG_TAG, "Notice listener: connected")
        RearPanelData.changed(this)
    }

    override fun onListenerDisconnected() = detach()

    override fun onDestroy() {
        detach()
        super.onDestroy()
    }

    private fun detach() {
        handler.removeCallbacks(signal)
        tokens.clear()
        if (connected === this) {
            connected = null
            if (BuildConfig.DEBUG) Log.d(Constants.LOG_TAG, "Notice listener: disconnected")
            RearPanelData.changed(this)
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) = changed(sbn?.key)
    override fun onNotificationRemoved(sbn: StatusBarNotification?) = changed(sbn?.key)
    override fun onNotificationRankingUpdate(rankingMap: RankingMap?) = changed()

    private fun changed(key: String? = null) {
        if (connected !== this) return
        if (key != null) tokens.invalidate(key)
        if (!handler.hasCallbacks(signal)) handler.postDelayed(signal, 180L)
    }

    private fun allowedApps() = PackageListCodec.parse(
        PrefsBridge.readStringForUi(this, Constants.KEY_REAR_NOTIFICATION_APPS, ""))

    private fun visible(allowed: Set<String>): List<StatusBarNotification> {
        val rankings = currentRanking
        val rank = Ranking()
        return activeNotifications.orEmpty().filter { item ->
            runCatching {
                val note = item.notification
                NoticeKind(
                    app = item.packageName,
                    currentUser = item.user == Process.myUserHandle(),
                    dismissible = item.isClearable,
                    ongoing = item.isOngoing || note.flags and Notification.FLAG_FOREGROUND_SERVICE != 0,
                    summary = note.flags and Notification.FLAG_GROUP_SUMMARY != 0,
                    secret = note.visibility == Notification.VISIBILITY_SECRET,
                    suspended = !rankings.getRanking(item.key, rank) || rank.isSuspended,
                    dedicated = note.category == Notification.CATEGORY_CALL ||
                        note.category == Notification.CATEGORY_ALARM || note.extras.containsKey(Notification.EXTRA_MEDIA_SESSION),
                ).shown(allowed)
            }.getOrDefault(false)
        }.sortedByDescending { it.postTime }
    }

    internal fun metrics(count: Boolean, timer: Boolean) = Bundle().apply {
        if (count) putInt("count", visible(allowedApps()).size)
        if (timer) {
            val now = System.currentTimeMillis()
            activeNotifications.orEmpty().mapNotNull { item ->
                runCatching {
                    val n = item.notification
                    if (item.user != Process.myUserHandle() || n.visibility == Notification.VISIBILITY_SECRET ||
                        !n.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER) ||
                        !n.extras.getBoolean(Notification.EXTRA_CHRONOMETER_COUNT_DOWN)) null
                    else RearNoticePolicy.countdown(item.postTime, n.`when`, now)
                }.getOrNull()
            }.minByOrNull { it.endsAt }?.let {
                putLong("started", it.startedAt)
                putLong("ends", it.endsAt)
            }
        }
    }

    private data class Reply(val action: Notification.Action, val input: RemoteInput, val choices: List<String>)
    private fun reply(item: StatusBarNotification): Reply? {
        for (action in item.notification.actions.orEmpty()) {
            val target = action.actionIntent ?: continue
            if (target.isImmutable || target.creatorPackage != item.packageName ||
                target.creatorUserHandle != Process.myUserHandle() || action.isAuthenticationRequired) continue
            val input = action.remoteInputs?.firstOrNull {
                it.allowFreeFormInput || !it.choices.isNullOrEmpty()
            } ?: continue
            if (action.semanticAction != Notification.Action.SEMANTIC_ACTION_REPLY &&
                action.semanticAction != Notification.Action.SEMANTIC_ACTION_NONE) continue
            val choices = input.choices.orEmpty().map { it.toString() }
                .filter { it.isNotBlank() && it.length <= RearNoticePolicy.MAX_REPLY }.distinct().take(4)
            if (input.allowFreeFormInput || choices.isNotEmpty()) return Reply(action, input, choices)
        }
        return null
    }

    internal fun page(offset: Int): Bundle {
        val items = visible(allowedApps())
        val start = RearNoticePolicy.pageStart(offset, items.size)
        val rows = ArrayList<Bundle>()
        val stamps = ArrayList<NoticeStamp>()
        for (item in items.drop(start).take(RearNoticePolicy.PAGE)) {
            runCatching {
                val extras = item.notification.extras
                val text = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
                    ?: extras.getCharSequence(Notification.EXTRA_TEXT)
                rows.add(Bundle().apply {
                    putString("app", item.packageName)
                    putLong("time", item.postTime)
                    putString("title", RearNoticePolicy.plain(extras.getCharSequence(Notification.EXTRA_TITLE), 160))
                    putString("body", RearNoticePolicy.plain(text, 1200))
                    reply(item)?.let {
                        putBoolean("free", it.input.allowFreeFormInput)
                        putStringArrayList("choices", ArrayList(it.choices))
                    }
                })
                stamps.add(item.stamp())
            }
        }
        val ids = tokens.replace(stamps, items.map { it.stamp() })
        ids.rows.forEachIndexed { index, token -> rows[index].putString("id", token) }
        return Bundle().apply {
            putInt("total", items.size)
            putInt("start", start)
            putString("clearAllId", ids.clearAll)
            putParcelableArrayList("rows", rows)
            putBoolean("ok", true)
        }
    }

    /** 只清除列表生成时和操作时都可见的同一批通知。 */
    internal fun dismissAll(id: String): Boolean {
        val active = visible(allowedApps()).map { it.stamp() }
        val keys = tokens.consumeBatch(id, active)
        if (keys.isEmpty() || !RearPanelData.canShowMessages(this) || connected !== this) return false
        cancelNotifications(keys.toTypedArray())
        return true
    }

    /** 操作前重查这条通知、来源和发布时间。更新过的通知需要用户重新选择。 */
    internal fun act(id: String, text: String?): Boolean {
        val stamp = tokens.consume(id) ?: return false
        val item = visible(allowedApps()).singleOrNull { it.stamp() == stamp } ?: return false
        if (text == null) {
            if (!RearPanelData.canShowMessages(this) || connected !== this) return false
            cancelNotification(item.key)
        } else {
            val reply = reply(item) ?: return false
            if (!RearNoticePolicy.canReply(text, reply.input.allowFreeFormInput, reply.choices)) return false
            val result = Intent()
            RemoteInput.addResultsToIntent(arrayOf(reply.input), result,
                Bundle().apply { putCharSequence(reply.input.resultKey, text) })
            RemoteInput.setResultsSource(result, RemoteInput.SOURCE_CHOICE)
            if (!RearPanelData.canShowMessages(this) || connected !== this) return false
            reply.action.actionIntent.send(this, 0, result)
        }
        return true
    }

    companion object {
        private val reconnect = NoticeReconnect()
        @Volatile internal var connected: RearNoticeListener? = null
            private set

        /** 调用方已检查通知使用权。进程被系统回收后，授权仍在，但服务可能尚未绑定。 */
        fun connect(context: Context, fromPanel: Boolean = false): RearNoticeListener? {
            connected?.let { return it }
            if (reconnect.request(SystemClock.elapsedRealtime())) {
                runCatching {
                    requestRebind(ComponentName(context, RearNoticeListener::class.java))
                    if (BuildConfig.DEBUG) Log.d(Constants.LOG_TAG, "Notice listener: requested rebind")
                }.onFailure { Log.w(Constants.LOG_TAG, "Notice listener: rebind failed (${it.javaClass.simpleName})") }
            }
            if (fromPanel && connected == null && refresh.request(SystemClock.elapsedRealtime())) {
                val app = context.applicationContext
                Handler(Looper.getMainLooper()).postDelayed({
                    if (connected == null) runCatching {
                        BackgroundTasks.executeNotice { refreshRegistration(app) }
                    }.onFailure { Log.w(Constants.LOG_TAG, "Notice listener: refresh queue unavailable") }
                }, 600L)
            }
            return connected
        }

        // 自启动被系统拒绝后，requestRebind 有时不会触发新的绑定。仅在用户打开通知页且
        // 服务仍未连接时，在清单默认启用与显式启用之间切换，让系统重新检查组件。
        private val refresh = NoticeReconnect(30_000L)

        private fun refreshRegistration(context: Context) {
            runCatching {
                if (connected != null || !granted(context) ||
                    !PrefsBridge.readForUi(context, Constants.KEY_REAR_NOTIFICATIONS, false)) return
                val component = ComponentName(context, RearNoticeListener::class.java)
                val manager = context.packageManager
                val state = when (manager.getComponentEnabledSetting(component)) {
                    PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
                    else -> return
                }
                if (connected != null) return
                manager.setComponentEnabledSetting(component, state, PackageManager.DONT_KILL_APP)
                if (BuildConfig.DEBUG) Log.d(Constants.LOG_TAG, "Notice listener: refreshed registration")
            }.onFailure { Log.w(Constants.LOG_TAG, "Notice listener: refresh failed (${it.javaClass.simpleName})") }
        }

        fun granted(context: Context): Boolean = runCatching {
            context.getSystemService(NotificationManager::class.java)
                ?.isNotificationListenerAccessGranted(ComponentName(context, RearNoticeListener::class.java)) == true
        }.getOrDefault(false)
    }
}
