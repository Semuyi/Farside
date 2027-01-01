package hook.HyperBackscreen.bridge

import android.content.ContentResolver
import android.content.Context
import android.database.ContentObserver
import android.os.Bundle
import android.os.Process
import android.provider.Settings
import androidx.core.net.toUri
import hook.HyperBackscreen.common.PackageListCodec

/** 在背屏中心读取系统提供的锁屏列表。锁屏页没有操作凭据，也不读取通知监听服务中的正文。 */
internal object LockscreenNotices {
    val notifications = "content://keyguard.notification/notifications".toUri()
    private const val SHOW = "lock_screen_show_notifications"
    private const val REAR = "sub_screen_notification_enable"
    private const val PRIVATE = "lock_screen_allow_private_notifications"
    private const val DETAIL = "sub_screen_notification_detail_enable"
    private const val FACE = "face_unlock_success_show_message"

    fun observe(resolver: ContentResolver, observer: ContentObserver) {
        for (key in listOf(SHOW, REAR, PRIVATE, DETAIL, FACE, "enabled_notification_listeners")) {
            resolver.registerContentObserver(Settings.Secure.getUriFor(key), false, observer)
        }
        resolver.registerContentObserver(notifications, true, observer)
    }

    fun visibility(resolver: ContentResolver): NoticeVisibility = runCatching {
        fun enabled(key: String, default: Int = 0) = Settings.Secure.getInt(resolver, key, default) == 1
        RearNoticePolicy.lockscreen(enabled(SHOW, 1), enabled(REAR), enabled(PRIVATE, 1),
            enabled(DETAIL), enabled(FACE))
    }.getOrDefault(NoticeVisibility.HIDDEN)

    fun page(context: Context, offset: Int, apps: String): Bundle {
        val resolver = context.contentResolver
        val mode = visibility(resolver)
        val page = Bundle().apply {
            putBoolean("locked", true)
            putString("visibility", mode.name)
        }
        if (mode == NoticeVisibility.HIDDEN) return page
        val detail = mode == NoticeVisibility.DETAIL
        val allowed = PackageListCodec.parse(apps)
        val user = Process.myUid() / 100000
        val columns = mutableListOf("_id", "pkg", "user_id", "post_time", "focus_notification")
        if (detail) columns.addAll(listOf("title", "content"))
        val rows = ArrayList<Bundle>()
        resolver.query(notifications, columns.toTypedArray(), "user_id=?", arrayOf(user.toString()),
            "post_time DESC")?.use { cursor ->
            val id = cursor.getColumnIndexOrThrow("_id")
            val app = cursor.getColumnIndexOrThrow("pkg")
            val owner = cursor.getColumnIndexOrThrow("user_id")
            val time = cursor.getColumnIndexOrThrow("post_time")
            val focus = cursor.getColumnIndex("focus_notification")
            val title = cursor.getColumnIndex("title")
            val body = cursor.getColumnIndex("content")
            while (cursor.moveToNext()) {
                val pkg = cursor.getString(app) ?: continue
                if (!RearNoticePolicy.includeLocked(pkg, allowed,
                        !cursor.isNull(owner) && cursor.getInt(owner) == user,
                        focus >= 0 && cursor.getInt(focus) == 1)) continue
                rows.add(Bundle().apply {
                    putString("id", "locked:${cursor.getLong(id)}")
                    putString("app", pkg)
                    putLong("time", cursor.getLong(time))
                    if (detail) {
                        if (title >= 0) putString("title", RearNoticePolicy.plain(cursor.getString(title), 160))
                        if (body >= 0) putString("body", RearNoticePolicy.plain(cursor.getString(body), 1200))
                    }
                })
            }
        } ?: return page
        val start = RearNoticePolicy.pageStart(offset, rows.size)
        page.putInt("start", start)
        page.putInt("total", rows.size)
        page.putParcelableArrayList("rows", ArrayList(rows.drop(start).take(RearNoticePolicy.PAGE)))
        page.putBoolean("ok", true)
        return page
    }
}
