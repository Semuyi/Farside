package hook.HyperBackscreen.ui.function

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.key
import top.yukonga.miuix.kmp.basic.TextButton
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import hook.HyperBackscreen.R
import hook.HyperBackscreen.bridge.PrefsBridge
import hook.HyperBackscreen.common.Constants
import hook.HyperBackscreen.common.RearWidgetList
import hook.HyperBackscreen.ui.components.CardBlock
import hook.HyperBackscreen.ui.components.SectionTitle
import hook.HyperBackscreen.ui.components.DetailPageScaffold
import hook.HyperBackscreen.ui.components.TopBarSearchField
import hook.HyperBackscreen.ui.theme.HomeUiTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.symbol.rememberSymbolPainter
import hook.HyperBackscreen.ui.search.SearchTarget
import hook.HyperBackscreen.ui.search.searchAnchor
import top.yukonga.miuix.kmp.preference.ArrowPreference
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.utils.PressFeedbackType

/**
 * 背屏小部件的选择状态。两个页面和功能页入口共用一份；改动立即写模块偏好，
 * 并广播给背屏中心（[Constants.ACTION_SYNC_REAR_WIDGETS]），背屏页面列表马上跟着变，不用重启。
 */
internal object RearWidgetSelection {
    private val state = MutableStateFlow<List<String>?>(null)

    fun flow(context: Context): StateFlow<List<String>?> {
        if (state.value == null) state.value = RearWidgetList.parse(PrefsBridge.readRearAppWidgetsForUi(context))
        return state
    }

    fun add(context: Context, component: ComponentName): Boolean {
        val current = flow(context).value.orEmpty()
        val flat = component.flattenToString()
        if (flat in current || current.size >= RearWidgetList.MAX_WIDGETS) return false
        save(context, current + flat)
        return true
    }

    fun remove(context: Context, flat: String) {
        save(context, flow(context).value.orEmpty() - flat)
    }

    /** 恢复配置后：按偏好里的新值刷新本地状态并通知背屏中心。 */
    fun reload(context: Context) {
        save(context, RearWidgetList.parse(PrefsBridge.readRearAppWidgetsForUi(context)))
    }

    private fun save(context: Context, next: List<String>) {
        val encoded = RearWidgetList.encode(next)
        state.value = RearWidgetList.parse(encoded)
        PrefsBridge.writeRearAppWidgetsFromUi(context, encoded)
    }
}

/** 一个可选的小部件。尺寸按桌面格子估算，只用于展示和「适合背屏」提示。 */
private class WidgetOption(
    val component: ComponentName,
    val label: String,
    val appLabel: String,
    val cellsWide: Int,
    val cellsHigh: Int,
    val preview: ImageBitmap?,
) {
    /** 背屏卡片是横的、不到 220dp 高：两格高以内、宽不小于高的小部件缩小后最清楚。 */
    val fitsRear: Boolean get() = cellsHigh <= 2 && cellsWide >= cellsHigh
}

private const val PREVIEW_SIZE_PX = 144

private data class WidgetCatalog(
    val options: List<WidgetOption> = emptyList(),
    val unavailable: Set<String> = emptySet(),
    val uninstalled: Set<String> = emptySet(),
    val failed: Boolean = false,
)

internal fun widgetSourceLabel(label: String, packageName: String, ambiguous: Boolean): String =
    if (ambiguous) "$label · $packageName" else label

private fun loadOptions(context: Context, wanted: Set<String>?): WidgetCatalog {
    if (wanted != null && wanted.isEmpty()) return WidgetCatalog()
    val pm = context.packageManager
    val density = context.resources.displayMetrics.density
    val providers = try {
        AppWidgetManager.getInstance(context).installedProviders
    } catch (_: RuntimeException) {
        return WidgetCatalog(failed = true)
    }
    val unavailable = mutableSetOf<String>()
    val uninstalled = mutableSetOf<String>()
    val options = providers.mapNotNull { info ->
            val component = info.provider ?: return@mapNotNull null
            val flat = component.flattenToString()
            if (wanted != null && flat !in wanted) return@mapNotNull null
            if (wanted == null && !canPlaceOnRear(info)) return@mapNotNull null
            try {
                val appLabel = pm.getApplicationLabel(pm.getApplicationInfo(info.provider.packageName, 0)).toString()
                val drawable = runCatching { info.loadPreviewImage(context, 0) ?: info.loadIcon(context, 0) }.getOrNull()
                WidgetOption(
                    component = component,
                    label = info.loadLabel(pm),
                    appLabel = appLabel,
                    cellsWide = cells(info.targetCellWidth, info.minWidth / density),
                    cellsHigh = cells(info.targetCellHeight, info.minHeight / density),
                    preview = drawable?.let { scaledBitmap(it) },
                )
            } catch (_: Exception) {
                unavailable.add(flat)
                null
            }
        }
        .distinctBy { it.component }
        .sortedWith(compareBy({ it.appLabel }, { it.label }))
    val found = options.mapTo(hashSetOf()) { it.component.flattenToString() }
    for (flat in wanted.orEmpty() - found - unavailable) {
        val component = ComponentName.unflattenFromString(flat)
        try {
            if (component != null) pm.getApplicationInfo(component.packageName, 0)
            unavailable.add(flat)
        } catch (_: PackageManager.NameNotFoundException) {
            uninstalled.add(flat)
        } catch (_: RuntimeException) {
            unavailable.add(flat)
        }
    }
    return WidgetCatalog(options, unavailable, uninstalled)
}

