package hook.HyperBackscreen.ui.components

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.*
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.layout.DialogDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.overScrollVertical
import top.yukonga.miuix.kmp.glass.GlassDialog

internal class ModalBackground {
    private val panels = mutableStateListOf<Any>()
    val blocked get() = panels.isNotEmpty()
    private val group = FocusRequester()
    private var restore = false

    @Composable
    fun Panel() {
        val token = remember { Any() }
        DisposableEffect(this) {
            if (!blocked) group.saveFocusedChild()
            panels.add(token)
            onDispose {
                panels.remove(token)
                restore = !blocked
            }
        }
    }

    @Composable
    fun Modifier.modalBackground(): Modifier {
        val keyboard = LocalInputModeManager.current
        LaunchedEffect(blocked) {
            if (!blocked && restore) {
                restore = false
                if (keyboard.inputMode == InputMode.Keyboard && !group.restoreFocusedChild()) group.requestFocus()
            }
        }
        return focusRequester(group)
            .focusProperties { onEnter = { if (blocked) cancelFocusChange() } }
            .focusGroup().then(if (blocked) Modifier.blockInput() else Modifier)
    }
}

internal fun Modifier.blockInput() = clearAndSetSemantics {}.pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
    }
}

internal val LocalModalBackground = staticCompositionLocalOf<ModalBackground?> { null }
internal val LocalDialogEnabled = compositionLocalOf { true }
internal val LocalDialogLast = staticCompositionLocalOf<FocusRequester?> { null }

@Composable
internal fun AppDialog(
    show: Boolean,
    title: String? = null,
    summary: String? = null,
    onDismissRequest: (() -> Unit)? = null,
    onDismissFinished: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val background = LocalModalBackground.current
    val first = remember { FocusRequester() }
    val last = remember { FocusRequester() }
    GlassDialog(
        show = show,
        backdrop = currentGlassBackdrop,
        modifier = Modifier.windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)),
        onDismissRequest = { if (show) onDismissRequest?.invoke() },
        onDismissFinished = onDismissFinished,
    ) {
        background?.Panel()
        val manager = LocalFocusManager.current
        LaunchedEffect(show) { if (show) first.requestFocus() }
        NavigationBackHandler(
            state = rememberNavigationEventState(NavigationEventInfo.None),
            isBackEnabled = !show,
            onBackCompleted = {},
        )
        Column(
            Modifier.fillMaxWidth()
                .then(if (show) Modifier else Modifier.blockInput())
                .onPreviewKeyEvent { event ->
                    if (!show) return@onPreviewKeyEvent true
                    when (event.key) {
                        Key.Escape -> {
                            if (event.type == KeyEventType.KeyUp) onDismissRequest?.invoke()
                            true
                        }
                        Key.Tab -> {
                            if (event.type == KeyEventType.KeyDown) {
                                manager.moveFocus(if (event.isShiftPressed) FocusDirection.Previous else FocusDirection.Next)
                            }
                            true
                        }
                        else -> false
                    }
                }
                .focusRequester(first)
                .focusProperties {
                    onExit = {
                        if (show) {
                            val target = when (requestedFocusDirection) {
                                FocusDirection.Next -> first
                                FocusDirection.Previous -> last
                                else -> null
                            }
                            if (target?.requestFocus() != true) cancelFocusChange()
                        }
                    }
                }.focusGroup()
                .overScrollVertical().verticalScroll(rememberScrollState(), overscrollEffect = null)
        ) {
            title?.let {
                Text(it, Modifier.fillMaxWidth().padding(bottom = 12.dp), color = DialogDefaults.titleColor(),
                    fontSize = MiuixTheme.textStyles.title4.fontSize, fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center)
            }
            summary?.let {
                Text(it, Modifier.fillMaxWidth().padding(bottom = 12.dp), color = DialogDefaults.summaryColor(),
                    fontSize = MiuixTheme.textStyles.body1.fontSize, textAlign = TextAlign.Center)
            }
            CompositionLocalProvider(LocalDialogEnabled provides show, LocalDialogLast provides last, content = content)
        }
    }
}
