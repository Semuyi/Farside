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
 * {@link SystemServerHooks} 的电源相关钩子每次现读，以及定时关闭的 5 秒轮询兜底；
 * 其它钩子只读这里缓存的 volatile 结果，不在热路径上反复读偏好。
 */
final class LowBatterySaver {
    private static final String TAG = Constants.LOG_TAG;
    private static final String BATTERY_LEVEL_FIELD = "mBatteryLevel";
    private static final String POWERED_FIELD = "mIsPowered";

    private static volatile WeakReference<Object> powerService;
    private static volatile boolean active;
    private static volatile boolean fieldsWarned;
    private static volatile Field batteryLevelField;
    private static volatile Field poweredField;
    private static volatile Class<?> batteryLevelTarget;
    private static volatile Class<?> poweredTarget;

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
            setActive(module, false, "disabled");
            return false;
        }
        WeakReference<Object> reference = powerService;
        Object instance = service != null ? service : (reference == null ? null : reference.get());
        if (instance == null) return active;
        // 电量与充电状态记在里面的 PowerManagerService 上，电源服务外壳本身没有这两个字段。
        Object batterySource = batterySource(instance);
        Integer level = readIntField(batterySource, BATTERY_LEVEL_FIELD);
        Boolean powered = readBooleanField(batterySource, POWERED_FIELD);
        if (level == null || powered == null) {
            if (!fieldsWarned) {
                fieldsWarned = true;
                module.log(Log.WARN, TAG, "Low battery saver: battery fields unavailable");
            }
            return active;
        }
        int threshold = PrefsBridge.readLowBatterySaverThreshold(module);
        boolean next = LowBatterySaverPolicy.next(active, level, powered, threshold);
        setActive(module, next, "level=" + level + "%, powered=" + powered + ", threshold=" + threshold + "%");
        return next;
    }

    /** 定时关闭的 5 秒轮询里顺手更新，保证充电后能及时退出节能。 */
    static void tick(@NonNull XposedModule module) {
        evaluate(module, null);
    }

    /** 其它钩子的判断入口：现读一次再返回，避免状态停在上一轮。 */
    static boolean isActive(@NonNull XposedModule module) {
        return evaluate(module, null);
    }

    private static synchronized void setActive(
            @NonNull XposedModule module, boolean next, @NonNull String detail) {
        if (active != next) {
            active = next;
            module.log(Log.INFO, TAG, "Low battery saver: " + (next ? "on" : "off") + " (" + detail + ")");
        }
    }

    @Nullable
    private static Integer readIntField(@NonNull Object target, @NonNull String name) {
        try {
            Class<?> type = target.getClass();
            if (batteryLevelField == null || batteryLevelTarget != type) {
                Field found = findField(type, name);
                if (found == null) return null;
                batteryLevelField = found;
                batteryLevelTarget = type;
            }
            Object value = batteryLevelField.get(target);
            return value instanceof Integer ? (Integer) value : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    @Nullable
    private static Boolean readBooleanField(@NonNull Object target, @NonNull String name) {
        try {
            Class<?> type = target.getClass();
            if (poweredField == null || poweredTarget != type) {
                Field found = findField(type, name);
                if (found == null) return null;
                poweredField = found;
                poweredTarget = type;
            }
            Object value = poweredField.get(target);
            return value instanceof Boolean ? (Boolean) value : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** 电源服务外壳自己带电池字段就用它，否则取它里面的 PowerManagerService。 */
    @NonNull
    private static Object batterySource(@NonNull Object service) {
        if (findField(service.getClass(), BATTERY_LEVEL_FIELD) != null) return service;
        Object inner = readObjectField(service, "mPowerManagerService");
        return inner != null ? inner : service;
    }

    @Nullable
    private static Object readObjectField(@NonNull Object target, @NonNull String name) {
        try {
            Field field = findField(target.getClass(), name);
            return field == null ? null : field.get(target);
        } catch (Throwable ignored) {
            return null;
        }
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
