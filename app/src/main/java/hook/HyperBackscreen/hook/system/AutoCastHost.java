package hook.HyperBackscreen.hook.system;

import android.content.Context;
import android.os.BatteryManager;
import android.os.Handler;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.List;
import java.util.Set;

import hook.HyperBackscreen.bridge.PrefsBridge;
import hook.HyperBackscreen.common.AutoCastPolicy;
import hook.HyperBackscreen.common.Constants;
import hook.HyperBackscreen.common.PackageListCodec;
import hook.HyperBackscreen.common.RearCastPolicy;
import hook.HyperBackscreen.hook.ModuleMain;

/**
 * 自动投放到背屏：名单里的应用在主屏前台连续停留 2 秒后，直接调用 {@link RearCastHost} 的投放逻辑。
 *
 * <p>跑在 {@link RearCastHost} 的 HandlerThread 上，每 2 秒看一次主屏最上层的全屏应用任务：
 * 只认名单里的包；背屏上已经有别的应用时不投；同一应用投放后（或从背屏离开后）30 秒内不重复投。
 * 不自动拉回 —— 拉回仍由用户从背屏面板或磁贴触发。
 *
 * <p>所有状态只在这条线程上读写，不需要加锁。整个流程包在 try/catch 里，任何一步失败只让本轮跳过。
 */
final class AutoCastHost {
    private static final String TAG = Constants.LOG_TAG;
    private static final String LABEL = "Auto cast";

    private static volatile boolean started;
    private static ModuleMain module;
    private static Context context;
    private static Handler handler;

    /** 当前正在计时的候选包；null 表示没有。 */
    @Nullable
    private static String candidatePackage;
    private static long candidateSinceMs;
    /** 最近一次投放尝试（成功或失败）的包与时间，用来冷却。 */
    @Nullable
    private static String lastAttemptPackage;
    private static long lastAttemptMs;
    /** 最近一次自动投出去的任务；任务离开背屏时从那一刻重新算冷却。 */
    private static int lastCastTaskId = -1;
    /** 同一个候选的跳过提示只打一次，避免每 2 秒刷日志。 */
    private static boolean skipLogged;

    private AutoCastHost() {
    }

    static void start(@NonNull ModuleMain m, @NonNull Context c, @NonNull Handler h) {
        if (started) return;
        started = true;
        module = m;
        context = c;
        handler = h;
        module.log(Log.INFO, TAG, LABEL + ": started");
        h.post(AutoCastHost::tick);
    }

    private static void tick() {
        try {
            evaluate();
        } catch (Throwable error) {
            module.log(Log.WARN, TAG, LABEL + ": tick failed", error);
        } finally {
            handler.postDelayed(AutoCastHost::tick, AutoCastPolicy.TICK_MS);
        }
    }

    private static void evaluate() {
        long now = SystemClock.elapsedRealtime();
        // 自动投出去的任务离开背屏（被拉回主屏或被关掉）：从离开这一刻开始冷却，
        // 否则用户刚把应用拉回主屏，下一次轮询就又被投回去。
        if (lastCastTaskId >= 0) {
            try {
                List<RearCastPolicy.TaskEntry> rear =
                        SystemApi.readRootTasks(Constants.SYSTEM_SECONDARY_DISPLAY_ID);
                if (RearCastPolicy.findTask(rear, lastCastTaskId) == null) {
                    lastAttemptMs = now;
                    module.log(Log.INFO, TAG, LABEL + ": task #" + lastCastTaskId + " left rear, cooldown started");
                    lastCastTaskId = -1;
                }
            } catch (Throwable ignored) {
                // 读不到背屏任务就下次再看
            }
        }
        if (!PrefsBridge.shouldAutoCast(module)) {
            resetCandidate();
            return;
        }
        PowerManager powerManager = context.getSystemService(PowerManager.class);
        if (powerManager == null || !powerManager.isInteractive()) {
            resetCandidate();
            return;
        }
        if (SystemApi.resolveTaskApi() != null) {
            resetCandidate();
            return;
        }
        List<RearCastPolicy.TaskEntry> main;
        try {
            main = SystemApi.readRootTasks(Constants.SYSTEM_MAIN_DISPLAY_ID);
        } catch (Throwable error) {
            resetCandidate();
            return;
        }
        RearCastPolicy.TaskEntry top = RearCastPolicy.pickMainToRear(main);
        String pkg = top == null ? null : top.packageName;
        Set<String> packages = PackageListCodec.parse(PrefsBridge.readAutoCastPackages(module));
        boolean chargingOnly = PrefsBridge.shouldAutoCastOnlyWhenCharging(module);
        if (!AutoCastPolicy.isCandidate(pkg, packages, chargingOnly, isCharging())) {
            resetCandidate();
            return;
        }
        if (!pkg.equals(candidatePackage)) {
            candidatePackage = pkg;
            candidateSinceMs = now;
            skipLogged = false;
            module.log(Log.INFO, TAG, LABEL + ": foreground " + pkg + " on main, waiting "
                    + AutoCastPolicy.DWELL_MS + " ms");
            return;
        }
        if (!AutoCastPolicy.dwellReached(candidateSinceMs, now)) return;
        if (AutoCastPolicy.inCooldown(pkg, lastAttemptPackage, lastAttemptMs, now)) {
            logSkipOnce("skip " + pkg + ", cooling down");
            return;
        }
        try {
            List<RearCastPolicy.TaskEntry> rear =
                    SystemApi.readRootTasks(Constants.SYSTEM_SECONDARY_DISPLAY_ID);
            if (RearCastPolicy.pickRearToMain(rear) != null) {
                logSkipOnce("skip " + pkg + ", rear has another app");
                return;
            }
        } catch (Throwable error) {
            logSkipOnce("skip " + pkg + ", rear tasks unavailable");
            return;
        }
        RearCastHost.Reply reply = RearCastHost.execute(module, context, RearCastPolicy.Op.TO_REAR);
        lastAttemptPackage = pkg;
        lastAttemptMs = SystemClock.elapsedRealtime();
        if (reply.code == Constants.REAR_CAST_RESULT_MOVED_TO_REAR) {
            lastCastTaskId = top.rootTaskId;
            module.log(Log.INFO, TAG, LABEL + ": moved " + pkg + " (#" + top.rootTaskId + ") to rear");
        } else {
            module.log(Log.WARN, TAG, LABEL + ": cast " + pkg + " failed, code=" + reply.code);
        }
        resetCandidate();
    }

    private static void resetCandidate() {
        candidatePackage = null;
        candidateSinceMs = 0L;
        skipLogged = false;
    }

    private static void logSkipOnce(String detail) {
        if (skipLogged) return;
        skipLogged = true;
        module.log(Log.INFO, TAG, LABEL + ": " + detail);
    }

    private static boolean isCharging() {
        try {
            BatteryManager battery = context.getSystemService(BatteryManager.class);
            return battery != null && battery.isCharging();
        } catch (Throwable ignored) {
            return false;
        }
    }
}
