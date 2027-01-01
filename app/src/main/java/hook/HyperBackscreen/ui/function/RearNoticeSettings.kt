package hook.HyperBackscreen.ui.function

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import hook.HyperBackscreen.BuildConfig
import hook.HyperBackscreen.R
import hook.HyperBackscreen.bridge.RearNoticeListener
import hook.HyperBackscreen.bridge.RearPanelData
import hook.HyperBackscreen.common.Constants
import hook.HyperBackscreen.common.PackageListCodec
import hook.HyperBackscreen.ui.components.CardBlock
import hook.HyperBackscreen.ui.components.LocalUiFeedback
import hook.HyperBackscreen.ui.search.SearchTarget
import hook.HyperBackscreen.ui.search.searchAnchor
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.utils.PressFeedbackType

@Composable
internal fun RearNoticeSettings(
    enabled: Boolean, change: (Boolean) -> Unit, packages: String, chooseApps: () -> Unit,
) {
    val selected = remember(packages) { PackageListCodec.parse(packages) }
    CardBlock(pressFeedbackType = PressFeedbackType.None) {
        SwitchPreference(
            modifier = Modifier.searchAnchor(SearchTarget.NOTIFICATIONS),
            title = stringResource(R.string.rear_notice_title),
            summary = stringResource(R.string.rear_notice_summary),
            checked = enabled, onCheckedChange = change,
        )
        if (enabled) {
            NoticeAccessRow()
            val context = LocalContext.current
            val feedback = LocalUiFeedback.current
            val failed = stringResource(R.string.activity_open_failed)
            ArrowPreference(
                title = stringResource(R.string.rear_notice_autostart),
                summary = stringResource(R.string.rear_notice_autostart_summary),
                onClick = {
                    runCatching {
                        context.startActivity(Intent("miui.intent.action.OP_AUTO_START")
                            .setPackage("com.miui.securitycenter"))
                    }.onFailure { feedback?.show(failed) }
                },
            )
            ArrowPreference(
                title = stringResource(R.string.rear_notice_apps),
                summary = if (selected.isEmpty()) stringResource(R.string.rear_notice_all)
                    else stringResource(R.string.rear_notice_selected, selected.size),
                onClick = chooseApps,
            )
            DemoRow(selected)
        }
    }
}

@Composable
private fun OnResume(check: () -> Unit) {
    val owner = LocalLifecycleOwner.current
    val latest by androidx.compose.runtime.rememberUpdatedState(check)
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) latest() }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
}

@Composable
internal fun NoticeAccessRow() {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(RearNoticeListener.granted(context)) }
    OnResume { granted = RearNoticeListener.granted(context) }
    ArrowPreference(
        title = stringResource(R.string.rear_notice_access),
        summary = stringResource(if (granted) R.string.rear_access_granted else R.string.rear_notice_request),
        onClick = {
            val service = ComponentName(context, RearNoticeListener::class.java)
            val detail = Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, service.flattenToString())
            runCatching { context.startActivity(detail) }.recoverCatching {
                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
        }
    )
}

@Composable
internal fun MotionAccessRow() {
    val context = LocalContext.current
    val permission = Manifest.permission.ACTIVITY_RECOGNITION
    fun allowed() = context.checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED
    var granted by remember { mutableStateOf(allowed()) }
    var requested by remember { mutableStateOf(false) }
    fun updatePermission(value: Boolean) {
        if (granted == value) return
        granted = value
        context.sendBroadcast(Intent(RearPanelData.MOTION_CHANGED).setPackage(Constants.TARGET_PACKAGE))
    }
    OnResume { updatePermission(allowed()) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        updatePermission(it)
        requested = true
    }
    ArrowPreference(
        title = stringResource(R.string.ring_motion_access),
        summary = stringResource(when {
            granted -> R.string.rear_access_granted
            requested -> R.string.rear_access_settings
            else -> R.string.ring_motion_request
        }),
        onClick = {
            if (granted || requested) {
                runCatching { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    "package:${context.packageName}".toUri())) }
            } else request.launch(permission)
        },
    )
}

@Composable
private fun DemoRow(selected: Set<String>) {
    val context = LocalContext.current
    val feedback = LocalUiFeedback.current
    val successText = stringResource(R.string.rear_notice_demo_sent)
    val failureText = stringResource(R.string.rear_notice_demo_fail)
    val missingAccess = stringResource(R.string.rear_notice_request)
    val filtered = stringResource(R.string.rear_notice_demo_filtered)
    fun post() {
        val success = RearNoticeDemoReceiver.post(context, false)
        feedback?.show(if (success) successText else failureText)
    }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        if (it) post() else feedback?.show(failureText)
    }
    ArrowPreference(
        title = stringResource(R.string.rear_notice_demo),
        summary = stringResource(R.string.rear_notice_demo_summary),
        onClick = {
            when {
                !RearNoticeListener.granted(context) -> feedback?.show(missingAccess)
                selected.isNotEmpty() && context.packageName !in selected -> feedback?.show(filtered)
                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED ->
                    request.launch(Manifest.permission.POST_NOTIFICATIONS)
                else -> post()
            }
        },
    )
}

/** 本机演示只反映回复是否送达，回复文字既不显示也不保存。 */
class RearNoticeDemoReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION && !RemoteInput.getResultsFromIntent(intent)?.getCharSequence("reply").isNullOrBlank()) {
            val updated = post(context, true)
            if (BuildConfig.DEBUG) Log.d(Constants.LOG_TAG, "Notice panel: local reply received, updated=$updated")
        }
    }

    companion object {
        private const val ACTION = Constants.MODULE_PACKAGE + ".action.REAR_DEMO_REPLY"
        private const val CHANNEL = "rear_notice_demo"
        private const val ID = 0x4E46

        fun post(context: Context, answered: Boolean): Boolean = runCatching {
            val manager = context.getSystemService(NotificationManager::class.java)
            if (context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED ||
                !manager.areNotificationsEnabled()) return false
            val name = context.getString(R.string.rear_notice_title)
            manager.createNotificationChannel(NotificationChannel(CHANNEL, name, NotificationManager.IMPORTANCE_DEFAULT))
            if (manager.getNotificationChannel(CHANNEL)?.importance == NotificationManager.IMPORTANCE_NONE) return false
            val builder = Notification.Builder(context, CHANNEL).setSmallIcon(R.drawable.ic_tile_rear_cast)
                .setContentTitle(name).setOnlyAlertOnce(true).setCategory(Notification.CATEGORY_MESSAGE)
                .setContentText(context.getString(if (answered) R.string.rear_notice_demo_answer else R.string.rear_notice_demo_body))
                .setTimeoutAfter(120000L)
            if (!answered) {
                val action = PendingIntent.getBroadcast(context, ID,
                    Intent(context, RearNoticeDemoReceiver::class.java).setAction(ACTION),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
                builder.setWhen(System.currentTimeMillis() + 120000L).setUsesChronometer(true).setChronometerCountDown(true)
                    .addAction(Notification.Action.Builder(null, context.getString(R.string.panel_notice_reply), action)
                        .setSemanticAction(Notification.Action.SEMANTIC_ACTION_REPLY)
                        .addRemoteInput(RemoteInput.Builder("reply").build()).build())
            }
            manager.notify(ID, builder.build())
            true
        }.getOrDefault(false)
    }
}
