package hook.HyperBackscreen.hook.system;

import android.util.Log;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.lang.ref.WeakReference;
import java.lang.reflect.Field;

import hook.HyperBackscreen.bridge.PrefsBridge;
import hook.HyperBackscreen.common.Constants;
import hook.HyperBackscreen.common.LowBatterySaverPolicy;
import io.github.libxposed.api.XposedModule;

/**
 * 低电量自动节能在 system_server 里的状态。
 *
 * <p>电量与充电状态直接读 PowerManagerServiceImpl 的 {@code mBatteryLevel} / {@code mIsPowered}
 * 字段（同一个进程里的对象，读字段不跨进程）。状态由两个地方刷新：
 * {@link SystemServerHooks} 的电源事件和定时关闭的状态检查。每次判断都读取当前偏好。
 */
final class LowBatterySaver {
    private static final String TAG = Constants.LOG_TAG;
    private static final String BATTERY_LEVEL_FIELD = "mBatteryLevel";
    private static final String POWERED_FIELD = "mIsPowered";

    private static volatile WeakReference<Object> powerService;
    private static volatile boolean active;
    private static volatile boolean fieldsWarned;
    private static final LowBatterySaverPolicy.State state = new LowBatterySaverPolicy.State();

    private static final class Fields {
        final Field level;
        final Field powered;
        final Field inner;

        Fields(Class<?> type) {
            level = findField(type, BATTERY_LEVEL_FIELD);
            powered = findField(type, POWERED_FIELD);
            inner = findField(type, "mPowerManagerService");
        }
    }

    private static final ClassValue<Fields> FIELDS = new ClassValue<>() {
        @Override protected Fields computeValue(Class<?> type) {
            return new Fields(type);
        }
    };

    private LowBatterySaver() {
    }

    static void observe(@Nullable Object service) {
        if (service == null) return;
        WeakReference<Object> current = powerService;
        if (current != null && current.get() == service) return;
        powerService = new WeakReference<>(service);
    }

    /**
     * 读一次电量并按偏好更新状态。传 null 时用上次看到的电源服务实例。
     *
     * @return 更新后节能是否生效
     */
    static boolean evaluate(@NonNull XposedModule module, @Nullable Object service) {
        if (service != null) observe(service);
        if (!PrefsBridge.isLowBatterySaverEnabled(module)) {
            return update(module, -1, false, 0);
        }
        WeakReference<Object> reference = powerService;
        Object instance = service != null ? service : (reference == null ? null : reference.get());
        if (instance == null) return active;
        try {
            Fields fields = FIELDS.get(instance.getClass());
            if ((fields.level == null || fields.powered == null) && fields.inner != null) {
                instance = fields.inner.get(instance);
                if (instance == null) return active;
                fields = FIELDS.get(instance.getClass());
            }
            if (fields.level == null || fields.powered == null) return unavailable(module);
            return update(module, fields.level.getInt(instance), fields.powered.getBoolean(instance),
                    PrefsBridge.readLowBatterySaverThreshold(module));
        } catch (Throwable ignored) {
            return unavailable(module);
        }
    }

    private static boolean unavailable(XposedModule module) {
        if (!fieldsWarned) {
            fieldsWarned = true;
            module.log(Log.WARN, TAG, "Low battery saver: battery fields unavailable");
        }
        return active;
    }

    /** 定时关闭的 5 秒轮询里顺手更新，保证充电后能及时退出节能。 */
    static void tick(@NonNull XposedModule module) {
        evaluate(module, null);
    }

    /** 其它钩子的判断入口：现读一次再返回，避免状态停在上一轮。 */
    static boolean isActive(@NonNull XposedModule module) {
        return evaluate(module, null);
    }

    private static synchronized boolean update(
            @NonNull XposedModule module, int level, boolean powered, int threshold) {
        boolean next = state.update(level, powered, threshold);
        if (active != next) {
            active = next;
            String detail = threshold == 0 ? "disabled"
                    : "level=" + level + "%, powered=" + powered + ", threshold=" + threshold + "%";
            module.log(Log.INFO, TAG, "Low battery saver: " + (next ? "on" : "off") + " (" + detail + ")");
        }
        return next;
    }

    @Nullable
    private static Field findField(@NonNull Class<?> type, @NonNull String name) {
        Class<?> current = type;
        while (current != null) {
            try {
                Field field = current.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException ignored) {
                current = current.getSuperclass();
            } catch (Throwable ignored) {
                return null;
            }
        }
        return null;
    }
}
