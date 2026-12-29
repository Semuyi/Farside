package hook.HyperBackscreen.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.Dp
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.squircle.rememberSquircleShape

/** 让模糊区域与 Miuix 表面使用相同的圆角设置。 */
@Composable
internal fun rememberSurfaceShape(radius: Dp): GlassShape =
    rememberSquircleShape(remember(radius) { GlassShape(radius) })
