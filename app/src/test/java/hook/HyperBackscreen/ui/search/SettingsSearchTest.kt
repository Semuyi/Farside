package hook.HyperBackscreen.ui.search

import hook.HyperBackscreen.ui.navigation.HomeRoute
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsSearchTest {
    private fun doc(key: String, title: String, summary: String? = null, vararg path: String) =
        SearchDocument(key, title, summary, path.toList())

    private val documents = listOf(
        doc("lyric_aod", "息屏时也显示歌词", "耗电略高", "功能", "背屏内容"),
        doc("lyric", "背屏实时歌词", null, "功能", "背屏内容"),
        doc("size", "歌词字号", null, "功能", "背屏内容", "歌词显示"),
        doc("blur", "Top bar blur", "Frosted glass", "Settings", "Theme"),
        doc("timing", "背屏息屏时间", null, "功能"),
    )

    private fun keys(query: String) = SettingsSearchMatcher.search(documents, query).map { it.key }

    @Test fun blankQueryFindsNothing() {
        assertEquals(emptyList<String>(), keys(""))
        assertEquals(emptyList<String>(), keys("   "))
    }

    @Test fun stickyNotesMatchTheSystemNameAndCommonSearchTerms() {
        val target = SearchTarget.REMOVE_STICKY_NOTE_LIMIT
        assertEquals(listOf(HomeRoute.RearContent), target.path)
        val notes = SearchDocument(target, "移除便利贴数量限制", null, listOf("背屏内容"), target.aliases)
        for (query in listOf("便利贴", "背屏便签", "便笺 数量", "背屏便利贴", "Sticky Notes")) {
            assertEquals(listOf(notes), SettingsSearchMatcher.search(listOf(notes), query))
        }
    }

    @Test fun titlePrefixRanksFirstThenTitleThenSummaryOrPath() {
        // 「歌词字号」以「歌词」开头排第一；另外两条标题包含「歌词」，按索引顺序。
        assertEquals(listOf("size", "lyric_aod", "lyric"), keys("歌词"))
        // 只在路径里出现的排在标题命中之后。
        assertEquals(listOf("size"), keys("歌词显示"))
        assertEquals(listOf("lyric_aod"), keys("耗电"))
    }

    @Test fun rearSettingsAreReachableFromCommonTerms() {
        val docs = mapOf(SearchTarget.CALL_BUTTONS to "修复背屏通话按键",
            SearchTarget.NOTIFICATIONS to "背屏通知中心", SearchTarget.BATTERY_RING to "背屏信息环")
            .map { (target, name) -> SearchDocument(target, name, null, listOf("功能"), target.aliases) }
        for ((query, target) in mapOf(
            "来电" to SearchTarget.CALL_BUTTONS, "免提" to SearchTarget.CALL_BUTTONS,
            "通知使用权" to SearchTarget.NOTIFICATIONS, "快捷回复" to SearchTarget.NOTIFICATIONS,
            "电量环" to SearchTarget.BATTERY_RING, "双镜头" to SearchTarget.BATTERY_RING,
            "USB 功率" to SearchTarget.BATTERY_RING, "当日步数" to SearchTarget.BATTERY_RING,
        )) assertEquals(query, listOf(target), SettingsSearchMatcher.search(docs, query).map { it.key })
    }

    @Test fun everyWordMustMatchAndCaseIsIgnored() {
        assertEquals(listOf("blur"), keys("BLUR theme"))
        assertEquals(listOf("blur"), keys("glass"))
        assertEquals(emptyList<String>(), keys("blur 歌词"))
        assertEquals(listOf("lyric_aod", "lyric"), keys("背屏内容 歌词").filter { it != "size" })
    }

    @Test fun everyPageOnAPathHasATitleAndFallbacksStayOnTheirPage() {
        SearchTarget.entries.forEach { target ->
            target.path.forEach { route ->
                assertNotNull("$target: $route has no page title", SearchTarget.pageTitleRes(route))
            }
            assertTrue("$target: path must not revisit Main", HomeRoute.Main !in target.path)
            target.fallback?.let { fallback ->
                assertEquals("$target fallback page", target.page, fallback.page)
                assertTrue("$target fallback must be anchored", fallback.anchored)
                assertEquals("$target fallback must not chain", null, fallback.fallback)
            }
        }
    }

    @Test fun pageEntriesOpenTheirOwnPage() {
        // 整页入口的标题就是那一页的标题，路径最后一页就是它自己。
        SearchTarget.entries.filter { !it.anchored }.forEach { target ->
            assertEquals("$target", SearchTarget.pageTitleRes(target.page), target.titleRes)
        }
    }
}
