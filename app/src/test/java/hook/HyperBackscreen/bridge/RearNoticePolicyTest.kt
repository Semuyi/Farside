package hook.HyperBackscreen.bridge

import hook.HyperBackscreen.batteryring.RingCountdown
import org.junit.Assert.*
import org.junit.Test

class RearNoticePolicyTest {
    private val normal = NoticeKind("example.chat", currentUser = true, dismissible = true,
        ongoing = false, summary = false, secret = false, suspended = false, dedicated = false)

    @Test fun applicationSelectionAppliesToVisibleMessages() {
        assertTrue(normal.shown(emptySet()))
        assertTrue(normal.shown(setOf(normal.app)))
        assertFalse(normal.shown(setOf("example.mail")))
        assertFalse(normal.copy(app = "example.chat.work").shown(setOf(normal.app)))
    }

    @Test fun lockscreenHonorsBothSwitchesAndEveryPrivacyRestriction() {
        for (bits in 0 until 32) {
            val flags = List(5) { bits and (1 shl it) != 0 }
            val expected = when {
                bits and 3 != 3 -> NoticeVisibility.HIDDEN
                bits == 15 -> NoticeVisibility.DETAIL
                else -> NoticeVisibility.SUMMARY
            }
            assertEquals("flags=$bits", expected, RearNoticePolicy.lockscreen(
                flags[0], flags[1], flags[2], flags[3], flags[4]))
        }
    }

    @Test fun lockscreenIncludesOnlySelectedCurrentUserNotifications() {
        val allowed = setOf(normal.app)
        assertTrue(RearNoticePolicy.includeLocked(normal.app, allowed, true, false))
        assertTrue(RearNoticePolicy.includeLocked(normal.app, emptySet(), true, false))
        assertFalse(RearNoticePolicy.includeLocked(normal.app, allowed, false, false))
        assertFalse(RearNoticePolicy.includeLocked(normal.app, allowed, true, true))
        assertFalse(RearNoticePolicy.includeLocked("other.app", allowed, true, false))
        assertFalse(RearNoticePolicy.includeLocked("", emptySet(), true, false))
    }

    @Test fun reconnectIsSharedAcrossRequestsAndResetsAfterConnection() {
        val gate = NoticeReconnect()
        assertTrue(gate.request(0))
        assertFalse(gate.request(1))
        assertFalse(gate.request(4999))
        assertTrue(gate.request(5000))
        gate.connected()
        assertTrue(gate.request(5001))
        val refresh = NoticeReconnect(30_000L)
        assertTrue(refresh.request(0))
        assertFalse(refresh.request(29_999))
        assertTrue(refresh.request(30_000))
    }

    @Test fun sensitiveAndDedicatedNotificationsStayHiddenEvenForSelectedApps() {
        listOf(normal.copy(currentUser = false), normal.copy(dismissible = false), normal.copy(ongoing = true),
            normal.copy(summary = true), normal.copy(secret = true), normal.copy(suspended = true),
            normal.copy(dedicated = true)).forEach {
            assertFalse(it.shown(emptySet()))
            assertFalse(it.shown(setOf(normal.app)))
        }
    }

    @Test fun replyUsesOnlyPermittedChoices() {
        val options = listOf("A", "A", "", "B", "X".repeat(81))
        val presets = listOf("B", "C", "D", "E")
        assertEquals(listOf("A", "B"), RearNoticePolicy.replyOptions(options, false, presets))
        assertEquals(listOf("A", "B", "C", "D"), RearNoticePolicy.replyOptions(options, true, presets))
        assertTrue(RearNoticePolicy.canReply("A", false, options))
        assertFalse(RearNoticePolicy.canReply("C", false, options))
        assertFalse(RearNoticePolicy.canReply(" ", true, options))
        assertFalse(RearNoticePolicy.canReply("X".repeat(81), true, options))
    }

    @Test fun tokensFollowStableEntriesAcrossRankingChangesAndWorkOnce() {
        val keys = NoticeActions()
        val a = NoticeStamp("first", 1000, "example.chat")
        val b = NoticeStamp("second", 2000, "example.mail")
        val items = listOf(a, b)
        val (first, second) = keys.replace(items, items).rows
        assertNotEquals(first, second)
        assertEquals(listOf(second, first), keys.replace(items.reversed(), items).rows)
        assertEquals(b, keys.consume(second))
        assertNull(keys.consume(second))
        assertNotEquals(second, keys.replace(items, items).rows[1])
        assertNull(keys.consume(second))
        keys.clear()
        assertNull(keys.consume(first))
    }

    @Test fun repostsDismissalAndPagingInvalidateOldActions() {
        val keys = NoticeActions()
        val item = NoticeStamp("first", 1000, "example.chat")
        fun show(stamp: NoticeStamp) = keys.replace(listOf(stamp), listOf(stamp)).rows.single()
        val first = show(item)
        keys.invalidate(item.key)
        val again = show(item)
        assertNotEquals(first, again)
        show(item.copy(posted = 1001))
        assertNull(keys.consume(again))
        val latest = show(item)
        keys.replace(emptyList(), listOf(item))
        assertNull(keys.consume(latest))
    }

