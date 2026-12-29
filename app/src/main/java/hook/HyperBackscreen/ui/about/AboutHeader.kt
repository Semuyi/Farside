// Copyright 2025, compose-miuix-ui contributors
// SPDX-License-Identifier: Apache-2.0
// 沿用 Miuix 示例的页头材质和滚动动画，版本号进入应用更新页面。

package hook.HyperBackscreen.ui.about

import android.graphics.ImageDecoder
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import hook.HyperBackscreen.BuildConfig
import hook.HyperBackscreen.R
import hook.HyperBackscreen.ui.about.AboutMotion.Part
import hook.HyperBackscreen.ui.components.rememberSurfaceShape
import hook.HyperBackscreen.ui.theme.HomeUiTokens
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurBlendMode
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.squircle.squircleClip
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
internal fun AboutHeader(
    modifier: Modifier,
    progress: () -> Float,
    background: Backdrop?,
    targets: AboutHeaderTargets,
    onVersionClick: () -> Unit,
) {
    val dark = MiuixTheme.colorScheme.surface.luminance() < 0.5f
    val logoBlend = remember(dark) {
        if (dark) {
            listOf(
                BlendColorEntry(Color(0xe6a1a1a1), BlurBlendMode.ColorDodge),
                BlendColorEntry(Color(0x4de6e6e6), BlurBlendMode.LinearLight),
                BlendColorEntry(Color(0xff1af500), BlurBlendMode.Lab),
            )
        } else {
            listOf(
                BlendColorEntry(Color(0xcc4a4a4a), BlurBlendMode.ColorBurn),
                BlendColorEntry(Color(0xff4f4f4f), BlurBlendMode.LinearLight),
                BlendColorEntry(Color(0xff1af200), BlurBlendMode.Lab),
            )
        }
    }
    val resources = LocalResources.current
    val logoSizePx = with(LocalDensity.current) { HomeUiTokens.AboutLogoSize.roundToPx() }
    val logo = remember(resources, logoSizePx) {
        val source = ImageDecoder.createSource(resources, R.drawable.ic_about_logo_fullbleed)
        ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
            decoder.setTargetSize(logoSizePx, logoSizePx)
        }.asImageBitmap()
    }
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Image(
            bitmap = logo,
            contentDescription = null,
            modifier = Modifier
                .size(HomeUiTokens.AboutLogoSize)
                .aboutPhase(Part.LOGO, progress)
                .squircleClip(HomeUiTokens.CornerLarge),
        )
        Text(
            modifier = Modifier
                .padding(top = HomeUiTokens.AboutHeaderSpacing, bottom = HomeUiTokens.AboutVersionSpacing)
                .aboutPhase(Part.NAME, progress)
                .then(
                    if (background != null) {
                        Modifier.textureBlur(
                            backdrop = background,
                            shape = rememberSurfaceShape(HomeUiTokens.CornerCard),
                            blurRadius = 100f,
                            noiseCoefficient = BlurDefaults.NoiseCoefficient,
                            colors = BlurDefaults.blurColors(blendColors = logoBlend),
                            contentBlendMode = BlendMode.DstIn,
                        )
                    } else {
                        Modifier
                    },
                ),
            text = "Farside",
            color = MiuixTheme.colorScheme.onBackground,
            fontWeight = FontWeight.Bold,
            fontSize = 35.sp,
            textAlign = TextAlign.Center,
        )
        val versionVisible by remember(progress) { derivedStateOf { progress() < Part.VERSION.end } }
        Text(
            modifier = Modifier
                .aboutPhase(Part.VERSION, progress)
                .onPlaced { targets.version = it }
                .clickable(
                    enabled = versionVisible,
                    role = Role.Button,
                    onClickLabel = stringResource(R.string.about_update_title),
                    onClick = onVersionClick,
                ),
            text = stringResource(R.string.about_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
        )
    }
}

private fun Modifier.aboutPhase(part: Part, progress: () -> Float) = graphicsLayer {
    val fraction = part.fraction(progress())
    alpha = 1f - fraction
    scaleX = 1f - fraction * 0.05f
    scaleY = scaleX
}

// 列表的透明区域随滚动移动，版本号固定在下层。点击时用当前坐标计算文字范围。
internal class AboutHeaderTargets {
    var version: LayoutCoordinates? = null
    var spacer: LayoutCoordinates? = null

    fun hitsVersion(point: Offset, margin: Float): Boolean {
        val area = spacer?.takeIf { it.isAttached } ?: return false
        val text = version?.takeIf { it.isAttached } ?: return false
        return area.localBoundingBoxOf(text, clipBounds = false).inflate(margin).contains(point)
    }
}

@Composable
internal fun Modifier.aboutHeaderActions(
    targets: AboutHeaderTargets,
    progress: () -> Float,
    onShowEffects: (() -> Unit)?,
    onAppUpdateClick: () -> Unit,
): Modifier {
    val taps = onPlaced { targets.spacer = it }
        .pointerInput(targets, progress, onShowEffects, onAppUpdateClick) {
            detectTapGestures { point ->
                if (progress() < Part.VERSION.end && targets.hitsVersion(point, 8.dp.toPx())) {
                    onAppUpdateClick()
                } else {
                    onShowEffects?.invoke()
                }
            }
        }
    if (onShowEffects == null) return taps
    val label = stringResource(R.string.about_background_effect)
    return taps.semantics {
        role = Role.Button
        contentDescription = label
        onClick {
            onShowEffects()
            true
        }
    }
}
