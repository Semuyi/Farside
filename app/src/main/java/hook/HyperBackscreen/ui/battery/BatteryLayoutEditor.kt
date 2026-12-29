package hook.HyperBackscreen.ui.battery

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import hook.HyperBackscreen.batteryring.BatteryPercentPosition
import hook.HyperBackscreen.batteryring.BatteryRingLayout

internal fun validLayoutValue(text: CharSequence, range: IntRange): Int? =
    text.toString().toIntOrNull()?.takeIf { it in range }

/** 每个滑块独立预览。结束事件可以紧接着数值事件到达。 */
internal class BatteryLayoutEditor(
    initial: BatteryRingLayout,
    val position: BatteryPercentPosition,
    private val save: (BatteryPercentPosition, Map<String, String>) -> Unit,
) {
    private var saved by mutableStateOf(initial)
    private val previews = mutableStateMapOf<BatteryLayoutField, Int>()
    private val versions = mutableMapOf<String, Long>()
    private var active = true
    val draft get() = previews.entries.fold(saved) { layout, (field, value) -> field.write(layout, value) }

    fun preview(field: BatteryLayoutField, value: Int) {
        previews[field] = value.coerceIn(field.rangeFor(position))
    }

    fun finish(field: BatteryLayoutField) {
        previews.remove(field)?.let { apply(field, it) }
    }

    fun apply(field: BatteryLayoutField, value: Int) {
        previews.remove(field)
        commit(field.write(saved, value))
    }

    fun sync(layout: BatteryRingLayout) {
        if (saved == layout) return
        val previous = saved.entries(position).toMap()
        layout.entries(position).forEach { (key, value) ->
            if (previous[key] != value) versions[key] = versions.getOrDefault(key, 0L) + 1
        }
        saved = layout
    }

    fun edit(change: (BatteryRingLayout) -> BatteryRingLayout) {
        commit(change(saved))
    }

    private fun commit(layout: BatteryRingLayout) {
        if (!active || saved == layout) return
        val previous = saved.entries(position).toMap()
        val changes = layout.entries(position).toMap().filter { (key, value) -> previous[key] != value }
        sync(layout)
        if (changes.isNotEmpty()) save(position, changes)
    }

    fun reset(fields: List<BatteryLayoutField>, extra: (BatteryRingLayout) -> BatteryRingLayout): () -> Unit {
        val before = saved.entries(position).toMap()
        fields.forEach(previews::remove)
        commit(fields.fold(extra(saved)) { layout, field -> field.write(layout, field.defaultValueFor(position)) })
        val changed = saved.entries(position).filter { (key, value) -> before[key] != value }
            .associate { (key, _) -> key to versions[key] }
        return {
            val latest = saved.entries(position).toMap()
            val restore = changed.keys.filter { versions[it] == changed[it] }
            if (active && restore.isNotEmpty()) {
                commit(BatteryRingLayout.of(position) { if (it in restore) before[it] else latest[it] })
            }
        }
    }

    fun close() { active = false }
}
