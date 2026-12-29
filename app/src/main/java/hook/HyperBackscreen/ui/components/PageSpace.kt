package hook.HyperBackscreen.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import hook.HyperBackscreen.ui.navigation.HomeNavigationPolicy
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal val pageInsets: WindowInsets
    @Composable get() = WindowInsets.systemBars.union(WindowInsets.captionBar).union(WindowInsets.displayCutout)

@Composable
internal fun pageBottom(barHeightPx: Int = 0): Dp = with(LocalDensity.current) {
    HomeNavigationPolicy.bottomInsetPx(
        pageInsets.getBottom(this), WindowInsets.ime.getBottom(this), barHeightPx
    ).toDp()
}

internal fun previewHeight(available: Dp): Dp? =
    if (available < 400.dp) null else available / 2
