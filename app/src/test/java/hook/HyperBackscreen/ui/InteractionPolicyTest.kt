package hook.HyperBackscreen.ui

import androidx.compose.ui.unit.dp
import hook.HyperBackscreen.ui.components.Confirmation
import hook.HyperBackscreen.ui.components.previewHeight
import hook.HyperBackscreen.ui.function.widgetSourceLabel
import hook.HyperBackscreen.ui.search.SearchTarget
import hook.HyperBackscreen.ui.state.OrderedSettingsWrites
import hook.HyperBackscreen.ui.theme.effectiveSpecYear
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.yield
import org.junit.Assert.*
import org.junit.Test
import top.yukonga.miuix.kmp.theme.ThemeColorSpec
import top.yukonga.miuix.kmp.theme.ThemePaletteStyle

class InteractionPolicyTest {
    @Test fun confirmationIsConsumedBeforeCallingTheAction() {
        var count = 0
        val request = Confirmation(Unit)
        request.confirm {
            count++
            request.confirm { count++ }
        }
        request.confirm { count++ }
        assertEquals(1, count)
        assertFalse(request.active)
    }

    @Test fun cancelledRequestStaysInertWhenAnotherOpens() {
        val old = Confirmation("old")
        old.cancel()
        val next = Confirmation("next")
        val actions = mutableListOf<String>()
        old.confirm { actions.add(it) }
        assertEquals(0, actions.size)
        next.confirm { actions.add(it) }
        assertEquals(listOf("next"), actions)
    }

    @Test fun queuedWritesMergeReadbackAndPersistLatestPerField() = runBlocking {
        val queue = OrderedSettingsWrites<Map<String, String>>(this)
        val stored = mutableMapOf<String, String>()
        val commits = mutableListOf<String>()
        val resume = CompletableDeferred<Unit>()
        fun edit(key: String, value: String) {
            queue.submit(key, { this + (key to value) }) {
                resume.await()
                stored[key] = value
                commits.add(value)
            }
        }
        edit("music", "on")
        yield()
        edit("lyric", "first")
        edit("music", "off")
        edit("lyric", "last")
        val expected = mapOf("music" to "off", "lyric" to "last")
        assertEquals(expected, queue.project(mapOf("music" to "on")))
        assertTrue(stored.isEmpty())
        resume.complete(Unit)
        yield()
        assertEquals(listOf("on", "off", "last"), commits)
        assertEquals(expected, stored)
        assertTrue(queue.project(emptyMap()).isEmpty())
    }

    @Test fun startupWaitsForEachPrecedingPrompt() {
        assertEquals(StartupPrompt.WAIT, startupPrompt(false, false, true, true))
        assertEquals(StartupPrompt.WARNING, startupPrompt(true, true, true, true))
        assertEquals(StartupPrompt.WAIT, startupPrompt(true, false, false, false))
        assertEquals(StartupPrompt.UPDATE, startupPrompt(true, false, true, true))
        assertEquals(StartupPrompt.NOTICES, startupPrompt(true, false, true, false))
    }

    @Test fun shortWindowsScrollThePreviewAndTallWindowsReserveHalfForTheList() {
        assertNull(previewHeight(360.dp))
        assertNull(previewHeight(0.dp))
        assertEquals(200.dp, previewHeight(400.dp))
        assertEquals(350.dp, previewHeight(700.dp))
    }

    @Test fun searchResolvesHiddenChildrenBeforeNavigation() {
        SearchTarget.entries.forEach { target ->
            assertEquals(target.anchored, target.groupKey != null)
            assertEquals(target.fallback ?: target, target.visibleTarget(false, false, false))
            assertEquals(target, target.visibleTarget(true, true, true))
        }
        assertEquals(SearchTarget.REAR_LYRIC, SearchTarget.LYRIC_IN_AOD.visibleTarget(true, false, true))
        assertEquals(SearchTarget.MUSIC_CARD, SearchTarget.MUSIC_CARD_COLOR.visibleTarget(false, true, true))
        assertEquals(SearchTarget.MONET, SearchTarget.KEY_COLOR.visibleTarget(true, true, false))
    }

    @Test fun fixedPalettesKeepTheSavedChoice() {
        val styles = listOf(ThemePaletteStyle.TonalSpot, ThemePaletteStyle.Rainbow,
            ThemePaletteStyle.Cmf, ThemePaletteStyle.TonalSpot)
        assertEquals(listOf(2025, 2021, 2026, 2025), styles.map { it.effectiveSpecYear(ThemeColorSpec.Spec2025) })
    }

    @Test fun matchingWidgetLabelsIncludeTheirPackage() {
        assertNotEquals(widgetSourceLabel("Clock", "a", true), widgetSourceLabel("Clock", "b", true))
        assertEquals("Clock", widgetSourceLabel("Clock", "a", false))
    }
}
