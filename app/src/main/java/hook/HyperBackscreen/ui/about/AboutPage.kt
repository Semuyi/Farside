// Copyright 2025, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0
// 参照 Miuix example 的 AboutPage，接入 Farside 主页导航和应用信息。

@file:OptIn(ExperimentalScrollBarApi::class)

package hook.HyperBackscreen.ui.about

import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.ui.unit.Dp
import hook.HyperBackscreen.ui.components.pageInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import hook.HyperBackscreen.R
import hook.HyperBackscreen.ui.components.AboutArrowPreference
import hook.HyperBackscreen.ui.components.LocalRootBackdrop
import hook.HyperBackscreen.ui.components.LocalUiFeedback
import hook.HyperBackscreen.ui.components.RowImageIcon
import hook.HyperBackscreen.ui.components.RowSymbolIcon
import hook.HyperBackscreen.ui.components.SectionTitle
import hook.HyperBackscreen.ui.components.effect.BgEffectBackground
import hook.HyperBackscreen.ui.components.pageOverscroll
import hook.HyperBackscreen.ui.components.rememberPageScrollBehavior
import hook.HyperBackscreen.ui.theme.HomeUiTokens
import hook.HyperBackscreen.ui.theme.currentTopBarBlur
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.ScrollBehavior
import top.yukonga.miuix.kmp.basic.VerticalScrollBar
import top.yukonga.miuix.kmp.basic.rememberScrollBarAdapter
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassCard
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Book
import top.yukonga.miuix.kmp.icon.symbol.Contacts
import top.yukonga.miuix.kmp.icon.symbol.ContactsCircle
import top.yukonga.miuix.kmp.icon.symbol.Update
import top.yukonga.miuix.kmp.interfaces.ExperimentalScrollBarApi
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.scrollEndHaptic

private const val LOGO_SPACER = "logoSpacer"

@Composable
internal fun AboutPage(
    listState: LazyListState,
    bottomPadding: Dp,
    isCurrentPage: Boolean,
    actions: @Composable RowScope.() -> Unit,
    onLicenseClick: () -> Unit,
    onAppUpdateClick: () -> Unit,
) {
    val scrollBehavior = rememberPageScrollBehavior()
    val progress by remember(listState) {
        derivedStateOf {
            val spacer = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == LOGO_SPACER }
            AboutMotion.progress(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset, spacer?.size ?: 0)
        }
    }
    val showTitle by remember(listState) { derivedStateOf { progress >= AboutMotion.TITLE_START } }
    val collapsed by remember(listState) { derivedStateOf { progress == 1f } }
    val contentScrolled by remember(listState) { derivedStateOf { listState.canScrollBackward } }
    val supported = remember { isRuntimeShaderSupported() }
    val surface = MiuixTheme.colorScheme.surface
    val pageBackdrop = rememberLayerBackdrop(backgroundColor = surface)
    val record = currentTopBarBlur
    val blur = record && collapsed
    val effects = remember { AboutEffects() }
    var showEffects by remember(isCurrentPage) { mutableStateOf(false) }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = surface,
        topBar = {
            val titleAlpha = animateFloatAsState(
                targetValue = if (showTitle) 1f else 0f,
                animationSpec = tween(200),
                label = "aboutTitle",
            )
            GlassTopAppBar(
                title = stringResource(R.string.nav_about),
                titleAlpha = { titleAlpha.value },
                backgroundAlpha = { if (collapsed) 1f else 0f },
                expandable = false,
                isContentScrolled = contentScrolled,
                backdrop = pageBackdrop.takeIf { blur },
                progressiveBlur = blur,
                scrollBehavior = scrollBehavior,
                actions = actions,
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().then(if (record) Modifier.layerBackdrop(pageBackdrop) else Modifier)) {
            // 文字只采样渐变，顶栏采样整页，底部弹窗使用根布局的独立采样层。
            val background = if (supported) rememberLayerBackdrop(backgroundColor = surface) else null
            BgEffectBackground(
                dynamicBackground = supported && isCurrentPage && effects.dynamic,
                modifier = Modifier.fillMaxSize(),
                bgModifier = if (background != null) Modifier.layerBackdrop(background) else Modifier,
                isFullSize = effects.fullScreen,
                isOs3Effect = effects.os3,
                alpha = { 1f - progress },
            ) {
                AboutContent(
                    listState = listState,
                    scrollBehavior = scrollBehavior,
                    padding = padding,
                    bottomPadding = bottomPadding,
                    progress = { progress },
                    background = background,
                    onShowEffects = if (supported) ({ showEffects = true }) else null,
                    onLicenseClick = onLicenseClick,
                    onAppUpdateClick = onAppUpdateClick,
                )
            }
        }
    }
    if (supported) {
        AboutBackgroundSheet(
            show = showEffects && isCurrentPage,
            onDismiss = { showEffects = false },
            backdrop = LocalRootBackdrop.current ?: pageBackdrop,
            effects = effects,
        )
    }
}

