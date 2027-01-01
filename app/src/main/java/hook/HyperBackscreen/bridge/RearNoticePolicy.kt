package hook.HyperBackscreen.bridge

import hook.HyperBackscreen.batteryring.RingCountdown
import java.util.UUID

internal data class NoticeStamp(val key: String, val posted: Long, val app: String)

internal data class NoticeActionIds(val rows: List<String>, val clearAll: String?)

/** 行操作只对应当前页，一键清除对应生成列表时符合筛选条件的全部通知。 */
internal class NoticeActions {
    private val current = HashMap<String, NoticeStamp>()
    private var batch = mutableSetOf<NoticeStamp>()
    private var batchId: String? = null

    @Synchronized fun invalidate(key: String) {
        current.values.removeAll { it.key == key }
        batch.removeAll { it.key == key }
    }

    @Synchronized fun clear() {
        current.clear()
        batch.clear()
        batchId = null
    }

    @Synchronized fun consume(token: String) = current.remove(token)?.also { batch.remove(it) }

    @Synchronized fun consumeBatch(token: String, active: Collection<NoticeStamp>): List<String> {
        if (token != batchId) return emptyList()
        val keys = active.filter { it in batch }.map { it.key }.distinct()
        clear()
        return keys
    }

    @Synchronized fun replace(page: List<NoticeStamp>, all: Collection<NoticeStamp>): NoticeActionIds {
        val previous = current.entries.associate { it.value to it.key }
        current.clear()
        val rows = page.map { stamp ->
            val id = previous[stamp] ?: UUID.randomUUID().toString()
            current[id] = stamp
            id
        }
        val next = all.toMutableSet()
        if (next.isEmpty()) batchId = null
        else if (next != batch) batchId = UUID.randomUUID().toString()
        batch = next
        return NoticeActionIds(rows, batchId)
    }
}

/** 只处理当前用户可清除的普通通知。通话、闹钟和媒体会话由原生卡片显示。 */
internal data class NoticeKind(
    val app: String,
    val currentUser: Boolean,
    val dismissible: Boolean,
    val ongoing: Boolean,
    val summary: Boolean,
    val secret: Boolean,
    val suspended: Boolean,
    val dedicated: Boolean,
) {
    fun shown(allowed: Set<String>) = currentUser && dismissible && !ongoing && !summary && !secret &&
        !suspended && !dedicated && (allowed.isEmpty() || app in allowed)
}

internal enum class NoticeVisibility { HIDDEN, SUMMARY, DETAIL }

/** 合并多个页面与信息环在同一时间段内的连接请求。 */
internal class NoticeReconnect(private val intervalMs: Long = 5_000L) {
    private var lastAttempt: Long? = null

    @Synchronized fun request(now: Long): Boolean {
        val last = lastAttempt
        if (last != null && now - last < intervalMs) return false
        lastAttempt = now
        return true
    }

    @Synchronized fun connected() { lastAttempt = null }
}

internal object RearNoticePolicy {
    const val PAGE = 16
    const val MAX_REPLY = 80

    fun lockscreen(show: Boolean, rear: Boolean, allowPrivate: Boolean, detail: Boolean,
                   requireFace: Boolean): NoticeVisibility = when {
        !show || !rear -> NoticeVisibility.HIDDEN
        !allowPrivate || !detail || requireFace -> NoticeVisibility.SUMMARY
        else -> NoticeVisibility.DETAIL
    }

    fun includeLocked(app: String, allowed: Set<String>, currentUser: Boolean, focus: Boolean) =
        currentUser && !focus && app.isNotBlank() && (allowed.isEmpty() || app in allowed)

    fun pageStart(offset: Int, size: Int): Int {
        val last = (size.coerceAtLeast(1) - 1) / PAGE
        return (offset / PAGE).coerceIn(0, last) * PAGE
    }

    fun replyOptions(choices: List<String>, free: Boolean, presets: List<String>): List<String> =
        (if (free) choices + presets else choices)
            .filter { canReply(it, free, choices) }.distinct().take(4)

    fun plain(value: CharSequence?, limit: Int): String =
        value?.take(limit)?.toString()?.replace('\u0000', ' ')?.trim().orEmpty()

    fun countdown(posted: Long, end: Long, now: Long): RingCountdown? {
        if (posted <= 0 || posted > now || end <= now || end - posted > 7L * 24 * 60 * 60 * 1000) return null
        return RingCountdown(posted, end)
    }

    fun canReply(value: String, freeForm: Boolean, choices: List<String>): Boolean =
        value.isNotBlank() && value.length <= MAX_REPLY && (freeForm || value in choices)
}
