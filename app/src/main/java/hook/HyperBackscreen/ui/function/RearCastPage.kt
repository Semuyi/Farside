package hook.HyperBackscreen.ui.function

import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import hook.HyperBackscreen.R
import hook.HyperBackscreen.bridge.PrefsBridge
import hook.HyperBackscreen.common.PackageListCodec
import hook.HyperBackscreen.ui.search.SearchTarget
import hook.HyperBackscreen.ui.search.searchAnchor
import hook.HyperBackscreen.ui.components.AnimatedPreferenceVisibility
import hook.HyperBackscreen.ui.components.CardBlock
import hook.HyperBackscreen.ui.components.LocalUiFeedback
import hook.HyperBackscreen.ui.components.SectionTitle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.preference.SwitchPreference
import top.yukonga.miuix.kmp.utils.PressFeedbackType

internal fun LazyListScope.rearCastSettings(
    autoCastEnabled: Boolean,
    autoCastOnlyCharging: Boolean,
    autoCastPackages: String,
    onAutoCastEnabledChange: (Boolean) -> Unit,
    onAutoCastOnlyChargingChange: (Boolean) -> Unit,
    onAutoCastPackagesClick: () -> Unit,
) {
    item(key = "cast_usage") {
        val context = LocalContext.current
        val resources = LocalResources.current
        val feedback = LocalUiFeedback.current
        val scope = rememberCoroutineScope()
        var sleepMain by remember { mutableStateOf(PrefsBridge.readRearCastSleepMainForUi(context)) }

        SectionTitle(
            text = stringResource(R.string.rear_cast_title),
            modifier = Modifier.searchAnchor(SearchTarget.REAR_CAST),
        )
        CardBlock(pressFeedbackType = PressFeedbackType.None) {
            BasicComponent(
                title = stringResource(R.string.rear_cast_tile_usage_title),
                summary = stringResource(R.string.rear_cast_tile_usage_summary)
            )
            BasicComponent(
                title = stringResource(R.string.rear_cast_panel_usage_title),
                summary = stringResource(R.string.rear_cast_panel_usage_summary)
            )
            SwitchPreference(
                modifier = Modifier.searchAnchor(SearchTarget.CAST_SLEEP_MAIN),
                checked = sleepMain,
                onCheckedChange = { enabled ->
                    sleepMain = enabled
                    scope.launch {
                        val synced = withContext(Dispatchers.IO) {
                            PrefsBridge.writeRearCastSleepMainFromUi(context, enabled)
                        }
                        if (!synced) feedback?.show(resources.getString(R.string.rear_desktop_density_pending))
                    }
                },
                title = stringResource(R.string.rear_cast_sleep_main_title),
                summary = stringResource(R.string.rear_cast_sleep_main_summary)
            )
            SwitchPreference(
                modifier = Modifier.searchAnchor(SearchTarget.AUTO_CAST),
                checked = autoCastEnabled,
                onCheckedChange = onAutoCastEnabledChange,
                title = stringResource(R.string.auto_cast_title),
                summary = stringResource(R.string.auto_cast_summary)
            )
            AnimatedPreferenceVisibility(visible = autoCastEnabled) {
                SwitchPreference(
                    checked = autoCastOnlyCharging,
                    onCheckedChange = onAutoCastOnlyChargingChange,
                    title = stringResource(R.string.auto_cast_charging_only_title),
                    summary = stringResource(R.string.auto_cast_charging_only_summary)
                )
                val packages = PackageListCodec.parse(autoCastPackages)
                ArrowPreference(
                    title = stringResource(R.string.auto_cast_packages_title),
                    summary = if (packages.isEmpty()) stringResource(R.string.auto_cast_packages_empty)
                    else stringResource(R.string.auto_cast_packages_chosen, packages.size),
                    onClick = onAutoCastPackagesClick
                )
            }
        }
    }
}