@Composable
private fun AboutContent(
    listState: LazyListState,
    scrollBehavior: ScrollBehavior,
    padding: PaddingValues,
    bottomPadding: Dp,
    progress: () -> Float,
    background: Backdrop?,
    onShowEffects: (() -> Unit)?,
    onLicenseClick: () -> Unit,
    onAppUpdateClick: () -> Unit,
) {
    val logoHeight = remember { mutableIntStateOf(0) }
    val targets = remember { AboutHeaderTargets() }
    val scrollPadding = PaddingValues(top = padding.calculateTopPadding(), bottom = bottomPadding)
    Layout(
        modifier = Modifier.fillMaxSize().windowInsetsPadding(pageInsets.only(WindowInsetsSides.Horizontal)),
        content = {
            AboutHeader(
                modifier = Modifier.padding(top = padding.calculateTopPadding() + HomeUiTokens.AboutHeaderTopPadding),
                progress = progress,
                background = background,
                targets = targets,
                onVersionClick = onAppUpdateClick,
            )
            Box(Modifier.fillMaxSize()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize().consumeWindowInsets(scrollPadding)
                        .scrollEndHaptic().pageOverscroll(scrollBehavior),
                    overscrollEffect = null,
                    contentPadding = scrollPadding,
                ) {
                    item(key = LOGO_SPACER) {
                        Spacer(
                            Modifier.fillMaxWidth()
                                .layout { measurable, constraints ->
                                    val height = (logoHeight.intValue - scrollPadding.calculateTopPadding().roundToPx() +
                                        HomeUiTokens.AboutHeaderBottomPadding.roundToPx()).coerceAtLeast(0)
                                    val spacer = measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
                                    layout(spacer.width, spacer.height) { spacer.place(0, 0) }
                                }
                                .aboutHeaderActions(targets, progress, onShowEffects, onAppUpdateClick),
                        )
                    }
                    item(key = "about") {
                        Box {
                            // 内容较少时仍可完整滚过页头。
                            Spacer(Modifier.fillParentMaxHeight())
                            Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
                                AboutCards(onLicenseClick, onAppUpdateClick)
                            }
                        }
                    }
                }
                VerticalScrollBar(
                    adapter = rememberScrollBarAdapter(listState),
                    modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
                    trackPadding = PaddingValues(
                        top = scrollPadding.calculateTopPadding(),
                        bottom = bottomPadding,
                    ),
                    topAppBarScrollBehavior = scrollBehavior,
                )
            }
        },
    ) { measurables, constraints ->
        val relaxed = constraints.copy(minWidth = 0, minHeight = 0)
        val header = measurables[0].measure(relaxed)
        if (logoHeight.intValue != header.height) logoHeight.intValue = header.height
        val list = measurables[1].measure(relaxed)
        val width = constraints.constrainWidth(maxOf(header.width, list.width))
        val height = constraints.constrainHeight(maxOf(header.height, list.height))
        layout(width, height) {
            header.placeRelative(0, 0)
            list.placeRelative(0, 0)
        }
    }
}

@Composable
private fun AboutCards(onLicenseClick: () -> Unit, onAppUpdateClick: () -> Unit) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val feedback = LocalUiFeedback.current
    // 打不开 QQ 时号码已经复制好了，提示用户自己去 QQ 里搜。
    fun openQq(uri: String, number: String) {
        if (!openInQq(context, uri, number)) {
            val message = resources.getString(R.string.about_qq_open_failed, number)
            if (feedback != null) feedback.show(message)
            else Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }
    }

    SectionTitle(text = stringResource(R.string.about_developer_title))
    GlassCard(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        TEAM.forEach { member ->
            val profile = rememberGitHubProfile(member.github)
            AboutArrowPreference(
                title = profile?.name ?: member.name,
                summary = profile?.bio ?: member.role,
                url = member.profileUrl,
                startAction = {
                    AboutAvatar(url = member.avatarUrl, fallback = MiuixIcons.Symbol.Contacts)
                },
            )
        }
    }

    SectionTitle(text = stringResource(R.string.about_group_title))
    GlassCard(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        AboutArrowPreference(
            title = stringResource(R.string.about_group_name),
            summary = GROUP_QQ,
            startAction = {
                AboutAvatar(url = GROUP_AVATAR_URL, fallback = MiuixIcons.Symbol.ContactsCircle)
            },
            onClick = { openQq(GROUP_CARD_URI, GROUP_QQ) }
        )
    }

    SectionTitle(text = stringResource(R.string.about_module_title))
    GlassCard(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        AboutArrowPreference(
            title = "Farside",
            summary = null,
            url = PROJECT_URL,
            startAction = { RowImageIcon(painterResource(R.drawable.ic_github), tinted = true) }
        )
        AboutArrowPreference(
            title = stringResource(R.string.about_update_title),
            summary = null,
            startAction = { RowSymbolIcon(MiuixIcons.Symbol.Update) },
            onClick = onAppUpdateClick
        )
    }

    SectionTitle(text = stringResource(R.string.about_credits_title))
    GlassCard(Modifier.fillMaxWidth()) {
        AboutArrowPreference(
            title = stringResource(R.string.about_miuix_summary),
            summary = stringResource(R.string.about_miuix_lib),
            url = "https://github.com/compose-miuix-ui/miuix",
            startAction = { RowImageIcon(painterResource(R.drawable.ic_miuix), tinted = false) }
        )
        AboutArrowPreference(
            title = stringResource(R.string.about_open_source_licenses),
            summary = stringResource(R.string.about_view_licenses),
            startAction = { RowSymbolIcon(MiuixIcons.Symbol.Book) },
            onClick = onLicenseClick
        )
    }
}
