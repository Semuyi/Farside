package hook.HyperBackscreen.ui.battery

import hook.HyperBackscreen.batteryring.BatteryPercentPosition
import hook.HyperBackscreen.batteryring.BatteryRingLayout
import hook.HyperBackscreen.batteryring.BatteryRingStyle
import hook.HyperBackscreen.batteryring.LensSettings
import hook.HyperBackscreen.ui.battery.BatteryLayoutField.*
import org.junit.Assert.*
import org.junit.Test

class BatteryLayoutEditorTest {
    private val position = BatteryPercentPosition.RIGHT
    private val initial = BatteryRingLayout.defaultFor(position)

    @Test fun allNumericControlsCommitTheImmediatePreviewAndReadBackOneKey() {
        val fields = BatteryLayoutField.entries.filter { !it.toggle && it.choices == null }
        assertEquals(8, fields.size)
        for (field in fields) {
            val writes = mutableListOf<Map<String, String>>()
            val editor = BatteryLayoutEditor(initial, position) { _, changes -> writes.add(changes) }
            val target = if (field == RING_SCALE) 108 else field.rangeFor(position).last
            editor.preview(field, target)
            assertEquals(target, field.read(editor.draft))
            assertTrue(writes.isEmpty())
            editor.finish(field)
            editor.finish(field)
            val delta = writes.single()
            assertEquals(1, delta.size)
            val stored = initial.entries(position).toMap() + delta
            assertEquals(editor.draft, BatteryRingLayout.of(position, stored::get))
        }
    }

    @Test fun dragEndAndInterruptionKeepEachLatestValueSeparate() {
        val writes = mutableListOf<Map<String, String>>()
        val editor = BatteryLayoutEditor(initial, position) { _, changes -> writes.add(changes) }
        editor.preview(RING_SCALE, 104)
        editor.preview(PERCENT_TEXT_SIZE, 44)
        editor.preview(RING_SCALE, 108)
        editor.finish(RING_SCALE)
        assertEquals(listOf("108"), writes.single().values.toList())
        editor.sync(initial.copy(ringScalePercent = 108, ringStrokeWidth = 16))
        editor.finish(PERCENT_TEXT_SIZE)
        assertEquals(listOf("44"), writes.last().values.toList())
        assertEquals(16, editor.draft.ringStrokeWidth)
        editor.preview(RING_SCALE, 108)
        editor.finish(RING_SCALE)
        assertEquals(2, writes.size)
    }

    @Test fun undoPreservesOtherGroupsAndSubsequentEditsEvenAtDefault() {
        val original = initial.copy(percentTextSize = 44, percentOffsetYPercent = 20)
        val editor = BatteryLayoutEditor(original, position) { _, _ -> }
        val undo = editor.reset(listOf(PERCENT_TEXT_SIZE, PERCENT_Y)) { it }
        assertEquals(38, editor.draft.percentTextSize)
        editor.apply(RING_SCALE, 108)
        editor.apply(PERCENT_Y, 10)
        editor.apply(PERCENT_Y, 0)
        undo()
        assertEquals(original.copy(ringScalePercent = 108, percentOffsetYPercent = 0), editor.draft)
    }

    @Test fun undoRestoresOnlyUneditedLensOptions() {
        val original = initial.copy(ringStyle = BatteryRingStyle.INFO,
            lenses = LensSettings(showValues = false, stepGoal = 12000))
        val editor = BatteryLayoutEditor(original, position) { _, _ -> }
        val undo = editor.reset(emptyList()) { initial }
        editor.edit { it.copy(lenses = it.lenses.copy(stepGoal = 6000)) }
        undo()
        assertEquals(original.copy(lenses = original.lenses.copy(stepGoal = 6000)), editor.draft)
    }

    @Test fun closingEditorEndsUndo() {
        val editor = BatteryLayoutEditor(initial.copy(percentTextSize = 44), position) { _, _ -> }
        val undo = editor.reset(listOf(PERCENT_TEXT_SIZE)) { it }
        editor.close()
        undo()
        assertEquals(initial, editor.draft)
    }

    @Test fun exactInputRequiresAnIntegerInTheCurrentRange() {
        val range = PERCENT_X.rangeFor(BatteryPercentPosition.LEFT)
        for (value in listOf("", "-", "1", "-21", "0.5", "999999999999")) {
            assertNull(validLayoutValue(value, range))
        }
        assertEquals(-20, validLayoutValue("-20", range))
        assertEquals(0, validLayoutValue("0", range))
    }
}
