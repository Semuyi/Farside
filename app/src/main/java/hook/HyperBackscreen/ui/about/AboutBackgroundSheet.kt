// Copyright 2025, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0
// 沿用 Miuix 示例的背景选项，显示文字随应用语言切换。

package hook.HyperBackscreen.ui.about

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.*
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import hook.HyperBackscreen.ui.components.LocalModalBackground
import hook.HyperBackscreen.ui.components.pageInsets
import top.yukonga.miuix.kmp.utils.overScrollVertical
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import hook.HyperBackscreen.R
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassDropdownPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference

@Stable
internal class AboutEffects {
    var os3 by mutableStateOf(true)
    var dynamic by mutableStateOf(true)
    var fullScreen by mutableStateOf(true)
}

@Composable
internal fun AboutBackgroundSheet(
    show: Boolean,
    onDismiss: () -> Unit,
    backdrop: Backdrop?,
    effects: AboutEffects,
) {
    val background = LocalModalBackground.current
    GlassBottomSheet(
        backdrop = backdrop,
        show = show,
        title = stringResource(R.string.about_background_effect),
        onDismissRequest = onDismiss,
        insideMargin = DpSize(0.dp, 0.dp),
    ) { innerPadding ->
        background?.Panel()
        NavigationBackHandler(
            state = rememberNavigationEventState(NavigationEventInfo.None),
            isBackEnabled = !show,
            onBackCompleted = {},
        )
        LazyColumn(
            modifier = Modifier.consumeWindowInsets(innerPadding)
                .onPreviewKeyEvent {
                    if (it.key != Key.Escape) false else {
                        if (show && it.type == KeyEventType.KeyUp) onDismiss()
                        true
                    }
                }
                .windowInsetsPadding(pageInsets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
                .overScrollVertical(),
            overscrollEffect = null,
            contentPadding = innerPadding,
        ) {
            item {
                val first = remember { FocusRequester() }
                LaunchedEffect(show) { if (show) first.requestFocus() }
                GlassCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                    GlassDropdownPreference(
                        modifier = Modifier.focusRequester(first),
                        backdrop = backdrop,
                        title = stringResource(R.string.about_effect_variant),
                        items = listOf("OS2", "OS3"),
                        selectedIndex = if (effects.os3) 1 else 0,
                        onSelectedIndexChange = { effects.os3 = it == 1 },
                    )
                    SwitchPreference(
                        title = stringResource(R.string.about_dynamic_background),
                        checked = effects.dynamic,
                        onCheckedChange = { effects.dynamic = it },
                    )
                    SwitchPreference(
                        title = stringResource(R.string.about_full_screen_background),
                        checked = effects.fullScreen,
                        onCheckedChange = { effects.fullScreen = it },
                    )
                }
            }
            item {
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}
