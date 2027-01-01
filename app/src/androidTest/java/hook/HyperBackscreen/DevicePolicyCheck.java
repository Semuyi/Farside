package hook.HyperBackscreen;

import android.app.Activity;
import android.app.Instrumentation;
import android.content.Context;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.Log;

import java.time.LocalTime;

import hook.HyperBackscreen.app.ModuleApp;
import hook.HyperBackscreen.bridge.PrefsBridge;
import hook.HyperBackscreen.common.Constants;
import hook.HyperBackscreen.common.RearScreenSchedule;

/** 仅测试 APK 使用，在限定时间内通过正式设置接口验证系统服务，退出时恢复原值。 */
public final class DevicePolicyCheck extends Instrumentation {
    private String mode;

    @Override public void onCreate(Bundle args) {
        mode = args.getString("mode", "");
        start();
    }

    @Override public void onStart() {
        Bundle result = new Bundle();
        try {
            if (!ModuleApp.isPreferenceServiceReady() && ModuleApp.awaitReadyService() == null) {
                throw new IllegalStateException("LSPosed service unavailable");
            }
            Context context = getTargetContext();
            switch (mode) {
                case "cast" -> cast(context);
                case "battery" -> battery(context);
                case "schedule" -> schedule(context);
                default -> throw new IllegalArgumentException("Specify cast, battery or schedule");
            }
            result.putString("restored", mode);
            finish(Activity.RESULT_OK, result);
        } catch (Throwable error) {
            result.putString("failure", error.toString());
            finish(Activity.RESULT_CANCELED, result);
        }
    }

    private static void flush() {
        if (!PrefsBridge.awaitRemoteWrites(5000)) throw new IllegalStateException("Write timeout");
    }

    private static void cast(Context c) {
        boolean enabled = PrefsBridge.readAutoCastEnabledForUi(c);
        boolean charging = PrefsBridge.readAutoCastOnlyChargingForUi(c);
        boolean sleep = PrefsBridge.readRearCastSleepMainForUi(c);
        String packages = PrefsBridge.readAutoCastPackagesForUi(c);
        try {
            if (!PrefsBridge.writeRearCastSleepMainFromUi(c, false)) throw new IllegalStateException("Sleep setting");
            PrefsBridge.writeAutoCastPackagesFromUi(c, "com.miui.calculator");
            PrefsBridge.writeAutoCastOnlyChargingFromUi(c, false);
            PrefsBridge.writeAutoCastEnabledFromUi(c, true);
            flush();
            Log.i("FarsideCheck", "cast ready");
            SystemClock.sleep(18000);
        } finally {
            PrefsBridge.writeAutoCastEnabledFromUi(c, enabled);
            PrefsBridge.writeAutoCastOnlyChargingFromUi(c, charging);
            PrefsBridge.writeAutoCastPackagesFromUi(c, packages);
            flush();
            if (!PrefsBridge.writeRearCastSleepMainFromUi(c, sleep)
                    || PrefsBridge.readAutoCastEnabledForUi(c) != enabled
                    || PrefsBridge.readAutoCastOnlyChargingForUi(c) != charging
                    || !packages.equals(PrefsBridge.readAutoCastPackagesForUi(c))) {
                throw new IllegalStateException("Cast restore");
            }
        }
    }

    private static void schedule(Context c) {
        boolean enabled = PrefsBridge.readRearScreenScheduleEnabledForUi(c);
        String mode = PrefsBridge.readRearScreenScheduleModeForUi(c);
        String start = PrefsBridge.readRearScreenScheduleStartForUi(c);
        String end = PrefsBridge.readRearScreenScheduleEndForUi(c);
        boolean saving = PrefsBridge.readLowBatterySaverEnabledForUi(c);
        int now = LocalTime.now().toSecondOfDay() / 60;
        try {
            PrefsBridge.writeLowBatterySaverEnabledFromUi(c, true);
            PrefsBridge.writeRearScreenScheduleStartFromUi(c, RearScreenSchedule.format((now + 1439) % 1440));
            PrefsBridge.writeRearScreenScheduleEndFromUi(c, RearScreenSchedule.format((now + 3) % 1440));
            PrefsBridge.writeRearScreenScheduleModeFromUi(c, Constants.REAR_SCREEN_SCHEDULE_MODE_DOZE);
            PrefsBridge.writeRearScreenScheduleEnabledFromUi(c, true);
            flush();
            Log.i("FarsideCheck", "schedule doze");
            cast(c);
        } finally {
            PrefsBridge.writeRearScreenScheduleEnabledFromUi(c, enabled);
            PrefsBridge.writeRearScreenScheduleStartFromUi(c, start);
            PrefsBridge.writeRearScreenScheduleEndFromUi(c, end);
            PrefsBridge.writeRearScreenScheduleModeFromUi(c, mode);
            PrefsBridge.writeLowBatterySaverEnabledFromUi(c, saving);
            flush();
            if (PrefsBridge.readRearScreenScheduleEnabledForUi(c) != enabled
                    || PrefsBridge.readLowBatterySaverEnabledForUi(c) != saving
                    || !start.equals(PrefsBridge.readRearScreenScheduleStartForUi(c))
                    || !end.equals(PrefsBridge.readRearScreenScheduleEndForUi(c))
                    || !mode.equals(PrefsBridge.readRearScreenScheduleModeForUi(c))) {
                throw new IllegalStateException("Schedule restore");
            }
        }
    }

    private static void battery(Context c) {
        boolean enabled = PrefsBridge.readLowBatterySaverEnabledForUi(c);
        String threshold = PrefsBridge.readLowBatterySaverThresholdForUi(c);
        try {
            PrefsBridge.writeLowBatterySaverThresholdFromUi(c, "20");
            PrefsBridge.writeLowBatterySaverEnabledFromUi(c, true);
            flush();
            Log.i("FarsideCheck", "battery 20");
            SystemClock.sleep(8000);
            PrefsBridge.writeLowBatterySaverThresholdFromUi(c, "15");
            flush();
            Log.i("FarsideCheck", "battery 15");
            SystemClock.sleep(8000);
        } finally {
            PrefsBridge.writeLowBatterySaverEnabledFromUi(c, enabled);
            PrefsBridge.writeLowBatterySaverThresholdFromUi(c, threshold);
            flush();
            if (PrefsBridge.readLowBatterySaverEnabledForUi(c) != enabled
                    || !threshold.equals(PrefsBridge.readLowBatterySaverThresholdForUi(c))) {
                throw new IllegalStateException("Battery restore");
            }
        }
    }
}
