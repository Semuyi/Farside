package hook.HyperBackscreen.batteryring

import hook.HyperBackscreen.common.Constants
import hook.HyperBackscreen.lyric.ProgressAnchor
import java.time.LocalTime
import org.junit.Assert.*
import org.junit.Test

class LensMetricsTest {
    private val data = LensData(LocalTime.of(12, 0), 10_000, 15_000)
    private fun LensData.get(metric: LensMetric) = reading(metric, 8000, 64f)

    @Test fun eachCameraIsIndependentInStorageAndDrawingOrder() {
        val original = BatteryRingLayout.defaultFor(BatteryPercentPosition.RIGHT)
        for (upper in LensMetric.entries) for (lower in LensMetric.entries) {
            val layout = original.copy(
                ringStyle = BatteryRingStyle.INFO,
                lenses = LensSettings(upper, lower, false, 9500),
            )
            val prefs = layout.entries(BatteryPercentPosition.RIGHT).toMap()
            val actual = BatteryRingLayout.of(BatteryPercentPosition.RIGHT, prefs::get)
            assertEquals(layout, actual)
            assertEquals(lower, actual.lenses.metric(0))
            assertEquals(upper, actual.lenses.metric(1))
            assertEquals(listOf(upper, lower).any { it == LensMetric.COUNTDOWN || it == LensMetric.NOTIFICATIONS },
                actual.lenses.needsNotifications)
        }
    }

    @Test fun oldPreferencesAndUnknownMetricsKeepOriginalStyle() {
        for (style in listOf(BatteryRingStyle.TWIN, BatteryRingStyle.CONTOUR)) {
            val prefs = mapOf(Constants.KEY_BATTERY_RING_STYLE to style.prefValue, Constants.KEY_RING_BOTTOM to "unknown")
            val layout = BatteryRingLayout.of(BatteryPercentPosition.OFF, prefs::get)
            assertEquals(style, layout.ringStyle)
            assertEquals(LensSettings(), layout.lenses)
        }
        assertNull(LensMetric.normalized("other"))
        assertNull(LensSettings.normalizedGoal("NaN"))
        assertEquals("1000", LensSettings.normalizedGoal("-1"))
        assertEquals("50000", LensSettings.normalizedGoal("65000"))
    }

    @Test fun timeAndBatteryUseCompleteCircles() {
        assertEquals(LensReading(0.5f, "12:00"), data.get(LensMetric.DAY))
        assertEquals(LensReading(0f, "00:00"), data.get(LensMetric.HOUR))
        assertEquals(LensReading(0.5f, "30:00"), data.copy(time = LocalTime.of(14, 30)).get(LensMetric.HOUR))
        assertEquals(LensReading(0.64f, "64%"), data.get(LensMetric.BATTERY))
    }

    @Test fun progressRespectsPlaybackSpeedPositionAndPause() {
        val anchor = ProgressAnchor(2000L, 2f, 11000L, true)
        fun music(a: ProgressAnchor) = data.copy(song = SongProgress(a, 20000L)).get(LensMetric.MUSIC)
        assertEquals(LensReading(0.5f, "50%"), music(anchor))
        assertEquals(LensReading(0.1f, "10%"), music(anchor.copy(playing = false)))
        assertEquals(LensReading(1f, "100%"), music(anchor.copy(position = 18000)))
        assertEquals(LensReading.Unavailable, music(anchor.copy(position = -1)))
    }

    @Test fun completedGoalsAndExtraNotificationsKeepActualCount() {
        assertEquals(LensReading(1f, "12500"), data.copy(steps = 12500).get(LensMetric.STEPS))
        assertEquals(LensReading(0.25f, "2000"), data.copy(steps = 2000).get(LensMetric.STEPS))
        assertEquals(LensReading(1f, "13"), data.copy(notifications = 13).get(LensMetric.NOTIFICATIONS))
        assertEquals(LensReading(0f, "0"), data.copy(notifications = 0).get(LensMetric.NOTIFICATIONS))
    }

    @Test fun usbMicrovoltsAndBatteryMillivoltsAreIndependent() {
        assertEquals(2.488f, requireNotNull(usbInputWatts(1, 500000, 4976000)), 0.001f)
        assertEquals(19f, requireNotNull(chargingWatts(5000000, 3800)), 0.001f)
        assertNull(chargingWatts(-192000, 3785))
        assertNull(chargingWatts(Int.MIN_VALUE, 3785))
        assertNull(chargingWatts(5_000_000, 3_800_000))
        assertNull(usbInputWatts(0, 1000000, 5000000))
        assertNull(usbInputWatts(1, 1000000, 5000))
        assertNull(usbInputWatts(1, 20000000, 50000000))
        val both = data.copy(power = 19f, usbPower = 120f)
        assertEquals(LensReading(0.19f, "19.0W"), both.get(LensMetric.POWER))
        assertEquals(LensReading(1f, "120.0W"), both.get(LensMetric.USB_POWER))
    }

