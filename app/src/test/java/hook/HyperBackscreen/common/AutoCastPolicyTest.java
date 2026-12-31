package hook.HyperBackscreen.common;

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
    public void cooldownAppliesOnlyToSamePackageWithinThirtySeconds() {
        assertTrue(AutoCastPolicy.inCooldown("com.tencent.qqlive", "com.tencent.qqlive", 10_000L, 39_999L));
        assertFalse(AutoCastPolicy.inCooldown("com.tencent.qqlive", "com.tencent.qqlive", 10_000L, 40_000L));
        assertFalse(AutoCastPolicy.inCooldown("tv.danmaku.bili", "com.tencent.qqlive", 10_000L, 12_000L));
        assertFalse(AutoCastPolicy.inCooldown("com.tencent.qqlive", null, 10_000L, 12_000L));
        assertFalse(AutoCastPolicy.inCooldown(null, "com.tencent.qqlive", 10_000L, 12_000L));
    }
}
