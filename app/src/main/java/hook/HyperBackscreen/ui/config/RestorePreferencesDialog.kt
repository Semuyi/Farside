package hook.HyperBackscreen.ui.config

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import hook.HyperBackscreen.R
import hook.HyperBackscreen.ui.components.AppDialog
import hook.HyperBackscreen.ui.components.Confirmation
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import hook.HyperBackscreen.ui.components.DialogButtonRow
import hook.HyperBackscreen.ui.components.UiFeedback
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 用户在文件选择器里选中、等待确认的备份。 */
internal class RestoreRequest {
    var info by mutableStateOf<PreferencesBackup.BackupInfo?>(null)
        private set
    var pending by mutableStateOf<Confirmation<Uri>?>(null)
        private set

    fun ask(info: PreferencesBackup.BackupInfo, uri: Uri) {
        this.info = info
        pending?.cancel()
        pending = Confirmation(uri)
    }

    fun clear() {
        info = null
        pending = null
    }
}

/** 返回打开文件选择器的方法；选中的备份读出概要后交给 [request]，由 [RestorePreferencesDialog] 确认。 */
@Composable
internal fun rememberBackupPicker(request: RestoreRequest, feedback: UiFeedback): () -> Unit {
    val context = LocalContext.current
    val resources by rememberUpdatedState(LocalResources.current)
    val scope = rememberCoroutineScope()
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val info = withContext(Dispatchers.IO) { PreferencesBackup.inspect(context, uri) }
            if (info == null) feedback.show(resources.getString(R.string.config_restore_failed))
            else request.ask(info, uri)
        }
    }
    return remember(launcher, feedback) {
        {
            // 备份可能被改名或经第三方应用转存，类型不一定标成 JSON，放宽到常见的几种；
            // 不是本模块的备份会在读概要时被拒，并提示用户。
            val opened = runCatching {
                launcher.launch(arrayOf("application/json", "text/*", "application/octet-stream"))
            }.isSuccess
            if (!opened) feedback.show(resources.getString(R.string.config_restore_picker_failed))
        }
    }
}

/** 恢复配置会覆盖当前设置：列出备份概要，确认后才写入。 */
@Composable
internal fun RestorePreferencesDialog(request: RestoreRequest, onConfirm: (Uri) -> Unit) {
    val pending = request.pending
    AppDialog(
        show = pending?.active == true,
        title = stringResource(R.string.config_restore_confirm_title),
        summary = request.info?.let { info ->
            stringResource(
                R.string.config_restore_confirm_summary,
                info.exportedAt ?: "-",
                info.keyCount,
                info.appVersion ?: "-",
            )
        },
        onDismissRequest = { pending?.cancel() },
        onDismissFinished = { if (request.pending === pending) request.clear() }
    ) {
        DialogButtonRow(
            secondaryText = stringResource(R.string.common_cancel),
            onSecondary = { pending?.cancel() },
            primaryText = stringResource(R.string.config_restore_confirm_action),
            primaryRole = GlassDialogButtonRole.Destructive,
            onPrimary = { pending?.confirm(onConfirm) }
        )
    }
}
