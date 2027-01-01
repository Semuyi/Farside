package hook.HyperBackscreen.hook.system;

import android.content.Context;
import android.os.BatteryManager;
import android.os.Handler;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.Log;

import androidx.annotation.NonNull;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

import hook.HyperBackscreen.bridge.PrefsBridge;
import hook.HyperBackscreen.common.AutoCastPolicy;
import hook.HyperBackscreen.common.Constants;
import hook.HyperBackscreen.common.PackageListCodec;
import hook.HyperBackscreen.common.RearCastPolicy;
import hook.HyperBackscreen.common.RearCastPolicy.TaskEntry;
import hook.HyperBackscreen.hook.ModuleMain;

/** 系统回调只发出信号。任务查询、停留计时和移动均在投放线程进行。 */
final class AutoCastHost {
    private static final AutoCastPolicy.State state = new AutoCastPolicy.State();
    private static final AtomicLong generation = new AtomicLong();
    private static final AtomicBoolean pending = new AtomicBoolean();
    private static final Runnable deadline = AutoCastHost::check;
    private static volatile Handler handler;
    private static ModuleMain module;
    private static Context context;
    private static TaskEntry cast;
    private static int castUser;
    private static long sequence;
    private static int user;

    private AutoCastHost() {}

    static void start(@NonNull ModuleMain owner, @NonNull Context system, @NonNull Handler thread) {
        module = owner;
        context = system;
        handler = thread;
        module.log(Log.INFO, Constants.LOG_TAG, "Auto cast: listening for task changes");
        signal(true);
    }

    static void onTaskChanged(String name) {
        signal("notifyTaskMovedToFront".equals(name) || "notifyTaskFocusChanged".equals(name));
    }

    static void signal(boolean interrupt) {
        Handler thread = handler;
        if (thread == null) return;
        if (interrupt) generation.incrementAndGet();
        if (pending.compareAndSet(false, true)) {
            thread.post(() -> {
                pending.set(false);
                check();
            });
        }
    }

    private static void check() {
        handler.removeCallbacks(deadline);
        try {
            evaluate();
        } catch (Throwable error) {
            state.interrupt();
            module.log(Log.WARN, Constants.LOG_TAG, "Auto cast: check failed " + error.getClass().getSimpleName());
        }
    }

    private static void evaluate() throws SystemApi.TaskApiException {
        sequence = generation.get();
        if (cast != null) {
            List<TaskEntry> rear = SystemApi.readRootTasks(Constants.SYSTEM_SECONDARY_DISPLAY_ID);
            if (RearCastPolicy.containsTask(rear, cast.rootTaskId)) return;
            state.recordSuccessOrDeparture(cast, castUser, SystemClock.elapsedRealtime());
            cast = null;
        }
        if (!PrefsBridge.shouldAutoCast(module) || SystemApi.resolveTaskApi() != null) {
            state.interrupt();
            return;
        }
        user = SystemApi.currentUserId();
        TaskEntry top = RearCastPolicy.pickMainToRear(SystemApi.readRootTasks(Constants.SYSTEM_MAIN_DISPLAY_ID));
        if (top == null || !eligible(top) || RearCastPolicy.pickRearToMain(
                SystemApi.readRootTasks(Constants.SYSTEM_SECONDARY_DISPLAY_ID)) != null) {
            state.interrupt();
            return;
        }
        long delay = state.remaining(top, user, sequence, SystemClock.elapsedRealtime());
        if (delay > 0) {
            handler.postDelayed(deadline, delay);
            return;
        }
        state.interrupt();
        RearCastHost.Reply reply = RearCastHost.execute(module, context, RearCastPolicy.Op.TO_REAR, top);
        if (reply.code == Constants.REAR_CAST_RESULT_MOVED_TO_REAR) {
            cast = top;
            castUser = user;
            state.recordSuccessOrDeparture(top, user, SystemClock.elapsedRealtime());
            module.log(Log.INFO, Constants.LOG_TAG, "Auto cast: moved task #" + top.rootTaskId);
        } else {
            module.log(Log.DEBUG, Constants.LOG_TAG, "Auto cast: skipped, code=" + reply.code);
        }
    }

    static boolean eligible(TaskEntry top) {
        if (user < 0 || user != SystemApi.currentUserId() || !PrefsBridge.shouldAutoCast(module)
                || PrefsBridge.isRearScreenScheduleActiveNow(module)
                || RearCastHost.isDeviceLocked(module, context)) return false;
        PowerManager power = context.getSystemService(PowerManager.class);
        if (power == null || !power.isInteractive()) return false;
        boolean chargingOnly = PrefsBridge.shouldAutoCastOnlyWhenCharging(module);
        BatteryManager battery = chargingOnly ? context.getSystemService(BatteryManager.class) : null;
        return AutoCastPolicy.isCandidate(top.packageName, PackageListCodec.parse(
                PrefsBridge.readAutoCastPackages(module)), chargingOnly, battery != null && battery.isCharging())
                && sequence == generation.get();
    }
}