    @Test fun negativeChargingCurrentFromPopsicleExcludesDischargeAndUnsupportedValues() {
        fun watts(current: Int) = chargingWatts(current, 3977, negativeWhenCharging = true)
        assertEquals(3.372496f, requireNotNull(watts(-848000)), 0.00001f)
        assertNull(watts(848000))
        assertNull(watts(0))
        assertNull(watts(Int.MIN_VALUE))
        assertNull(usbInputWatts(1, 0, 4826000))
    }

    @Test fun shortPowerGapsExpireFromLastValidSampleAndDisconnectClearsImmediately() {
        val sample = PowerSample()
        sample.update(0f, 0L)
        assertNull(sample.value(0L))
        sample.update(5.76f, 1000L)
        sample.update(0f, 2000L)
        sample.update(null, 3000L)
        sample.update(Float.NaN, 3500L)
        assertEquals(5.76f, sample.value(3999L))
        assertNull(sample.value(4000L))
        sample.update(5.91f, 4100L)
        assertEquals(5.91f, sample.value(4100L))
        sample.clear()
        assertNull(sample.value(4101L))
    }

    @Test fun powerSamplingKeepsUsbSessionAcrossAodIntervals() {
        assertEquals(1000L, PowerSampling.intervalMs(false))
        assertEquals(10_000L, PowerSampling.intervalMs(true))
        assertTrue(PowerSampling.USB_IDLE_SECONDS * 1000 > PowerSampling.intervalMs(true))
    }

    @Test fun aodPowerSurvivesMissedSamplesAndExpiresAfterThreePeriods() {
        val sample = PowerSample()
        sample.update(5.76f, 0L, aod = true)
        sample.update(null, 10_000L, aod = true)
        sample.update(0f, 20_000L, aod = true)
        assertEquals(5.76f, sample.value(29_999L))
        assertNull(sample.value(30_000L))
        sample.onWake(31_000L)
        assertNull(sample.value(31_000L))
    }

    @Test fun wakingKeepsTheReadingUntilRefreshWithAnAwakeTimeLimit() {
        val sample = PowerSample()
        sample.update(5.76f, 0L, aod = true)
        sample.onWake(8500L)
        assertEquals(5.76f, sample.value(8500L))
        assertNull(sample.value(11_500L))
        sample.update(5.91f, 12_000L, aod = true)
        sample.onWake(18_000L)
        sample.update(4.01f, 18_010L)
        assertEquals(4.01f, sample.value(18_010L))
    }

    @Test fun powerShowsSmallChangesAtLowLoadAndDistinguishesMissingSamples() {
        fun usb(microVolts: Int) = data.copy(usbPower = usbInputWatts(1, 1194000, microVolts)).get(LensMetric.USB_POWER)
        assertEquals("5.75W", usb(4819000).text)
        assertEquals("5.76W", usb(4827000).text)
        assertEquals("<0.01W", data.copy(power = 0.003f).get(LensMetric.POWER).text)
        assertEquals("10.0W", data.copy(power = 9.999f).get(LensMetric.POWER).text)
        assertEquals(LensReading.Unavailable, data.copy(power = 0f).get(LensMetric.POWER))
        assertEquals(LensReading.Unavailable, data.copy(usbPower = 0f).get(LensMetric.USB_POWER))
    }

    @Test fun countdownRoundsUpAndExpires() {
        val timer = RingCountdown(1000L, 121000L)
        assertEquals(LensReading(0.5f, "1:00"), timer.reading(61000))
        assertEquals("0:01", timer.reading(120999).text)
        assertEquals(LensReading.Unavailable, timer.reading(121000))
        assertEquals(LensReading.Unavailable, timer.reading(900))
        assertEquals("1h01", RingCountdown(1000L, 3661000L).reading(1000).text)
    }

    @Test fun unavailableReadingsAreDistinctFromZero() {
        for (metric in LensMetric.entries - setOf(LensMetric.DAY, LensMetric.HOUR, LensMetric.BATTERY)) {
            assertEquals(metric.key, LensReading.Unavailable, data.get(metric))
        }
        assertEquals(LensReading.Unavailable, data.copy(usbPower = Float.NaN).get(LensMetric.USB_POWER))
    }
}