    @Test fun clearAllCoversEveryPageOnceAndSurvivesRankingChanges() {
        val keys = NoticeActions()
        val items = List(RearNoticePolicy.PAGE * 2 + 1) { NoticeStamp("item$it", it.toLong(), normal.app) }
        val first = keys.replace(items.take(RearNoticePolicy.PAGE), items)
        val last = keys.replace(items.takeLast(1), items.reversed())
        val id = requireNotNull(last.clearAll)
        assertEquals(first.clearAll, id)
        assertNull(keys.consume(id))
        assertTrue(keys.consumeBatch(last.rows.single(), items).isEmpty())
        assertEquals(items.map { it.key }, keys.consumeBatch(id, items))
        assertTrue(keys.consumeBatch(id, items).isEmpty())
        assertNull(keys.consume(last.rows.single()))
    }

    @Test fun clearAllRechecksTheFilterSourceAndPostTimeAndExcludesNewArrivals() {
        val keys = NoticeActions()
        val items = List(5) { NoticeStamp("item$it", 1000, normal.app) }
        val id = requireNotNull(keys.replace(items, items).clearAll)
        val active = listOf(items[0], items[1].copy(posted = 1001), items[2].copy(app = "other"),
            items[3], NoticeStamp("new", 1100, normal.app))
        keys.invalidate(items[3].key)
        assertEquals(listOf(items[0].key), keys.consumeBatch(id, active))
    }

    @Test fun replacingAnotherPageInvalidatesThePreviousClearButton() {
        val keys = NoticeActions()
        val items = List(RearNoticePolicy.PAGE + 1) { NoticeStamp("item$it", 1000, normal.app) }
        val page = items.take(RearNoticePolicy.PAGE)
        val old = keys.replace(page, items)
        val updated = page + items.last().copy(posted = 2000)
        val latest = keys.replace(page, updated)
        assertEquals(old.rows, latest.rows)
        assertNotEquals(old.clearAll, latest.clearAll)
        assertTrue(keys.consumeBatch(requireNotNull(old.clearAll), updated).isEmpty())
        assertEquals(updated.map { it.key }, keys.consumeBatch(requireNotNull(latest.clearAll), updated))
    }

    @Test fun clearAllSkipsAlreadyHandledRowsAndExpiresOnDisconnect() {
        val keys = NoticeActions()
        val items = listOf(NoticeStamp("a", 1000, normal.app), NoticeStamp("b", 1001, normal.app))
        assertNull(keys.replace(emptyList(), emptyList()).clearAll)
        val ids = keys.replace(items, items)
        assertEquals(items[0], keys.consume(ids.rows.first()))
        assertEquals(listOf("b"), keys.consumeBatch(requireNotNull(ids.clearAll), items))
        val next = requireNotNull(keys.replace(items, items).clearAll)
        keys.clear()
        assertTrue(keys.consumeBatch(next, items).isEmpty())
    }

    @Test fun clearingAfterAppSelectionChangesOnlyTouchesTheIntersection() {
        val keys = NoticeActions()
        val all = listOf(normal, normal.copy(app = "example.mail"), normal.copy(app = "example.calendar"),
            normal.copy(ongoing = true), normal.copy(secret = true), normal.copy(dedicated = true))
        fun visible(vararg apps: String) = all.mapIndexedNotNull { index, kind ->
            if (kind.shown(apps.toSet())) NoticeStamp("item$index", 1000, kind.app) else null
        }
        val listed = visible(normal.app, "example.mail")
        val id = requireNotNull(keys.replace(listed, listed).clearAll)
        assertEquals(listOf("item0"), keys.consumeBatch(id, visible(normal.app, "example.calendar")))
    }

    @Test fun lastPageIsRecomputedAfterDismiss() {
        assertEquals(0, RearNoticePolicy.pageStart(30, 0))
        assertEquals(0, RearNoticePolicy.pageStart(-1, 32))
        assertEquals(0, RearNoticePolicy.pageStart(16, 16))
        assertEquals(16, RearNoticePolicy.pageStart(16, 17))
        assertEquals(16, RearNoticePolicy.pageStart(Int.MAX_VALUE, 32))
        assertEquals(32, RearNoticePolicy.pageStart(47, 50))
    }

    @Test fun onlyRunningCountdownWithinOneWeekIsAccepted() {
        assertEquals(RingCountdown(1000, 6000), RearNoticePolicy.countdown(1000, 6000, 4000))
        assertNull(RearNoticePolicy.countdown(1000, 4000, 4000))
        assertNull(RearNoticePolicy.countdown(1000, 6000, 500))
        assertNull(RearNoticePolicy.countdown(1000, 604801001, 4000))
        assertNull(RearNoticePolicy.countdown(0, 6000, 4000))
    }

    @Test fun textIsBoundedAndStrippedOfNulls() {
        assertEquals("a b", RearNoticePolicy.plain(" a\u0000bc", 4))
        assertEquals("", RearNoticePolicy.plain(null, 12))
    }
}
