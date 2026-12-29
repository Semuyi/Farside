package hook.HyperBackscreen.bridge

import hook.HyperBackscreen.batteryring.LensMetric
import hook.HyperBackscreen.common.Constants
import org.junit.Assert.*
import org.junit.Test

class RearFeaturePreferencesTest {
    @Test fun callCompatibilityDefaultsOnAndNotificationsRequireOptIn() {
        assertTrue(PrefRegistry.defaultBoolean(Constants.KEY_FIX_REAR_CALL_BUTTONS))
        assertFalse(PrefRegistry.defaultBoolean(Constants.KEY_REAR_NOTIFICATIONS))
        assertFalse(PrefsBridge.isPanelWritableKey(Constants.KEY_REAR_NOTIFICATIONS))
        assertFalse(PrefsBridge.isPanelWritableKey(Constants.KEY_FIX_REAR_CALL_BUTTONS))
        assertTrue(requireNotNull(PrefRegistry.find(Constants.KEY_REAR_NOTIFICATION_APPS)).privateValue)
    }

    @Test fun presetsAndLensChoicesSurviveBackup() {
        for (key in listOf(Constants.KEY_RING_TOP, Constants.KEY_RING_BOTTOM)) {
            for (metric in LensMetric.entries) {
                assertEquals(metric.key, PrefRegistry.normalizeBackup(key, metric.key))
            }
            assertNull(PrefRegistry.normalizeBackup(key, "unknown"))
        }
        assertEquals("info", PrefRegistry.normalizeBackup(Constants.KEY_BATTERY_RING_STYLE, "info"))
        assertEquals("info", PrefsBridge.normalizePanelStringValue(Constants.KEY_BATTERY_RING_STYLE, "info"))
        assertEquals("1000", PrefRegistry.normalizeBackup(Constants.KEY_RING_STEP_GOAL, "1"))
        assertEquals("50000", PrefRegistry.normalizeBackup(Constants.KEY_RING_STEP_GOAL, "75000"))
        assertNull(PrefRegistry.normalizeBackup(Constants.KEY_RING_VALUES, "2"))
    }
}
