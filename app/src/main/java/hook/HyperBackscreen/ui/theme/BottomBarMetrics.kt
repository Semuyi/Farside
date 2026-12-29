package hook.HyperBackscreen.ui.theme

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.union
import androidx.compose.ui.unit.dp

internal object BottomBarMetrics {
    /** miuix Glass 底栏的胶囊高度（GlassNavigationBarDefaults.Height）。 */
    val GlassBarHeight = 54.dp

    /** 悬浮底栏底边到导航栏 inset 顶部的距离。 */
    val FloatingGap = 4.dp

    /** Snackbar 与其下方元素（底栏或导航栏）的距离。 */
    val SnackbarGap = 12.dp

    /** 底栏、系统导航区和输入法都从屏幕底边计量，取三者的最大高度。 */
    fun snackbarInsets(onMainPage: Boolean, barHeightPx: Int, systemInsets: WindowInsets): WindowInsets =
        if (onMainPage && barHeightPx > 0) systemInsets.union(WindowInsets(bottom = barHeightPx)) else systemInsets
}
