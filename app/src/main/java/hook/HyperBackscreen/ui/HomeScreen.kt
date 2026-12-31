package hook.HyperBackscreen.ui

import hook.HyperBackscreen.ui.navigation.CardStackNavTransition
import hook.HyperBackscreen.ui.navigation.HomeNavigationPolicy
import hook.HyperBackscreen.ui.navigation.HomeRoute
import hook.HyperBackscreen.ui.components.AppDialog
import hook.HyperBackscreen.ui.components.LocalScopeRestarter
import hook.HyperBackscreen.ui.components.Confirmation
import hook.HyperBackscreen.ui.components.RestartScope
import hook.HyperBackscreen.ui.components.LocalPageBackdrop
import hook.HyperBackscreen.ui.config.ThemePage
import hook.HyperBackscreen.ui.theme.LocalThemeState
import hook.HyperBackscreen.ui.theme.currentTopBarBlur
import hook.HyperBackscreen.ui.components.ModalBackground
import hook.HyperBackscreen.ui.components.LocalModalBackground
import hook.HyperBackscreen.ui.components.pageBottom
import hook.HyperBackscreen.ui.components.pageInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.ui.platform.LocalConfiguration
import androidx.activity.compose.LocalActivity
import androidx.compose.ui.unit.Dp
import top.yukonga.miuix.kmp.nav.transition.NavSwipeDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import hook.HyperBackscreen.ui.state.HomeController
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import hook.HyperBackscreen.ui.components.pageOverscroll
import hook.HyperBackscreen.ui.components.rememberSurfaceShape
import hook.HyperBackscreen.ui.theme.BottomBarMetrics
import hook.HyperBackscreen.ui.theme.BottomBarStyle
import hook.HyperBackscreen.ui.components.DialogButtonRow
import hook.HyperBackscreen.ui.components.DetailPageScaffold
import hook.HyperBackscreen.ui.components.AppGlassTopAppBar
import hook.HyperBackscreen.ui.components.TopBarIconButton
import hook.HyperBackscreen.ui.components.rememberPageScrollBehavior
import hook.HyperBackscreen.ui.components.rememberContentScrolled
import hook.HyperBackscreen.ui.theme.HomeUiTokens
import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.focusGroup
import androidx.compose.ui.focus.focusProperties
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults.flingBehavior
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import hook.HyperBackscreen.common.NativeRearFeatures
import hook.HyperBackscreen.common.RearCallButtons
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import hook.HyperBackscreen.R
import hook.HyperBackscreen.common.Constants
import hook.HyperBackscreen.ui.about.AboutPage
import hook.HyperBackscreen.ui.about.AppUpdatePage
import hook.HyperBackscreen.ui.about.DonatePage
import hook.HyperBackscreen.ui.about.LicensePage
import hook.HyperBackscreen.ui.about.VersionHistoryPage
import hook.HyperBackscreen.batteryring.BatteryRingGeometry
import hook.HyperBackscreen.ui.battery.BatteryColorPage
import hook.HyperBackscreen.ui.components.FloatingBottomBar
import hook.HyperBackscreen.ui.components.FunctionCountBadge
import hook.HyperBackscreen.ui.components.LocalUiFeedback
import top.yukonga.miuix.kmp.basic.SnackbarHost
import hook.HyperBackscreen.ui.animation.crossAxisPagerGestures
import hook.HyperBackscreen.ui.animation.CrossAxisPagerNestedScrollConnection
import hook.HyperBackscreen.ui.animation.springToPage
import top.yukonga.miuix.kmp.basic.NavigationItem
import top.yukonga.miuix.kmp.basic.NavigationBarDefaults
import hook.HyperBackscreen.ui.config.AppPickerPage
import hook.HyperBackscreen.ui.recorder.RearScreenRecordPage
import hook.HyperBackscreen.ui.config.ConfigPage
import hook.HyperBackscreen.ui.function.FunctionPage
import hook.HyperBackscreen.ui.function.RearContentPage
import hook.HyperBackscreen.ui.function.RearLyricDisplayPage
import hook.HyperBackscreen.lyric.LyricAppSettings
import hook.HyperBackscreen.common.PackageListCodec
import hook.HyperBackscreen.ui.function.RearDesktopPage
import hook.HyperBackscreen.ui.function.RearWallpaperPage
import hook.HyperBackscreen.ui.function.RearWidgetPickerPage
import hook.HyperBackscreen.ui.function.RearScreenTimingPage
import hook.HyperBackscreen.ui.home.HomePage
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.FloatingNavigationBar
import top.yukonga.miuix.kmp.basic.FloatingNavigationBarItem
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.glass.glassSearchBarTransition
import top.yukonga.miuix.kmp.glass.rememberGlassSearchBarAlpha
import hook.HyperBackscreen.ui.search.LocalPageRoute
import hook.HyperBackscreen.ui.search.LocalSearchFocus
import hook.HyperBackscreen.ui.search.SearchFocus
import hook.HyperBackscreen.ui.search.SearchTarget
import hook.HyperBackscreen.ui.search.SettingsSearchEntry
import hook.HyperBackscreen.ui.search.SettingsSearchOverlay
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.HomeFill
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.icon.symbol.Refresh
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.icon.symbol.Tune
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import top.yukonga.miuix.kmp.symbol.toImageVector
import top.yukonga.miuix.kmp.nav.core.NavDisplay
import top.yukonga.miuix.kmp.nav.core.NavDisplayEffects
import top.yukonga.miuix.kmp.nav.core.rememberNavBackStack
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.LayoutDirection
import top.yukonga.miuix.kmp.nav.core.rememberNavSystemCornerRadius
import top.yukonga.miuix.kmp.preference.CheckboxLocation
import top.yukonga.miuix.kmp.preference.CheckboxPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PagerNavigationSpringSpec
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

