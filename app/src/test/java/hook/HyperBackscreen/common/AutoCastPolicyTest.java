package hook.HyperBackscreen.common;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import org.junit.Test;

public class AutoCastPolicyTest {
    private static final Set<String> LIST = new HashSet<>(Arrays.asList("com.tencent.qqlive", "tv.danmaku.bili"));

    @Test
    public void onlyListedNormalAppsAreCandidates() {
        assertTrue(AutoCastPolicy.isCandidate("com.tencent.qqlive", LIST, false, false));
        assertFalse(AutoCastPolicy.isCandidate("com.tencent.mm", LIST, false, true));
        assertFalse(AutoCastPolicy.isCandidate(null, LIST, false, true));
        assertFalse(AutoCastPolicy.isCandidate("", LIST, false, true));
    }

    @Test
    public void excludedPackagesNeverBecomeCandidates() {
        Set<String> list = new HashSet<>(Arrays.asList(
                Constants.MAIN_LAUNCHER_PACKAGE, Constants.TARGET_PACKAGE, Constants.SYSTEM_UI_PACKAGE));
        for (String pkg : list) {
            assertFalse(pkg, AutoCastPolicy.isCandidate(pkg, list, false, true));
        }
    }

    @Test
    public void chargingOnlyRequiresCharging() {
        assertTrue(AutoCastPolicy.isCandidate("com.tencent.qqlive", LIST, true, true));
        assertFalse(AutoCastPolicy.isCandidate("com.tencent.qqlive", LIST, true, false));
    }

    @Test
    public void dwellNeedsTwoSeconds() {
        assertFalse(AutoCastPolicy.dwellReached(0L, 5_000L));
        assertFalse(AutoCastPolicy.dwellReached(1_000L, 2_999L));
        assertTrue(AutoCastPolicy.dwellReached(1_000L, 3_000L));
        assertTrue(AutoCastPolicy.dwellReached(1_000L, 4_500L));
    }

    @Test
    public void departureRestartsIndependentCooldown() {
        AutoCastPolicy.State state = new AutoCastPolicy.State();
        var a = new RearCastPolicy.TaskEntry(1, "a", 1, 1, true);
        var b = new RearCastPolicy.TaskEntry(2, "b", 1, 1, true);
        state.recordSuccessOrDeparture(a, 0, 1000);
        state.recordSuccessOrDeparture(a, 0, 5000);
        state.recordSuccessOrDeparture(b, 0, 8000);
        assertEquals(25000, state.remaining(a, 0, 1, 10000));
        assertEquals(0, state.remaining(a, 0, 1, 35000));
        assertEquals(3000, state.remaining(b, 0, 2, 35000));
        assertEquals(2000, state.remaining(b, 10, 2, 35000));
    }

    @Test
    public void taskAndFocusChangesRestartDwellAndFailureHasNoCooldown() {
        AutoCastPolicy.State state = new AutoCastPolicy.State();
        var a = new RearCastPolicy.TaskEntry(1, "a", 1, 1, true);
        var other = new RearCastPolicy.TaskEntry(2, "a", 1, 1, true);
        assertFalse(AutoCastPolicy.sameTask(a, other));
        assertFalse(AutoCastPolicy.sameTask(a, new RearCastPolicy.TaskEntry(1, "b", 1, 1, true)));
        assertEquals(2000, state.remaining(a, 0, 1, 1000));
        assertEquals(2000, state.remaining(a, 0, 3, 2999));
        assertEquals(2000, state.remaining(other, 0, 3, 3000));
        assertEquals(0, state.remaining(other, 0, 3, 5000));
        state.interrupt();
        assertEquals(2000, state.remaining(other, 0, 3, 5001));
    }
}