@Composable
private fun widgetCatalog(wanted: Set<String>?, attempt: Int): WidgetCatalog? {
    val context = LocalContext.current
    return key(context, wanted, attempt) {
        val result by produceState<WidgetCatalog?>(null) {
            value = withContext(Dispatchers.IO) { loadOptions(context, wanted) }
        }
        result
    }
}

@Composable
private fun WidgetRetry(catalog: WidgetCatalog, retry: () -> Unit) {
    BasicComponent(
        summary = stringResource(if (catalog.failed) R.string.rear_widgets_failed else R.string.rear_widgets_partial),
        endActions = { TextButton(text = stringResource(R.string.common_retry), onClick = retry) },
    )
}

private fun cells(target: Int, minDp: Float): Int =
    if (target > 0) target else ((minDp + 30f) / 70f).toInt().coerceAtLeast(1)

private fun scaledBitmap(drawable: Drawable): ImageBitmap? = runCatching {
    val w = drawable.intrinsicWidth.takeIf { it > 0 } ?: PREVIEW_SIZE_PX
    val h = drawable.intrinsicHeight.takeIf { it > 0 } ?: PREVIEW_SIZE_PX
    val scale = PREVIEW_SIZE_PX.toFloat() / maxOf(w, h)
    drawable.toBitmap(
        (w * scale).toInt().coerceAtLeast(1),
        (h * scale).toInt().coerceAtLeast(1)
    ).asImageBitmap()
}.getOrNull()

/**
 * 选择页提供能够直接绑定并显示的部件，包括声明了「配置可选」的部件。
 */
private fun canPlaceOnRear(info: AppWidgetProviderInfo): Boolean =
    info.configure == null || info.widgetFeatures and AppWidgetProviderInfo.WIDGET_FEATURE_CONFIGURATION_OPTIONAL != 0

/** 按小部件名、应用名或包名搜索，忽略大小写；空查询返回全部。 */
private fun filterOptions(options: List<WidgetOption>, query: String): List<WidgetOption> {
    val keyword = query.trim()
    if (keyword.isEmpty()) return options
    return options.filter {
        it.label.contains(keyword, ignoreCase = true)
            || it.appLabel.contains(keyword, ignoreCase = true)
            || it.component.packageName.contains(keyword, ignoreCase = true)
    }
}

@Composable
private fun WidgetPreview(bitmap: ImageBitmap?) {
    if (bitmap == null) return
    Image(
        bitmap = bitmap,
        contentDescription = null,
        modifier = Modifier.size(44.dp).clip(RoundedCornerShape(HomeUiTokens.CornerSmall))
    )
}