private data class NavigationTabItem(
    val tab: HomeNavigationPolicy.Tab,
    val labelRes: Int,
    val icon: ImageVector
)

private val navItems = HomeNavigationPolicy.mainTabs().map { tab ->
    when (tab) {
        HomeNavigationPolicy.Tab.HOME ->
            NavigationTabItem(tab, R.string.nav_home, MiuixIcons.Symbol.HomeFill.toImageVector())
        HomeNavigationPolicy.Tab.FUNCTION ->
            NavigationTabItem(tab, R.string.nav_function, MiuixIcons.Symbol.Tune.toImageVector())
        HomeNavigationPolicy.Tab.ABOUT ->
            NavigationTabItem(tab, R.string.nav_about, MiuixIcons.Symbol.Info.toImageVector())
    }
}

private class TabPageRequest(val index: Int)

private val restartScopeItems = RestartScope.entries

/** 主界面与全部二级页的导航；设置项的状态与操作都来自 [controller]。 */
@Composable
internal fun HomeScreen(
    controller: HomeController,
    onRestorePreferences: () -> Unit,
) {
    val settings = controller.settings
    val app = controller.app
    // 系统已原生支持 18 Pro 系列背屏功能时，解锁开关置灰且不计入开启数。
    val native18ProFeatures by produceState(initialValue = false) {
        value = withContext(Dispatchers.IO) { NativeRearFeatures.isNative() }
    }
    val appContext = androidx.compose.ui.platform.LocalContext.current.applicationContext
    val callFixAvailable by produceState(false, appContext) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val info = appContext.packageManager.getPackageInfo(
                    hook.HyperBackscreen.common.Constants.TARGET_PACKAGE,
                    android.content.pm.PackageManager.PackageInfoFlags.of(0))
                RearCallButtons.affected(info.longVersionCode)
            }.getOrDefault(false)
        }
    }
    val enabledFunctionCount = remember(settings, native18ProFeatures, callFixAvailable) {
        settings.enabledFunctionCount(
            batteryRingSupported = BatteryRingGeometry.isCalibratedDevice(Build.DEVICE),
            native18ProFeatures = native18ProFeatures,
            callFixAvailable = callFixAvailable,
        )
    }
    var selected by rememberSaveable { mutableStateOf(HomeNavigationPolicy.Tab.HOME) }
    val backStack = rememberNavBackStack<HomeRoute>(HomeRoute.Main)
    val homeListState = rememberLazyListState()
    val functionListState = rememberLazyListState()
    val aboutListState = rememberLazyListState()
    var bottomBarHeightPx by remember { mutableIntStateOf(0) }
    val focusManager = LocalFocusManager.current

    // 音乐白名单页出栈（返回键 / 手势 / 页内返回都算）时通知上层：选择期间不逐项重启背屏中心，
    // 离开页面后统一重启一次。
    val musicPickerOpen = HomeRoute.MusicWhitelistAppPicker in backStack
    LaunchedEffect(musicPickerOpen, controller) {
        if (!musicPickerOpen) controller.onMusicWidgetWhitelistPickerClosed()
    }
    // Covered entries can remain composed in miuix-nav 0.9.4; release their input focus.
    LaunchedEffect(backStack.lastOrNull()) {
        focusManager.clearFocus()
    }
    // 系统返回手势 / 返回键：始终作用于栈顶。
    val navigateBack: () -> Unit = {
        if (backStack.size > 1) backStack.removeLastOrNull()
    }
    // 页面内的返回按钮：转场期间不拦输入，正在退场的页面仍能响应点击。
    // 只有调用方页面还在栈顶时才出栈，避免快速连点两次把上一层也一起退掉。
    fun navigateBackFrom(page: HomeRoute) {
        if (backStack.size > 1 && backStack.lastOrNull() == page) backStack.removeLastOrNull()
    }
    // 入栈只认调用方页面：只有 [from] 仍在栈顶时才进入 [route]。滑入转场期间
    // 再点露出来的下层页面不会叠出 Main → A → B 这样的栈，也拦掉了同名重复入栈。
    fun openDetail(from: HomeRoute, route: HomeRoute) {
        if (backStack.lastOrNull() == from && from != route) backStack.add(route)
    }
    // 功能页搜索的结果：从主界面依次进入所在的页面，再由页面里的锚点定位到那一行。
    val searchFocus = remember { SearchFocus() }
    val theme = LocalThemeState.current
    LaunchedEffect(backStack.lastOrNull()) {
        searchFocus.request?.let { if (it.target.page != backStack.lastOrNull()) searchFocus.clear(it) }
    }
    fun openSearchResult(target: SearchTarget) {
        if (backStack.lastOrNull() != HomeRoute.Main) return
        backStack.addAll(target.path)
        val media = controller.settings.rearMedia
        searchFocus.focus(target.visibleTarget(media.rearMusicCard, media.rearLyric, theme?.monet == true))
    }

    val feedback = LocalUiFeedback.current
    // 官方 example/AppContent.kt 的配法：把设备真实屏幕圆角（这台机器 44dp）喂给
    // cornerClipRadius，二级页滑入时四角跟着屏幕圆角裁成一张卡片；压暗保持官方默认 0.5。
    LocalConfiguration.current
    val multiWindow = LocalActivity.current?.isInMultiWindowMode == true
    val navCornerRadius = if (multiWindow) 0.dp else rememberNavSystemCornerRadius()
    val navBackdropColor = MiuixTheme.colorScheme.surface
    val navEffects = remember(navCornerRadius, navBackdropColor) {
        NavDisplayEffects(
            // 不吞输入：松手弹簧放缓之后，blockInputDuringTransition 会让
            // 「刚返回就点」的第一下落在还没 settle 的层上被丢弃（用户实测要点两次）。
            // 连点与转场期间的误触由 openDetail / navigateBackFrom 的「调用方必须在栈顶」守卫拦住。
            blockInputDuringTransition = false,
            cornerClipRadius = navCornerRadius,
            backdropColor = navBackdropColor
        )
    }
    // 全屏横滑返回（移植自 KernelSU 的「横移返回手势」）：要在 NavDisplay 的构建 lambda 外读，
    // NavDisplay 只在构建 lambda 变化时重建 entry，值得由 lambda 捕获才会跟着开关更新。
    val swipeBackDirection = when {
        LocalThemeState.current?.swipeBack != true -> null
        LocalLayoutDirection.current == LayoutDirection.Rtl -> NavSwipeDirection.RightToLeft
        else -> NavSwipeDirection.LeftToRight
    }
    // 二级页右上角的重启菜单走同一个入口，和主界面「重启作用域」弹窗执行同一套逻辑。
    val scopeRestarter = remember(controller) { { packages: List<String> -> controller.restartScopes(packages) } }
    Box(Modifier.fillMaxSize()) {
    CompositionLocalProvider(
        LocalSearchFocus provides searchFocus,
        LocalScopeRestarter provides scopeRestarter,
    ) {
    NavDisplay(
        backStack = backStack,
        modifier = Modifier.fillMaxSize(),
        onBack = navigateBack,
        transition = CardStackNavTransition,
        effects = navEffects
    ) {
        entry<HomeRoute>(swipeDismiss = swipeBackDirection) { page ->
            // A covered entry stays alive for back navigation, but must not expose hidden controls.
            Box(
                modifier = Modifier.fillMaxSize().then(
                    if (page != backStack.lastOrNull()) Modifier.clearAndSetSemantics {}
                        .focusProperties { onEnter = { cancelFocusChange() } }.focusGroup() else Modifier
                )
            ) {
                CompositionLocalProvider(LocalPageRoute provides page) {
                when (page) {
                    HomeRoute.Settings -> SettingsPage(
                        controller = controller,
                        onThemeClick = { openDetail(page, HomeRoute.Theme) },
                        onRestorePreferences = onRestorePreferences,
                        onBack = { navigateBackFrom(page) }
                    )
                    HomeRoute.Theme -> ThemePage(
                        bottomBarStyle = app.bottomBarStyle,
                        bottomBarBlur = app.bottomBarBlur,
                        showFunctionCount = app.showFunctionCount,
                        onBottomBarStyleChange = controller::setBottomBarStyle,
                        onBottomBarBlurChange = controller::setBottomBarBlur,
                        onShowFunctionCountChange = controller::setShowFunctionCount,
                        onBack = { navigateBackFrom(page) }
                    )
                    HomeRoute.License -> LicensePage(onBack = { navigateBackFrom(page) })
                    HomeRoute.Donate -> DonatePage(onBack = { navigateBackFrom(page) })
                    HomeRoute.AppPicker -> AppPickerPage(
                        selectedPackages = settings.doubleTapWakeDisabledPackages,
                        onSelectedPackagesChange = controller::setDoubleTapWakeDisabledPackages,
                        onBack = { navigateBackFrom(page) },
                        titleRes = R.string.config_disable_double_tap_wake_title
                    )
                    HomeRoute.BatteryColor -> BatteryColorPage(
                        enableBatteryRing = settings.enableBatteryRing,
                        onEnableBatteryRingChange = controller::setEnableBatteryRing,
                        ringColors = settings.batteryRingColors,
                        percentColors = settings.batteryPercentColors,
                        percentPosition = settings.batteryPercentPosition,
                        layout = settings.batteryLayout,
                        onColorChange = controller::setBatteryColor,
                        onPercentPositionChange = controller::setBatteryPercentPosition,
                        onLayoutCommit = { position, changes ->
                            if (backStack.lastOrNull() == page) controller.setBatteryLayout(position, changes)
                        },
                        onBack = { navigateBackFrom(page) }
                    )
                    HomeRoute.RearDoubleTap, HomeRoute.RearScreenTiming -> RearScreenTimingPage(
                        rearScreenOffTimeout = settings.rearScreenOffTimeout,
                        rearScreenSchedule = settings.rearScreenSchedule,
                        keepRearScreenOnInGame = settings.keepRearScreenOnInGame,
                        lowBatterySaver = settings.lowBatterySaver,
                        lowBatterySaverThreshold = settings.lowBatterySaverThreshold,
                        wakePackages = settings.doubleTapWakeDisabledPackages,
                        sleepPackages = settings.doubleTapSleepDisabledPackages,
                        onRearScreenOffTimeoutChange = controller::setRearScreenOffTimeout,
                        onRearScreenScheduleChange = controller::setRearScreenSchedule,
                        onKeepRearScreenOnInGameChange = controller::setKeepRearScreenOnInGame,
                        onLowBatterySaverChange = controller::setLowBatterySaver,
                        onLowBatterySaverThresholdChange = controller::setLowBatterySaverThreshold,
                        onWakeAppsClick = { openDetail(page, HomeRoute.AppPicker) },
                        onSleepAppsClick = { openDetail(page, HomeRoute.DoubleTapSleepAppPicker) },
                        onBack = { navigateBackFrom(page) }
                    )
                    HomeRoute.RearWallpaper -> RearWallpaperPage(
                        disableLongPress = settings.disableLongPress,
                        onDisableLongPressChange = controller::setDisableLongPress,
                        removeWallpaperLimit = settings.removeWallpaperLimit,
                        onRemoveWallpaperLimitChange = controller::setRemoveWallpaperLimit,
                        fixRearScreenApply = settings.fixRearScreenApply,
                        onFixRearScreenApplyChange = controller::setFixRearScreenApply,
                        rearMedia = settings.rearMedia,
                        onRearMediaChange = controller::setRearMedia,
                        autoWallpaperInterval = settings.autoWallpaperInterval,
                        autoWallpaperOrder = settings.autoWallpaperOrder,
                        onAutoWallpaperIntervalChange = controller::setAutoWallpaperInterval,
                        onAutoWallpaperOrderChange = controller::setAutoWallpaperOrder,
                        onBack = { navigateBackFrom(page) }
                    )
                    HomeRoute.AppUpdate -> AppUpdatePage(
                        checkUpdates = app.checkUpdates,
                        onCheckUpdatesChange = controller::setCheckUpdates,
                        onVersionHistoryClick = { openDetail(page, HomeRoute.VersionHistory) },
                        onBack = { navigateBackFrom(page) }
                    )
                    HomeRoute.VersionHistory -> VersionHistoryPage(onBack = { navigateBackFrom(page) })
                    HomeRoute.DoubleTapSleepAppPicker -> AppPickerPage(
                        selectedPackages = settings.doubleTapSleepDisabledPackages,
                        onSelectedPackagesChange = controller::setDoubleTapSleepDisabledPackages,
                        onBack = { navigateBackFrom(page) },
                        titleRes = R.string.double_tap_sleep_title
                    )
                    HomeRoute.MusicWhitelistAppPicker -> AppPickerPage(
                        selectedPackages = settings.musicWidgetWhitelistPackages,
                        onSelectedPackagesChange = controller::setMusicWidgetWhitelistPackages,
                        onBack = { navigateBackFrom(page) },
                        titleRes = R.string.music_widget_whitelist_title
                    )
                    HomeRoute.RearNotificationAppPicker -> AppPickerPage(
                        selectedPackages = settings.rearNotificationApps,
                        onSelectedPackagesChange = controller::setRearNotificationApps,
                        onBack = { navigateBackFrom(page) },
                        titleRes = R.string.rear_notice_apps,
                    )
                    HomeRoute.AutoCastAppPicker -> AppPickerPage(
                        selectedPackages = settings.autoCastPackages,
                        onSelectedPackagesChange = controller::setAutoCastPackages,
                        onBack = { navigateBackFrom(page) },
                        titleRes = R.string.auto_cast_packages_title
                    )
                    HomeRoute.RearLyricDisplay -> RearLyricDisplayPage(
                        lyricApps = settings.lyricApps,
                        lyricStyle = settings.lyricStyle,
                        globalSource = settings.rearMedia.rearLyricSource,
                        saveStyle = controller::editLyricStyle,
                        saveApp = controller::editLyricApp,
                        onChooseApps = { openDetail(page, HomeRoute.RearLyricAppPicker) },
                        onBack = { navigateBackFrom(page) }
                    )
                    HomeRoute.RearLyricAppPicker -> AppPickerPage(
                        selectedPackages = remember(settings.lyricApps) {
                            PackageListCodec.encode(LinkedHashSet(LyricAppSettings.decode(settings.lyricApps).keys))
                        },
                        onSelectedPackagesChange = controller::setLyricPackages,
                        onBack = { navigateBackFrom(page) },
                        titleRes = R.string.rear_lyric_apps_choose
                    )
                    HomeRoute.RearMusic, HomeRoute.RearWidgets, HomeRoute.RearLiveUpdate,
                    HomeRoute.RearContent -> RearContentPage(
                        removeAppCardLimit = settings.removeAppCardLimit,
                        onRemoveAppCardLimitChange = controller::setRemoveAppCardLimit,
                        removeStickyNoteLimit = settings.removeStickyNoteLimit,
                        onRemoveStickyNoteLimitChange = controller::setRemoveStickyNoteLimit,
                        callFixAvailable = callFixAvailable,
                        fixRearCallButtons = settings.fixRearCallButtons,
                        onFixRearCallButtonsChange = controller::setFixRearCallButtons,
                        rearNotifications = settings.rearNotifications,
                        onRearNotificationsChange = controller::setRearNotifications,
                        notificationApps = settings.rearNotificationApps,
                        onChooseNotificationApps = { openDetail(page, HomeRoute.RearNotificationAppPicker) },
                        disableRearScreenCover = settings.disableRearScreenCover,
                        onDisableRearScreenCoverChange = controller::setDisableRearScreenCover,
                        faceEnrollmentCompat = settings.faceEnrollmentCompat,
                        native18ProFeatures = native18ProFeatures,
                        onFaceEnrollmentCompatChange = controller::setFaceEnrollmentCompat,
                        onAddWidget = { openDetail(page, HomeRoute.RearWidgetPicker) },
                        musicWidgetWhitelistPackages = settings.musicWidgetWhitelistPackages,
                        rearMedia = settings.rearMedia,
                        onRearMediaChange = controller::setRearMedia,
                        onRearLyricSourceChange = controller::setRearLyricSource,
                        onMusicCardColorChange = controller::setMusicCardColor,
                        onWhitelistClick = { openDetail(page, HomeRoute.MusicWhitelistAppPicker) },
                        onLyricDisplayClick = { openDetail(page, HomeRoute.RearLyricDisplay) },
                        onBack = { navigateBackFrom(page) }
                    )
                    HomeRoute.RearScreenRecord -> RearScreenRecordPage(onBack = { navigateBackFrom(page) })
                    HomeRoute.RearWidgetPicker -> RearWidgetPickerPage(onBack = { navigateBackFrom(page) })
                    HomeRoute.RearCast, HomeRoute.RearDesktop -> RearDesktopPage(
                        autoCastEnabled = settings.autoCastEnabled,
                        autoCastOnlyCharging = settings.autoCastOnlyCharging,
                        autoCastPackages = settings.autoCastPackages,
                        onAutoCastEnabledChange = controller::setAutoCastEnabled,
                        onAutoCastOnlyChargingChange = controller::setAutoCastOnlyCharging,
                        onAutoCastPackagesClick = { openDetail(page, HomeRoute.AutoCastAppPicker) },
                        onBack = { navigateBackFrom(page) }
                    )
                    HomeRoute.Main -> MainContent(
                        controller = controller,
                        native18ProFeatures = native18ProFeatures,
                        enabledFunctionCount = enabledFunctionCount,
                        onOpen = { openDetail(page, it) },
                        selected = selected,
                        homeListState = homeListState,
                        functionListState = functionListState,
                        aboutListState = aboutListState,
                        bottomPadding = pageBottom(bottomBarHeightPx) + 24.dp,
                        onBottomBarHeightChange = { bottomBarHeightPx = it },
                        onSelectedChange = { selected = it },
                        onSearchResult = ::openSearchResult,
                    )
                }
                }
            }
        }
    }
    }
        if (feedback != null) {
            val snackbarInsets = BottomBarMetrics.snackbarInsets(
                onMainPage = backStack.lastOrNull() == HomeRoute.Main,
                barHeightPx = bottomBarHeightPx,
                systemInsets = pageInsets.union(WindowInsets.ime).only(WindowInsetsSides.Bottom + WindowInsetsSides.Horizontal),
            )
            SnackbarHost(
                state = feedback.host,
                modifier = Modifier.align(Alignment.BottomCenter)
                    .windowInsetsPadding(snackbarInsets)
                    .padding(bottom = BottomBarMetrics.SnackbarGap)
            )
        }
    }

}

