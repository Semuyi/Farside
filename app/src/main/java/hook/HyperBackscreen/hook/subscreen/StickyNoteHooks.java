package hook.HyperBackscreen.hook.subscreen;

import android.util.Log;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import hook.HyperBackscreen.BuildConfig;
import hook.HyperBackscreen.bridge.PrefsBridge;
import hook.HyperBackscreen.common.Constants;
import hook.HyperBackscreen.hook.ModuleMain;
import hook.HyperBackscreen.hook.subscreen.StickyNoteLimit.Source;
import hook.HyperBackscreen.hook.target.SubScreenMembers;
import hook.HyperBackscreen.hook.target.SubScreenTargets;
import hook.HyperBackscreen.hook.target.TargetResolver;

/** 背屏中心的文字和图片便利贴共用 PinManager。 */
public final class StickyNoteHooks {
    private static final String FUNCTIONS = "com.xiaomi.subscreencenter.appfunction.";
    private final ModuleMain module;
    private final StickyNoteLimit limit = new StickyNoteLimit();
    private volatile boolean managerReady;

    public StickyNoteHooks(ModuleMain module) {
        this.module = module;
    }

    public void install(ClassLoader loader) {
        try {
            Class<?> manager = TargetResolver.resolveClass(loader, SubScreenTargets.PIN_MANAGER);
            SubScreenMembers.StickyNotes notes = manager == null ? null : SubScreenMembers.stickyNotes(manager);
            if (notes == null || !hasLimit(loader, "receive", notes.getReceive())
                    || !hasLimit(loader, "commit", notes.getCommit())) {
                module.log(Log.WARN, Constants.LOG_TAG, "Sticky note manager unavailable");
                return;
            }
            Constructor<?> constructor = manager.getDeclaredConstructor();
            if (!module.hookConstructorIfPresent(constructor, "Sticky notes: manager", chain -> {
                Object result = chain.proceed();
                bindItems(chain.getThisObject(), notes.getItems());
                return result;
            })) return;
            if (!hookCheck(notes.getCommit(), "commit", Source.MANAGER)) return;
            hookCheck(notes.getReceive(), "receive", Source.MANAGER);
            if (notes.getAssistantCommit() != null && hasLimit(loader, "assistant", notes.getAssistantCommit())) {
                installAppFunctions(loader, notes);
            }
        } catch (Throwable error) {
            module.log(Log.WARN, Constants.LOG_TAG, "Sticky note hook unavailable: " + error.getClass().getSimpleName());
        }
    }

    private static boolean hasLimit(ClassLoader loader, String id, Method method) {
        return method.equals(TargetResolver.resolveMethod(loader, SubScreenTargets.pinLimitCheck(id, method)));
    }

    /** 构造结束时接管这一份列表，保留宿主载入的全部条目和顺序。 */
    private void bindItems(Object manager, Field field) {
        try {
            Object current = field.get(manager);
            if (current == null || current.getClass() != ArrayList.class) return;
            ArrayList<?> items = limit.managedItems(manager, (ArrayList<?>) current);
            field.set(manager, items);
            managerReady = field.get(manager) == items;
            if (BuildConfig.DEBUG && managerReady) {
                module.log(Log.DEBUG, Constants.LOG_TAG, "Sticky notes: manager ready, restoredAboveLimit="
                        + (items.size() > StickyNoteLimit.STOCK));
            }
        } catch (Throwable error) {
            module.log(Log.WARN, Constants.LOG_TAG, "Sticky note list unavailable: " + error.getClass().getSimpleName());
        }
    }

    private boolean hookCheck(Method method, String label, Source source) {
        return module.hookMethodIfPresent(method, "Sticky notes: " + label, chain -> {
            if (!PrefsBridge.shouldRemoveStickyNoteLimit(module)) return chain.proceed();
            try (StickyNoteLimit.Check check = limit.begin(source)) {
                Object result = chain.proceed();
                if (BuildConfig.DEBUG && check.exceeded()) {
                    module.log(Log.DEBUG, Constants.LOG_TAG, "Sticky notes: extended " + label);
                }
                return result;
            }
        });
    }

    /** 系统助手在提交前另有单条和批量检查。部分背屏中心版本只提供普通分享入口。 */
    private void installAppFunctions(ClassLoader loader, SubScreenMembers.StickyNotes notes) throws ReflectiveOperationException {
        Class<?> helper = loader.loadClass(FUNCTIONS + "PinAppFunctionHelper");
        Method submit = TargetResolver.resolveMethodUsingString(loader, helper,
                "AppFunction miclaw try pin a message to subscreen");
        if (submit == null || submit.getParameterCount() != 2
                || submit.getParameterTypes()[0] != notes.getReceive().getParameterTypes()[0]) return;
        if (!hookCheck(notes.getAssistantCommit(), "assistant commit", Source.MANAGER)
                || !hookCheck(submit, "assistant submit", Source.MANAGER)) return;
        if (!module.hookMethodIfPresent(notes.getSnapshot(), "Sticky notes: snapshot", chain -> {
            Object result = chain.proceed();
            return managerReady && result instanceof ArrayList<?> items ? limit.forValidation(items) : result;
        })) return;

        Method text = TargetResolver.resolveMethodUsingString(loader, helper, "addText validation failed: CARD_LIMIT_EXCEEDED");
        Method image = TargetResolver.resolveMethodUsingString(loader, helper, "addImage validation failed: CARD_LIMIT_EXCEEDED");
        Method batch = TargetResolver.resolveMethodUsingString(loader, helper, "Card limit reached at index ");
        if (text != null && text.getParameterCount() == 2) hookCheck(text, "text", Source.SNAPSHOT);
        if (image != null && image.getParameterCount() == 3) hookCheck(image, "image", Source.SNAPSHOT);
        if (batch != null && batch.getParameterCount() == 4) hookCheck(batch, "batch", Source.SNAPSHOT);
        hookResult(loader, "StickyNoteList", "ofPins", List.class, int.class);
        hookResult(loader, "AddStickyNoteResult", "ofSuccess", int.class, String.class, int.class, int.class);
        hookResult(loader, "BatchAddStickyNotesResult", "ofSuccess", int.class, int.class, int.class, int.class);
        hookResult(loader, "BatchAddStickyNotesResult", "ofPartial",
                int.class, int.class, int.class, int.class, String.class, String.class);
    }

    /** 助手接口要求 max_count 为整数，用可表示的最大数量计算剩余空间。 */
    private void hookResult(ClassLoader loader, String model, String name, Class<?>... types) {
        try {
            Class<?> companion = loader.loadClass(FUNCTIONS + "model." + model + "$Companion");
            Method method = companion.getDeclaredMethod(name, types);
            boolean batch = model.equals("BatchAddStickyNotesResult");
            int maximum = model.equals("StickyNoteList") ? 1 : 3;
            module.hookMethodIfPresent(method, "Sticky notes: " + model + "." + name, chain -> {
                if (!managerReady) return chain.proceed();
                Object[] args = chain.getArgs().toArray();
                if (!Integer.valueOf(StickyNoteLimit.STOCK).equals(args[maximum])) return chain.proceed();
                if (batch && args[2] instanceof Integer count) args[2] = limit.batchCount(count);
                if (PrefsBridge.shouldRemoveStickyNoteLimit(module)) args[maximum] = Integer.MAX_VALUE;
                return chain.proceed(args);
            });
        } catch (Throwable error) {
            module.log(Log.WARN, Constants.LOG_TAG, "Sticky note result unavailable: " + model + "." + name);
        }
    }
}
