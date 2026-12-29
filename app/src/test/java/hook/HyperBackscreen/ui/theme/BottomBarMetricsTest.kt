package hook.HyperBackscreen.ui.theme

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.union
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import org.junit.Assert.assertEquals
import org.junit.Test

class BottomBarMetricsTest {
    private val density = Density(2f)

    @Test
    fun snackbarFollowsTheMeasuredBarIncludingItsBottomSpace() {
        val gestures = WindowInsets(bottom = 32)
        val buttons = WindowInsets(bottom = 96)
        assertEquals(144, BottomBarMetrics.snackbarInsets(true, 144, gestures).getBottom(density))
        assertEquals(192, BottomBarMetrics.snackbarInsets(true, 192, buttons).getBottom(density))
        assertEquals(132, BottomBarMetrics.snackbarInsets(true, 132, WindowInsets()).getBottom(density))
    }

    @Test
    fun keyboardCoversTheBarAndPreservesSideInsets() {
        val system = WindowInsets(right = 60, bottom = 32).union(WindowInsets(bottom = 640))
        val insets = BottomBarMetrics.snackbarInsets(true, 144, system)
        assertEquals(640, insets.getBottom(density))
        assertEquals(60, insets.getRight(density, LayoutDirection.Ltr))
    }

    @Test
    fun detailPageIgnoresRetainedMainBarHeight() {
        val system = WindowInsets(bottom = 32)
        assertEquals(32, BottomBarMetrics.snackbarInsets(false, 144, system).getBottom(density))
    }

    @Test
    fun systemInsetAppliesWhileBarMeasurementIsPending() {
        val system = WindowInsets(bottom = 96)
        assertEquals(96, BottomBarMetrics.snackbarInsets(true, 0, system).getBottom(density))
        assertEquals(96, BottomBarMetrics.snackbarInsets(true, 64, system).getBottom(density))
    }
}