@Composable
private fun SettingsPage(
    controller: HomeController,
    onThemeClick: () -> Unit,
    onRestorePreferences: () -> Unit,
    onBack: () -> Unit
) {
    DetailPageScaffold(
        title = stringResource(R.string.settings_title),
        onBack = onBack,
        topSpacing = 0.dp,
    ) {
        item(key = "settings") {
            ConfigPage(
                appLanguage = controller.app.appLanguage,
                enableAppCard = controller.settings.enableAppCard,
                launcherIconHidden = controller.app.launcherIconHidden,
                onThemeClick = onThemeClick,
                onAppLanguageChange = controller::setAppLanguage,
                onEnableAppCardChange = controller::setEnableAppCard,
                onLauncherIconHiddenChange = controller::setLauncherIconHidden,
                themeSettingsShortcut = controller.settings.themeSettingsShortcut,
                onThemeSettingsShortcutChange = controller::setThemeSettingsShortcut,
                settingsEntry = controller.settings.settingsEntry,
                onSettingsEntryChange = controller::setSettingsEntry,
                onBackupPreferences = controller::backupPreferences,
                onRestorePreferences = onRestorePreferences
            )
        }
    }
}

@Composable
private fun MainTabPage(
    controller: HomeController,
    native18ProFeatures: Boolean,
    onOpen: (HomeRoute) -> Unit,
    tab: HomeNavigationPolicy.Tab,
    isCurrentPage: Boolean,
    listState: LazyListState,
    bottomPadding: Dp,
    onRestartClick: () -> Unit,
    searchExpanded: Boolean,
    onSearchClick: () -> Unit,
) {
    val actions: @Composable RowScope.() -> Unit = {
        val topAction = HomeNavigationPolicy.topActionFor(tab)
        TopBarIconButton(
            onClick = {
                when (topAction) {
                    HomeNavigationPolicy.TopAction.RESTART -> onRestartClick()
                    HomeNavigationPolicy.TopAction.SETTINGS -> onOpen(HomeRoute.Settings)
                }
            },
        ) {
            Icon(
                painter = rememberSymbolPainter(
                    when (topAction) {
                        HomeNavigationPolicy.TopAction.RESTART -> MiuixIcons.Symbol.Refresh
                        HomeNavigationPolicy.TopAction.SETTINGS -> MiuixIcons.Symbol.Settings
                    },
                    defaultSize = 28.dp,
                ),
                contentDescription = stringResource(when (topAction) {
                    HomeNavigationPolicy.TopAction.RESTART -> R.string.restart_scope
                    HomeNavigationPolicy.TopAction.SETTINGS -> R.string.settings_title
                }),
                tint = MiuixTheme.colorScheme.onBackground
            )
        }
    }
    if (tab == HomeNavigationPolicy.Tab.ABOUT) {
        AboutPage(
            listState = listState,
            bottomPadding = bottomPadding,
            isCurrentPage = isCurrentPage,
            actions = actions,
            onLicenseClick = { onOpen(HomeRoute.License) },
            onAppUpdateClick = { onOpen(HomeRoute.AppUpdate) },
        )
        return
    }

    // 只有功能页带搜索：进入搜索模式时它的顶栏缩小、模糊、淡出，页面随之淡出。
    val searchable = tab == HomeNavigationPolicy.Tab.FUNCTION
    val inSearch = searchable && searchExpanded
    val blur = currentTopBarBlur
    val searchBarAlpha = rememberGlassSearchBarAlpha(inSearch)
    val scrollBehavior = rememberPageScrollBehavior()
    val isContentScrolled by rememberContentScrolled(scrollBehavior, listState)
    val surfaceColor = MiuixTheme.colorScheme.surface
    // Each retained pager page must own its capture layer and coordinates. Sharing one
    // lets off-screen pages overwrite the current page's backdrop during navigation.
    val backdrop = rememberLayerBackdrop(backgroundColor = surfaceColor)

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .then(if (searchable) Modifier.graphicsLayer { alpha = searchBarAlpha.value } else Modifier),
        containerColor = MiuixTheme.colorScheme.surface,
        topBar = {
            val tabLabelRes = navItems.first { it.tab == tab }.labelRes
            AppGlassTopAppBar(
                title = stringResource(tabLabelRes),
                isContentScrolled = isContentScrolled,
                backdrop = backdrop,
                scrollBehavior = scrollBehavior,
                contentModifier = if (searchable) {
                    Modifier.glassSearchBarTransition(inSearch, blurEnabled = blur) { 1f }
                } else {
                    Modifier
                },
                actions = actions,
            )
        }
    ) { innerPadding ->
        CompositionLocalProvider(LocalPageBackdrop provides backdrop) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(if (blur) Modifier.layerBackdrop(backdrop) else Modifier)
                .windowInsetsPadding(pageInsets.only(WindowInsetsSides.Horizontal))
        ) {
            val padding = PaddingValues(start = 12.dp, end = 12.dp,
                top = innerPadding.calculateTopPadding(), bottom = bottomPadding)
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .consumeWindowInsets(padding)
                    .scrollEndHaptic()
                    .pageOverscroll(scrollBehavior),
                overscrollEffect = null,
                // 左右留白放进 contentPadding：给列表本身加 padding 会把卡片阴影在两侧裁出竖直灰边。
                contentPadding = padding
            ) {
                item(key = if (searchable) "function" else "home") {
                    if (tab == HomeNavigationPolicy.Tab.HOME) {
                        HomePage(
                            moduleActivated = controller.moduleActivated,
                            visible = isCurrentPage,
                            onDonateClick = { onOpen(HomeRoute.Donate) }
                        )
                    } else {
                        SettingsSearchEntry(onClick = onSearchClick)
                        FunctionPage(
                            onOpen = onOpen,
                            enable18ProFeatures = controller.settings.enable18ProFeatures,
                            native18ProFeatures = native18ProFeatures,
                            onEnable18ProFeaturesChange = controller::setEnable18ProFeatures,
                        )
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun MainContent(
    controller: HomeController,
    native18ProFeatures: Boolean,
    enabledFunctionCount: Int,
    onOpen: (HomeRoute) -> Unit,
    selected: HomeNavigationPolicy.Tab,
    homeListState: LazyListState,
    functionListState: LazyListState,
    aboutListState: LazyListState,
    bottomPadding: Dp,
    onBottomBarHeightChange: (Int) -> Unit,
    onSelectedChange: (HomeNavigationPolicy.Tab) -> Unit,
    onSearchResult: (SearchTarget) -> Unit,
) {
    val bottomBarStyle = controller.app.bottomBarStyle
    val bottomBarBlur = controller.app.bottomBarBlur
    // 功能页的搜索模式：搜索层盖住整个主界面（含底栏），功能页顶栏缩小淡出。
    var searchExpanded by rememberSaveable { mutableStateOf(false) }
    val surfaceColor = MiuixTheme.colorScheme.surface
    val bottomBarBackdrop = rememberLayerBackdrop(backgroundColor = surfaceColor)
    val glassBlurColors = BlurDefaults.blurColors(
        blendColors = listOf(
            BlendColorEntry(
                color = MiuixTheme.colorScheme.surface.copy(alpha = 0.4f)
            )
        )
    )

    var restartRequest by remember { mutableStateOf<Confirmation<Unit>?>(null) }
    val request = restartRequest
    val checkedItems = remember { mutableStateMapOf<String, Boolean>() }
    val selectedPage = navItems.indexOfFirst { it.tab == selected }.coerceAtLeast(0)
    val pagerState = rememberPagerState(initialPage = selectedPage) { navItems.size }
    var pageRequest by remember { mutableStateOf<TabPageRequest?>(null) }
    val searchBackground = remember { ModalBackground() }
    val dialogs = LocalModalBackground.current
    val blocked = searchExpanded || searchBackground.blocked || dialogs?.blocked == true || request != null
    LaunchedEffect(blocked) {
        if (blocked) {
            pageRequest = null
            if (pagerState.isScrollInProgress || pagerState.currentPageOffsetFraction != 0f) {
                pagerState.requestScrollToPage(pagerState.currentPage)
            }
        }
    }
    val onSelectedChangeUpdated by rememberUpdatedState(onSelectedChange)
    // Clicks issue commands; observing pager motion must never issue another command.
    LaunchedEffect(pageRequest) {
        val request = pageRequest ?: return@LaunchedEffect
        try {
            pagerState.springToPage(request.index)
        } finally {
            if (pageRequest === request) pageRequest = null
        }
    }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }.collect { page ->
            navItems.getOrNull(page)?.tab?.let(onSelectedChangeUpdated)
        }
    }
    // A click highlights its destination immediately; finger swipes follow the displayed page.
    val navigationIndex = pageRequest?.index ?: pagerState.currentPage
    val functionBadge: (@Composable () -> Unit)? = if (controller.app.showFunctionCount && enabledFunctionCount > 0) {
        { FunctionCountBadge(enabledFunctionCount) }
    } else null
    fun selectPage(index: Int) {
        if (!blocked && !searchExpanded && restartRequest == null && dialogs?.blocked != true) {
            pageRequest = TabPageRequest(index)
        }
    }
    // miuix 文档给的配法：未选中沿用默认的 onSurfaceContainer，选中项用主题色。
    val navItemColors = NavigationBarDefaults.navigationBarItemColors(
        unselectedContentColor = MiuixTheme.colorScheme.onSurfaceContainer,
        selectedContentColor = MiuixTheme.colorScheme.primary
    )

    Box(modifier = Modifier.fillMaxSize()) {
        Box(with(searchBackground) { Modifier.fillMaxSize().modalBackground() }) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .crossAxisPagerGestures(pagerState, enabled = !blocked, onIntercepted = { pageRequest = null })
                .then(
                    if (bottomBarBlur) {
                        Modifier.layerBackdrop(bottomBarBackdrop)
                    } else {
                        Modifier
                    }
                ),
            userScrollEnabled = false,
            pageNestedScrollConnection = CrossAxisPagerNestedScrollConnection,
            beyondViewportPageCount = navItems.size - 1,
            overscrollEffect = null,
            flingBehavior = flingBehavior(
                state = pagerState,
                snapAnimationSpec = PagerNavigationSpringSpec
            )
        ) { page ->
            val tab = navItems[page].tab
            val active = page == pagerState.currentPage
            Box(if (active) Modifier else Modifier.clearAndSetSemantics {}
                .focusProperties { onEnter = { cancelFocusChange() } }.focusGroup()) {
            MainTabPage(
                controller = controller,
                native18ProFeatures = native18ProFeatures,
                onOpen = { if (!blocked && page == pagerState.currentPage) onOpen(it) },
                tab = tab,
                isCurrentPage = page == pagerState.currentPage,
                bottomPadding = bottomPadding,
                listState = when (tab) {
                    HomeNavigationPolicy.Tab.HOME -> homeListState
                    HomeNavigationPolicy.Tab.FUNCTION -> functionListState
                    HomeNavigationPolicy.Tab.ABOUT -> aboutListState
                },
                onRestartClick = {
                    if (!blocked && restartRequest == null && page == pagerState.currentPage) restartRequest = Confirmation(Unit)
                },
                searchExpanded = searchExpanded,
                onSearchClick = { if (!blocked && page == pagerState.currentPage) searchExpanded = true },
            )
            }
        }

            // 从屏幕底部测量，包含系统导航区和当前样式的底部留白。
            val bottomBarModifier = Modifier
                .align(Alignment.BottomCenter)
                .onSizeChanged { onBottomBarHeightChange(it.height) }
            val floatingInsets = pageInsets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
            if (bottomBarStyle == BottomBarStyle.STANDARD) {
                NavigationBar(
                    modifier = bottomBarModifier
                        .then(
                            if (bottomBarBlur) {
                                Modifier.textureBlur(
                                    backdrop = bottomBarBackdrop,
                                    shape = RectangleShape,
                                    blurRadius = 20f,
                                    colors = glassBlurColors
                                )
                            } else {
                                Modifier
                            }
                        ),
                    color = if (bottomBarBlur) {
                        MiuixTheme.colorScheme.surface.copy(alpha = 0.48f)
                    } else {
                        MiuixTheme.colorScheme.surface
                    },
                    showDivider = true
                ) {
                    navItems.forEach { item ->
                        NavigationBarItem(
                            selected = navItems[navigationIndex].tab == item.tab,
                            onClick = { selectPage(navItems.indexOf(item)) },
                            icon = item.icon,
                            label = stringResource(item.labelRes),
                            badge = if (item.tab == HomeNavigationPolicy.Tab.FUNCTION) functionBadge else null,
                            colors = navItemColors
                        )
                    }
                }
            }

            if (bottomBarStyle == BottomBarStyle.LIQUID) {
                Box(
                    modifier = bottomBarModifier
                        .windowInsetsPadding(floatingInsets)
                        .padding(bottom = BottomBarMetrics.FloatingGap)
                ) {
                    val labels = navItems.map { stringResource(it.labelRes) }
                    // 列表按标签内容缓存：每次重组都新建 List 会让底栏没法跳过重组。
                    val liquidItems = remember(labels) {
                        navItems.mapIndexed { index, item -> NavigationItem(labels[index], item.icon) }
                    }
                    FloatingBottomBar(
                        items = liquidItems,
                        selectedIndex = navigationIndex,
                        onItemClick = ::selectPage,
                        backdrop = bottomBarBackdrop,
                        isBlurActive = bottomBarBlur,
                        badge = { index ->
                            if (navItems[index].tab == HomeNavigationPolicy.Tab.FUNCTION) functionBadge else null
                        }
                    )
                }
            }

            if (bottomBarStyle == BottomBarStyle.GLASS) {
                val labels = navItems.map { stringResource(it.labelRes) }
                // 计数和另外三种底栏一样放在图标角标上；角标自带「已开启 N 项」的读屏描述。
                val glassItems = remember(labels, functionBadge != null, enabledFunctionCount) {
                    navItems.mapIndexed { index, item ->
                        GlassNavigationItem(
                            icon = item.icon,
                            label = labels[index],
                            badge = if (item.tab == HomeNavigationPolicy.Tab.FUNCTION) functionBadge else null,
                        )
                    }
                }
                GlassNavigationBar(
                    items = glassItems,
                    selectedIndex = navigationIndex,
                    onSelect = ::selectPage,
                    backdrop = bottomBarBackdrop.takeIf { bottomBarBlur },
                    // 底边位置走 BottomBarMetrics：和液态底栏一样离导航栏 FloatingGap，Snackbar 按它的高度让位。
                    defaultWindowInsetsPadding = false,
                    height = BottomBarMetrics.GlassBarHeight,
                    modifier = bottomBarModifier
                        .windowInsetsPadding(floatingInsets)
                        .padding(bottom = BottomBarMetrics.FloatingGap)
                        .padding(horizontal = 24.dp),
                )
            }

            // Miuix 原生悬浮底栏显示图标与标签。
            if (bottomBarStyle == BottomBarStyle.FLOATING) {
                Box(
                    modifier = bottomBarModifier
                        // 关掉 miuix 自带的底部留白，和液态 / Glass 底栏一样离导航栏 FloatingGap。
                        .windowInsetsPadding(floatingInsets)
                        .padding(bottom = BottomBarMetrics.FloatingGap)
                ) {
                    // 模糊区域用和底色相同的平滑圆角，四角不会多出一圈没有底色的模糊。
                    val barShape = rememberSurfaceShape(HomeUiTokens.CornerPage)
                    FloatingNavigationBar(
                        modifier = Modifier.then(
                            if (bottomBarBlur) {
                                Modifier.textureBlur(
                                    backdrop = bottomBarBackdrop,
                                    shape = barShape,
                                    blurRadius = 20f,
                                    colors = glassBlurColors
                                )
                            } else {
                                Modifier
                            }
                        ),
                        color = if (bottomBarBlur) {
                            MiuixTheme.colorScheme.surface.copy(alpha = 0.48f)
                        } else {
                            MiuixTheme.colorScheme.surfaceContainer
                        },
                        cornerRadius = HomeUiTokens.CornerPage,
                        horizontalAlignment = Alignment.CenterHorizontally,
                        showDivider = false,
                        defaultWindowInsetsPadding = false
                    ) {
                        navItems.forEach { item ->
                            FloatingNavigationBarItem(
                                selected = navItems[navigationIndex].tab == item.tab,
                                onClick = { selectPage(navItems.indexOf(item)) },
                                icon = item.icon,
                                label = stringResource(item.labelRes),
                                badge = if (item.tab == HomeNavigationPolicy.Tab.FUNCTION) functionBadge else null,
                                colors = navItemColors
                            )
                        }
                    }
                }
            }

        }
        SettingsSearchOverlay(
            background = searchBackground,
            expanded = searchExpanded,
            onDismissRequest = { searchExpanded = false },
            showBatteryRing = remember { BatteryRingGeometry.isCalibratedDevice(Build.DEVICE) },
            onResult = { target ->
                if (!searchExpanded) return@SettingsSearchOverlay
                searchExpanded = false
                onSearchResult(target)
            },
        )
    }

    AppDialog(
        show = request?.active == true,
        title = stringResource(R.string.restart_title),
        onDismissRequest = { request?.cancel() },
        // 不管怎么关的（确认、点外部、返回），退场动画结束后都清空勾选：
        // 否则下次打开「系统框架」仍是勾选状态，误点确认会直接重启手机。放在这里而不是
        // onDismissRequest，退场动画期间勾选框不会先闪一下变成未选。
        onDismissFinished = {
            if (restartRequest === request) {
                checkedItems.clear()
                restartRequest = null
            }
        }
    ) {
        // 勾选「系统框架」执行的是重启手机而不是停止进程，选中时确认按钮要把后果写明。
        val anySelected = restartScopeItems.any { checkedItems[it.packageName] == true }
        val rebootSelected = checkedItems[Constants.SYSTEM_PACKAGE] == true
        val rebootButtonColor by animateColorAsState(
            targetValue = if (rebootSelected) MiuixTheme.colorScheme.error else MiuixTheme.colorScheme.primary,
            animationSpec = tween(200),
            label = "restartConfirmColor"
        )
        val rebootButtonContent by animateColorAsState(
            targetValue = if (rebootSelected) MiuixTheme.colorScheme.onError else MiuixTheme.colorScheme.onPrimary,
            animationSpec = tween(200),
            label = "restartConfirmContent"
        )
        restartScopeItems.forEach { item ->
            CheckboxPreference(
                title = stringResource(item.labelRes),
                summary = if (item.packageName == Constants.SYSTEM_PACKAGE) {
                    stringResource(R.string.restart_system_summary)
                } else {
                    null
                },
                checked = checkedItems[item.packageName] == true,
                enabled = request?.active == true,
                onCheckedChange = { checked ->
                    if (request?.active == true) checkedItems[item.packageName] = checked
                },
                checkboxLocation = CheckboxLocation.End
            )
        }

        DialogButtonRow(
            modifier = Modifier.padding(top = 12.dp),
            secondaryText = stringResource(R.string.common_select_all),
            onSecondary = {
                if (request?.active != true) return@DialogButtonRow
                val allChecked = restartScopeItems.all { checkedItems[it.packageName] == true }
                restartScopeItems.forEach { checkedItems[it.packageName] = !allChecked }
            },
            primaryText = stringResource(
                if (rebootSelected) R.string.restart_device_confirm else R.string.common_confirm
            ),
            primaryEnabled = anySelected,
            // 勾了「系统框架」会直接重启手机：主按钮渐变成错误色，和普通「确定」区分开。
            primaryColors = ButtonDefaults.buttonColorsPrimary(
                color = rebootButtonColor,
                contentColor = rebootButtonContent
            ),
            onPrimary = {
                val selected = restartScopeItems.filter { checkedItems[it.packageName] == true }
                    .map { it.packageName }
                if (selected.isNotEmpty()) request?.confirm { controller.restartScopes(selected) }
            }
        )
    }
}
