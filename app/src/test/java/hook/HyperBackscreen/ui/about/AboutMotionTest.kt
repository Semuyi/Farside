package hook.HyperBackscreen.ui.about

import hook.HyperBackscreen.ui.about.AboutMotion.Part
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AboutMotionTest {
    @Test
    fun progressUsesMeasuredSpacerHeight() {
        assertEquals(0f, AboutMotion.progress(0, 80, 0), 0f)
        assertEquals(0.5f, AboutMotion.progress(0, 80, 160), 0f)
        assertEquals(0.25f, AboutMotion.progress(0, 80, 320), 0f)
    }

    @Test
    fun progressStaysInRangeWhenScrollingPastSpacer() {
        assertEquals(0f, AboutMotion.progress(0, -10, 200), 0f)
        assertEquals(1f, AboutMotion.progress(0, 220, 200), 0f)
        assertEquals(1f, AboutMotion.progress(1, 0, 0), 0f)
    }

    @Test
    fun versionNameAndLogoFadeInSequence() {
        val boundaries = listOf(0.05f, 0.20f, 0.35f, 0.50f)
        Part.entries.forEachIndexed { index, part ->
            val start = boundaries[index]
            val end = boundaries[index + 1]
            assertEquals(0f, part.fraction(0f), 0f)
            assertEquals(0f, part.fraction(start), 0f)
            assertEquals(0.5f, part.fraction((start + end) / 2f), 0.00001f)
            assertEquals(1f, part.fraction(end), 0f)
            assertEquals(1f, part.fraction(1f), 0f)
        }
    }

    @Test
    fun titleAppearsAsLogoFinishesFading() {
        val threshold = AboutMotion.TITLE_START
        assertEquals(AboutMotion.progress(0, 90, 200), threshold, 0f)
        assertEquals(1f, Part.NAME.fraction(threshold), 0f)
        assertTrue(Part.LOGO.fraction(threshold) in 0.66f..0.67f)
    }
}
