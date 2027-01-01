package hook.HyperBackscreen.common;

/**
 * 低电量自动节能的纯逻辑：阈值解析和状态切换。
 *
 * <p>电量读数来自 system_server 的电源服务，这里只做判断，方便单独测试。
 */
public final class LowBatterySaverPolicy {
    public static final int DEFAULT_THRESHOLD = 15;
    /** 退出节能要比进入阈值高这么多，避免在阈值附近来回跳。 */
    public static final int RECOVERY_MARGIN = 5;
    public static final int[] THRESHOLDS = {10, 15, 20};
    /** 节能时背屏的息屏时间，和系统默认值一样是 10 秒。 */
    public static final long OFF_TIMEOUT_MS = 10_000L;

    private LowBatterySaverPolicy() {
    }

    /** 回差只适用于连续使用同一个阈值的测量。 */
    public static final class State {
        private int previousThreshold;
        private boolean active;

        public boolean update(int level, boolean powered, int threshold) {
            active = next(active && previousThreshold == threshold, level, powered, threshold);
            previousThreshold = threshold;
            return active;
        }
    }

    public static boolean forceBlackScreen(boolean saving, boolean scheduled) {
        return saving && !scheduled;
    }

    /** 只认 10 / 15 / 20，其它值一律回落到默认档。 */
    public static int parseThreshold(String raw) {
        if (raw != null) {
            try {
                int value = Integer.parseInt(raw.trim());
                for (int allowed : THRESHOLDS) {
                    if (allowed == value) return allowed;
                }
            } catch (NumberFormatException ignored) {
                // 走默认档
            }
        }
        return DEFAULT_THRESHOLD;
    }

    public static String normalizeThreshold(String raw) {
        return String.valueOf(parseThreshold(raw));
    }

    /**
     * 计算下一状态。电量未知（负数）或正在充电时退出节能；已经节能时，电量回到
     * 阈值以上 {@link #RECOVERY_MARGIN} 个百分点才退出。
     */
    public static boolean next(boolean active, int batteryLevel, boolean powered, int threshold) {
        if (batteryLevel < 0) return false;
        if (powered) return false;
        if (active) return batteryLevel <= threshold + RECOVERY_MARGIN;
        return batteryLevel <= threshold;
    }
}
