package hook.HyperBackscreen.common;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.Set;

/**
 * 自动投放的纯逻辑：候选判定、停留计时与冷却。
 *
 * <p>只看包名、名单、充电与时间，不碰系统服务，方便单独测试。
 */
public final class AutoCastPolicy {
    /** 名单应用在主屏连续停留这么久才自动投放。 */
    public static final long DWELL_MS = 2_000L;
    /** 投放后（以及任务离开背屏后）这段时间内不再自动投放同一个应用。 */
    public static final long COOLDOWN_MS = 30_000L;
    /** system_server 里的轮询周期。 */
    public static final long TICK_MS = 2_000L;

    private AutoCastPolicy() {
    }

    /**
     * 主屏前台包名是否值得开始（或继续）计算停留时间：必须在名单里、不在投放排除名单里，
     * 并且满足「仅充电」条件。返回 false 时停留计时清零。
     */
    public static boolean isCandidate(@Nullable String packageName, @NonNull Set<String> packages,
                                      boolean chargingOnly, boolean charging) {
        if (packageName == null || packageName.isEmpty()) return false;
        if (!packages.contains(packageName)) return false;
        if (RearCastPolicy.isExcludedPackage(packageName)) return false;
        return !chargingOnly || charging;
    }

    /** 从 [sinceMs] 开始停留是否已经够 [DWELL_MS]；[sinceMs] 为 0 表示还没开始计时。 */
    public static boolean dwellReached(long sinceMs, long nowMs) {
        return sinceMs > 0L && nowMs - sinceMs >= DWELL_MS;
    }

    /** 同一个包是否还在冷却期。 */
    public static boolean inCooldown(@Nullable String packageName, @Nullable String lastPackage,
                                     long lastAttemptMs, long nowMs) {
        if (packageName == null || lastPackage == null || !packageName.equals(lastPackage)) return false;
        if (lastAttemptMs <= 0L) return false;
        return nowMs - lastAttemptMs < COOLDOWN_MS;
    }
}
