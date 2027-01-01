package hook.HyperBackscreen.panel

import android.Manifest
import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.graphics.Typeface
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.text.format.DateUtils
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.view.isEmpty
import hook.HyperBackscreen.BuildConfig
import hook.HyperBackscreen.bridge.LockscreenNotices
import hook.HyperBackscreen.bridge.NoticeVisibility
import hook.HyperBackscreen.bridge.RearNoticePolicy
import hook.HyperBackscreen.bridge.RearPanelData
import hook.HyperBackscreen.common.Constants

/** 只有正在显示的通知页持有这一页的文字。离开页面时一并清理选择和异步回调。 */
internal class PanelNoticePage(
    private val session: PanelSession,
    private val palette: PanelPalette,
    private val strings: PanelStrings,
    safeLeft: Int,
) {
    private val context = session.activity
    private val content = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(safeLeft + context.dpPx(12), context.dpPx(8), context.dpPx(12), context.dpPx(18))
    }
    private var open = false
    private var generation = 0
    private var offset = 0
    private var busy = false
    private var pendingRefresh = false
    private var readOnly = true
    private var screenOff = false
    private var observed = false
    private val timeout = Runnable {
        if (open && busy) {
            val refresh = pendingRefresh
            reset()
            message(strings.noticeFailed, retry = true)
            Log.w(Constants.LOG_TAG, "Notice panel: read timed out")
            if (refresh) load()
        }
    }
    private val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean, uri: Uri?) {
            if (!open) return
            if (uri?.authority == LockscreenNotices.notifications.authority) {
                if (readOnly) load()
            } else reload()
        }
    }
    private val expanded = mutableSetOf<String>()
    private var visibleRows: List<String>? = null
    private var clearAllId: String? = null
    private var lastLoad: Boolean? = null
    private var previousTotal = -1
    private var updateEditor: (() -> Unit)? = null
    private var replying: String? = null
    private var phrase: String? = null
    private val keyguard = context.getSystemService(KeyguardManager::class.java)
    private var watchingKeyguard = false
    private val keyguardChanged = KeyguardManager.KeyguardLockedStateListener { locked ->
        if (open) {
            if (!locked) screenOff = false
            reload()
        }
    }
    private val changes = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (!open) return
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF, Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> {
                    // 主屏熄灭到 Keyguard 状态更新之间也只允许读取锁屏列表。
                    screenOff = intent.action == Intent.ACTION_SCREEN_OFF
                    reload()
                }
                RearPanelData.CHANGED -> load()
            }
        }
    }

    val view: ScrollView = object : ScrollView(context) {
        override fun onDetachedFromWindow() {
            close()
            super.onDetachedFromWindow()
        }

        override fun onVisibilityAggregated(isVisible: Boolean) {
            super.onVisibilityAggregated(isVisible)
            if (!open) return
            if (!isVisible) {
                reset()
            } else if (visibleRows == null) {
                load()
            }
        }
    }.apply {
        visibility = View.GONE
        isSaveEnabled = false
        contentSensitivity = View.CONTENT_SENSITIVITY_SENSITIVE
        importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS
        isVerticalScrollBarEnabled = false
        overScrollMode = View.OVER_SCROLL_NEVER
        addView(content, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
    }

    fun setVisible(visible: Boolean) {
        if (!visible) {
            close()
            view.visibility = View.GONE
            return
        }
        view.visibility = View.VISIBLE
        if (!open) {
            open = true
            screenOff = false
            watchKeyguard(true)
            observed = runCatching {
                LockscreenNotices.observe(context.contentResolver, observer)
            }.isSuccess
            runCatching {
                context.registerReceiver(changes, IntentFilter(Intent.ACTION_SCREEN_OFF).apply {
                    addAction(Intent.ACTION_SCREEN_ON)
                    addAction(Intent.ACTION_USER_PRESENT)
                }, Context.RECEIVER_NOT_EXPORTED)
                context.registerReceiver(changes, IntentFilter(RearPanelData.CHANGED),
                    Constants.PERMISSION_SYNC_HOST, null, Context.RECEIVER_EXPORTED)
            }
            message(strings.noticeLoad)
        }
        load()
    }

    // 在背屏中心进程中执行，权限由宿主持有。模块应用仅在查询时检查解锁状态。
    @SuppressLint("MissingPermission")
    private fun watchKeyguard(enable: Boolean) {
        if (enable == watchingKeyguard || keyguard == null) return
        runCatching {
            if (enable) {
                if (context.checkSelfPermission(Manifest.permission.SUBSCRIBE_TO_KEYGUARD_LOCKED_STATE)
                    != PackageManager.PERMISSION_GRANTED) return
                keyguard.addKeyguardLockedStateListener(context.mainExecutor, keyguardChanged)
            } else keyguard.removeKeyguardLockedStateListener(keyguardChanged)
            watchingKeyguard = enable
        }
    }

    private fun reset() {
        view.removeCallbacks(timeout)
        generation++
        busy = false
        pendingRefresh = false
        readOnly = true
        expanded.clear()
        visibleRows = null
        clearAllId = null
        previousTotal = -1
        updateEditor = null
        replying = null
        phrase = null
        offset = 0
        content.removeAllViews()
        view.scrollTo(0, 0)
    }

    private fun close() {
        if (!open) return
        open = false
        lastLoad = null
        runCatching { context.contentResolver.unregisterContentObserver(observer) }
        observed = false
        watchKeyguard(false)
        runCatching { context.unregisterReceiver(changes) }
        reset()
    }

    private fun reload() {
        reset()
        if (canRead()) {
            message(strings.noticeLoad)
            load()
        }
    }

    private fun canRead() = open && session.isActive && view.isShown
    private fun isLocked() = screenOff || !RearPanelData.unlocked(context)

    private fun load(start: Int = offset, status: String? = null) {
        if (!canRead()) return
        if (busy) {
            pendingRefresh = true
            return
        }
        busy = true
        val current = ++generation
        val locked = isLocked()
        if (locked && !readOnly) {
            reload()
            return
        }
        val args = Bundle().apply {
            putInt("start", start)
            putBoolean("locked", locked)
        }
        view.postDelayed(timeout, READ_TIMEOUT_MS)
        RearPanelData.request(context, RearPanelData.LIST, args) { result ->
            if (current != generation) return@request
            view.removeCallbacks(timeout)
            busy = false
            if (!canRead()) return@request
            if (locked != isLocked()) {
                reload()
                return@request
            }
            val mode = result.getString("visibility")
            val ok = result.getBoolean("ok")
            if (BuildConfig.DEBUG && lastLoad != ok) Log.d(Constants.LOG_TAG,
                "Notice panel: loaded=$ok locked=$locked pending=${result.getBoolean("pending")}")
            lastLoad = ok
            if (!ok) {
                // 连接回调可能早于这次查询返回，保留已经到达的刷新请求。
                val refresh = pendingRefresh
                reset()
                message(when {
                    mode == NoticeVisibility.HIDDEN.name -> strings.noticeUnlock
                    result.getBoolean("accessRequired") -> strings.noticeAccess
                    result.getBoolean("pending") -> strings.noticeDisconnected
                    else -> strings.noticeFailed
                }, retry = true)
                if (refresh) load()
                return@request
            }
            if (locked != result.getBoolean("locked") || locked && (!observed ||
                    mode != LockscreenNotices.visibility(context.contentResolver).name)) {
                reset()
                message(strings.noticeUnlock, retry = true)
                return@request
            }
            readOnly = locked
            runCatching { render(result, status) }.onFailure {
                reset()
                message(strings.noticeChanged, retry = true)
            }
            if (pendingRefresh) {
                pendingRefresh = false
                load()
            }
        }
    }

    private fun act(command: String, id: String, text: String? = null) {
        if (busy || !canRead()) return
        if (readOnly || isLocked()) {
            reload()
            return
        }
        busy = true
        val current = ++generation
        val args = Bundle().apply {
            putString("id", id)
            if (text != null) putString("reply", text)
        }
        RearPanelData.request(context, command, args) { result ->
            if (current != generation) return@request
            busy = false
            pendingRefresh = false
            replying = null
            phrase = null
            updateEditor = null
            visibleRows = null
            if (!canRead()) return@request
            val ok = result.getBoolean("ok")
            if (BuildConfig.DEBUG) Log.d(Constants.LOG_TAG, "Notice panel: $command accepted=$ok")
            if (ok && command == RearPanelData.DISMISS_ALL) {
                offset = 0
                view.scrollTo(0, 0)
            }
            load(status = when {
                !ok -> strings.noticeChanged
                text != null -> strings.noticeDone
                else -> null
            })
        }
    }

    private fun render(page: Bundle, status: String?) {
        val rows = page.getParcelableArrayList("rows", Bundle::class.java).orEmpty()
        val start = page.getInt("start")
        val total = page.getInt("total")
        val batch = page.getString("clearAllId")
        val identifiers = rows.map { requireNotNull(it.getString("id")) }
        // 系统排名通知也会触发刷新。保留当前按钮与滚动位置，避免打断用户的点击。
        if (!readOnly && status == null && total == previousTotal && start == offset &&
            identifiers == visibleRows && batch == clearAllId) return
        if (BuildConfig.DEBUG && previousTotal > 0 && total == 0) Log.d(Constants.LOG_TAG, "Notice panel: empty=true")
        previousTotal = total
        clearAllId = batch
        visibleRows = identifiers
        updateEditor = null
        val top = if (offset == start && status == null) view.scrollY else 0
        offset = start
        content.removeAllViews()
        if (rows.none { it.getString("id") == replying }) {
            replying = null
            phrase = null
        }
        expanded.retainAll(identifiers.toSet())
        if (!readOnly && status != null) message(status)
        if (rows.isEmpty()) {
            message(strings.noticeEmpty, retry = true)
        } else if (readOnly) {
            content.addView(label(strings.noticeCount(total), palette.summary), space(0))
        } else if (batch != null) {
            content.addView(row().apply {
                addView(label(strings.noticeCount(total), palette.summary),
                    LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
                button(strings.noticeClearAll, backgroundColor = palette.tile) {
                    if (batch == clearAllId) act(RearPanelData.DISMISS_ALL, batch)
                }
            }, space(0))
        }
        rows.forEach { row -> content.addView(card(row), space()) }
        if (start > 0 || start + RearNoticePolicy.PAGE < total) {
            content.addView(row().apply {
                if (start > 0) button(strings.noticePrevious) { load(start - RearNoticePolicy.PAGE) }
                if (start + RearNoticePolicy.PAGE < total) button(strings.noticeNext) { load(start + RearNoticePolicy.PAGE) }
            }, space())
        }
        view.scrollTo(0, top)
    }

    private fun message(value: String, retry: Boolean = false) {
        content.addView(label(value, palette.summary, PANEL_TITLE_TEXT_SP, 5).apply {
            gravity = Gravity.CENTER
            minimumHeight = context.dpPx(48)
        }, space())
        if (retry) content.addView(row().apply { button(strings.noticeRetry) { load() } }, space())
    }

    private fun card(item: Bundle): View {
        val id = requireNotNull(item.getString("id"))
        val app = requireNotNull(item.getString("app"))
        val header = row()
        val packages = context.packageManager
        val info = runCatching { packages.getApplicationInfo(app, 0) }.getOrNull()
        val title = runCatching { info?.loadLabel(packages)?.toString() }.getOrNull() ?: app
        val icon = runCatching { info?.loadIcon(packages) }.getOrNull()
        if (icon != null) header.addView(ImageView(context).apply {
            setImageDrawable(icon)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, LinearLayout.LayoutParams(context.dpPx(18), context.dpPx(18)).apply { marginEnd = context.dpPx(6) })
        header.addView(label(title, palette.summary), LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f))
        header.addView(label(DateUtils.getRelativeTimeSpanString(item.getLong("time"),
            System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS).toString(), palette.summary))
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = fill(palette.tile, PanelPalette.TILE_CORNER_DP)
            setPadding(context.dpPx(12), context.dpPx(10), context.dpPx(12), context.dpPx(8))
            addView(header)
        }
        val subject = label(item.getString("title").orEmpty(), palette.onTile, PANEL_TITLE_TEXT_SP)
        subject.setTypeface(Typeface.DEFAULT, Typeface.BOLD)
        if (subject.text.isNotBlank()) card.addView(subject, space(4))
        val body = label(item.getString("body").orEmpty(), palette.onTile, PANEL_TITLE_TEXT_SP, 2)
        if (body.text.isNotBlank()) card.addView(body, space(3))
        fun expand() {
            subject.maxLines = if (id in expanded) Int.MAX_VALUE else 1
            body.maxLines = if (id in expanded) Int.MAX_VALUE else 2
        }
        expand()
        card.setOnClickListener {
            if (canRead()) {
                if (!expanded.add(id)) expanded.remove(id)
                expand()
            }
        }
        if (readOnly) return card
        val options = RearNoticePolicy.replyOptions(item.getStringArrayList("choices").orEmpty(),
            item.getBoolean("free"), strings.replies)
        val controls = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        card.addView(controls, space(2))
        fun actions(reveal: Boolean = false) {
            controls.removeAllViews()
            val choice = phrase
            if (replying == id) {
                updateEditor = { actions() }
                if (choice == null) {
                    options.chunked(2).forEach { pair ->
                        controls.addView(row().apply {
                            pair.forEach { text -> button(text) { phrase = text; actions(reveal = true) } }
                        }, space(4))
                    }
                } else {
                    controls.addView(label(choice, palette.accent, PANEL_TITLE_TEXT_SP, 10), space())
                }
                controls.addView(row().apply {
                    button(strings.noticeCancel) { replying = null; phrase = null; updateEditor = null; actions() }
                    if (choice != null) button(strings.noticeSend, true) { act(RearPanelData.REPLY, id, choice) }
                }, space(4))
            } else {
                controls.addView(row().apply {
                    button(strings.noticeClear) { act(RearPanelData.DISMISS, id) }
                    if (options.isNotEmpty()) button(strings.noticeReply, true) {
                        val previous = updateEditor
                        replying = id
                        phrase = null
                        previous?.invoke()
                        actions(reveal = true)
                    }
                }, space(4))
            }
            if (reveal) controls.post {
                if (open && replying == id && controls.isShown) {
                    controls.requestRectangleOnScreen(Rect(0, 0, controls.width, controls.height))
                }
            }
        }
        actions()
        return card
    }

    private fun row() = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }

    private fun label(value: String, color: Int, size: Float = PANEL_VALUE_TEXT_SP, lines: Int = 1) =
        TextView(context).apply {
            text = value
            textSize = size
            maxLines = lines
            ellipsize = TextUtils.TruncateAt.END
            setTextColor(color)
            isSaveEnabled = false
        }

    private fun LinearLayout.button(
        value: String,
        primary: Boolean = false,
        backgroundColor: Int = if (primary) palette.tileOn else palette.background,
        click: () -> Unit,
    ) {
        val margin = if (isEmpty()) 0 else context.dpPx(6)
        addView(label(value, if (primary) palette.onTileOn else palette.onTile, lines = 2).apply {
            gravity = Gravity.CENTER
            minimumHeight = context.dpPx(36)
            setPadding(context.dpPx(5), 0, context.dpPx(5), 0)
            background = fill(backgroundColor, 12)
            isFocusable = true
            accessibilityDelegate = buttonDelegate()
            addPressFeedback()
            setOnClickListener { if (!busy && canRead()) click() }
        }, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = margin })
    }

    private fun space(gap: Int = 8) = LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply {
        topMargin = context.dpPx(gap)
    }

    private fun fill(color: Int, corner: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = context.dp(corner)
    }

    private companion object {
        const val READ_TIMEOUT_MS = 2_000L
    }
}