@Composable
internal fun RearWidgetSettings(onAddClick: () -> Unit) {
    val context = LocalContext.current
    val selected by remember(context) { RearWidgetSelection.flow(context) }.collectAsState()
    val current = selected.orEmpty()
    var attempt by remember { mutableIntStateOf(0) }
    val catalog = widgetCatalog(current.toSet(), attempt)
    val options = catalog?.options?.associateBy { it.component.flattenToString() }
    SectionTitle(
        text = stringResource(R.string.rear_widgets_title),
        modifier = Modifier.searchAnchor(SearchTarget.REAR_WIDGETS),
    )
    CardBlock(pressFeedbackType = PressFeedbackType.None) {
        if (current.isEmpty()) {
            BasicComponent(summary = stringResource(R.string.rear_widgets_empty))
        } else if (catalog != null && (catalog.failed || catalog.unavailable.isNotEmpty())) {
            WidgetRetry(catalog) { attempt++ }
        }
        current.forEach { flat ->
            val option = options?.get(flat)
            BasicComponent(
                title = option?.label ?: flat.substringAfterLast('.'),
                summary = option?.let { sizeSummary(it) }
                    ?: when {
                        catalog == null -> stringResource(R.string.rear_widgets_loading)
                        flat in catalog.uninstalled -> stringResource(R.string.rear_widgets_uninstalled)
                        else -> stringResource(R.string.rear_widgets_unavailable)
                    },
                startAction = { WidgetPreview(option?.preview) },
                endActions = {
                    // 卡片是不透明底，行尾操作用 miuix 普通 IconButton。
                    IconButton(onClick = { RearWidgetSelection.remove(context, flat) }) {
                        Icon(
                            painter = rememberSymbolPainter(MiuixIcons.Symbol.Delete),
                            contentDescription = stringResource(R.string.rear_widgets_remove),
                            tint = MiuixTheme.colorScheme.onSurfaceVariantActions
                        )
                    }
                }
            )
        }
        if (current.size < RearWidgetList.MAX_WIDGETS) {
            ArrowPreference(
                title = stringResource(R.string.rear_widgets_add),
                onClick = onAddClick
            )
        }
    }
    BasicComponent(
        summary = stringResource(R.string.rear_widgets_hint, RearWidgetList.MAX_WIDGETS)
    )
}

@Composable
private fun sizeSummary(option: WidgetOption): String =
    stringResource(R.string.rear_widgets_option_summary, option.appLabel, option.cellsWide, option.cellsHigh)

/** 选择页：按应用分组列出能放上背屏的小部件，点一个就添加并返回。 */
@Composable
internal fun RearWidgetPickerPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val selected by remember(context) { RearWidgetSelection.flow(context) }.collectAsState()
    var attempt by remember { mutableIntStateOf(0) }
    val catalog = widgetCatalog(null, attempt)
    val options = catalog?.options
    val queryState = rememberTextFieldState()
    val query = queryState.text.toString()
    val groups = remember(options, query) {
        options?.let { all -> filterOptions(all, query).groupBy { it.component.packageName } }
    }
    val duplicates = remember(options) {
        options.orEmpty().groupBy { it.appLabel }.filterValues { entries ->
            entries.map { it.component.packageName }.distinct().size > 1
        }.keys
    }
    DetailPageScaffold(
        title = stringResource(R.string.rear_widgets_add),
        onBack = onBack,
        topSpacing = 0.dp,
        filterKey = query,
        // 搜索框固定在顶栏玻璃里，小部件列表从它下面滑过。
        topBarBottom = {
            TopBarSearchField(
                state = queryState,
                label = stringResource(R.string.rear_widgets_search_hint),
            )
        },
    ) {
        val loaded = groups
        if (loaded == null || catalog == null) {
            item(key = "loading") {
                BasicComponent(summary = stringResource(R.string.rear_widgets_loading))
            }
            return@DetailPageScaffold
        }
        if (catalog.failed || catalog.unavailable.isNotEmpty()) {
            item(key = "retry") { WidgetRetry(catalog) { attempt++ } }
            if (catalog.failed) return@DetailPageScaffold
            items(catalog.unavailable.size, key = { "unavailable_" + catalog.unavailable.elementAt(it) }) { index ->
                BasicComponent(title = catalog.unavailable.elementAt(index),
                    summary = stringResource(R.string.rear_widgets_unavailable))
            }
        }
        if (loaded.isEmpty() && (query.isNotBlank() || catalog.unavailable.isEmpty())) {
            item(key = "empty") {
                BasicComponent(summary = stringResource(R.string.rear_widgets_search_empty))
            }
        }
        loaded.forEach { (app, options) ->
            item(key = "app_$app") {
                val label = options.first().appLabel
                SectionTitle(text = widgetSourceLabel(label, app, label in duplicates))
                CardBlock(pressFeedbackType = PressFeedbackType.None) {
                    options.forEach { option -> key(option.component.flattenToString()) {
                        val flat = option.component.flattenToString()
                        val added = flat in selected.orEmpty()
                        BasicComponent(
                            title = option.label,
                            summary = if (added) stringResource(R.string.rear_widgets_already_added)
                            else stringResource(
                                if (option.fitsRear) R.string.rear_widgets_cells_fit else R.string.rear_widgets_cells,
                                option.cellsWide, option.cellsHigh
                            ),
                            startAction = { WidgetPreview(option.preview) },
                            enabled = !added,
                            onClick = {
                                if (RearWidgetSelection.add(context, option.component)) onBack()
                            }
                        )
                    } }
                }
            }
        }
    }
}
