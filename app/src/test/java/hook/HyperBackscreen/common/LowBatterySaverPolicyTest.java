package hook.HyperBackscreen.common;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class LowBatterySaverPolicyTest {
    @Test
    public void changingThresholdStartsFresh() {
        LowBatterySaverPolicy.State state = new LowBatterySaverPolicy.State();
        assertTrue(state.update(19, false, 20));
        assertFalse(state.update(19, false, 15));
        assertTrue(state.update(15, false, 15));
        assertTrue(state.update(20, false, 15));
        assertFalse(state.update(21, false, 15));
    }

    @Test
    public void scheduledSleepKeepsItsChosenMode() {
        assertFalse(LowBatterySaverPolicy.forceBlackScreen(true, true));
        assertTrue(LowBatterySaverPolicy.forceBlackScreen(true, false));
        assertFalse(LowBatterySaverPolicy.forceBlackScreen(false, false));
    }

    @Test
    public void parseThresholdKeepsOnlyAllowedValues() {
        assertEquals(10, LowBatterySaverPolicy.parseThreshold("10"));
        assertEquals(15, LowBatterySaverPolicy.parseThreshold("15"));
        assertEquals(20, LowBatterySaverPolicy.parseThreshold("20"));
        assertEquals(20, LowBatterySaverPolicy.parseThreshold(" 20 "));
        assertEquals(15, LowBatterySaverPolicy.parseThreshold("18"));
        assertEquals(15, LowBatterySaverPolicy.parseThreshold(""));
        assertEquals(15, LowBatterySaverPolicy.parseThreshold(null));
    }

    @Test
    public void normalizeThresholdWritesDefaultForUnknownValue() {
        assertEquals("15", LowBatterySaverPolicy.normalizeThreshold("18"));
        assertEquals("20", LowBatterySaverPolicy.normalizeThreshold("20"));
    }

    @Test
    public void entersAtOrBelowThreshold() {
        assertTrue(LowBatterySaverPolicy.next(false, 15, false, 15));
        assertTrue(LowBatterySaverPolicy.next(false, 10, false, 15));
        assertFalse(LowBatterySaverPolicy.next(false, 16, false, 15));
    }

    @Test
    public void staysActiveUntilMarginAboveThreshold() {
        // 阈值 15，退出线是 20：20 及以下保持节能，21 才退出。
        assertTrue(LowBatterySaverPolicy.next(true, 20, false, 15));
        assertTrue(LowBatterySaverPolicy.next(true, 18, false, 15));
        assertFalse(LowBatterySaverPolicy.next(true, 21, false, 15));
    }

    @Test
    public void chargingOrUnknownLevelLeavesSaver() {
        assertFalse(LowBatterySaverPolicy.next(true, 10, true, 15));
        assertFalse(LowBatterySaverPolicy.next(false, 10, true, 15));
        assertFalse(LowBatterySaverPolicy.next(true, -1, false, 15));
        assertFalse(LowBatterySaverPolicy.next(false, -1, false, 15));
    }
}
