package hook.HyperBackscreen.hook.subscreen;

import android.content.Intent;
import android.os.Process;
import android.util.Log;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.View;

import java.io.File;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

import hook.HyperBackscreen.BuildConfig;
import hook.HyperBackscreen.bridge.PrefsBridge;
import hook.HyperBackscreen.common.Constants;
import hook.HyperBackscreen.common.RearCallButtons;
import hook.HyperBackscreen.hook.ModuleMain;

/** 只在原厂来电卡片的手指抬起事件内处理系统电话按钮。 */
public final class RearCallHooks {
    private static final String MAML = "com.miui.maml.";
    private final ModuleMain module;
    private final Set<Object> phoneRoots = Collections.synchronizedSet(
            Collections.newSetFromMap(new WeakHashMap<>()));
    private final ThreadLocal<Tap> active = new ThreadLocal<>();

    private static final class Tap {
        final Object root;
        final View view;
        boolean handled;
        Tap(Object root, View view) {
            this.root = root;
            this.view = view;
        }
    }

    public RearCallHooks(ModuleMain module) {
        this.module = module;
    }

    public void install(ClassLoader loader, long version) {
        if (!RearCallButtons.affected(version)) return;
        try {
            Class<?> root = loader.loadClass(MAML + "ScreenElementRoot");
            Class<?> view = loader.loadClass(MAML + "component.MamlView");
            Class<?> function = loader.loadClass(MAML + "elements.FunctionElement");
            Method load = root.getDeclaredMethod("load");
            Method touch = view.getDeclaredMethod("onTouchEvent", MotionEvent.class);
            Method perform = function.getDeclaredMethod("perform");
            Field viewRoot = view.getDeclaredField("mRoot");
            viewRoot.setAccessible(true);
            Method rootOf = function.getMethod("getRoot");
            Method nameOf = function.getMethod("getName");
            Method variables = function.getMethod("getVariables");
            Method number = variables.getReturnType().getMethod("getDouble", String.class);
            Method exists = variables.getReturnType().getMethod("existsDouble", String.class);
            Method find = root.getMethod("findElement", String.class);
            Method filter = loader.loadClass(MAML + "util.IntentCommandExUtils")
                    .getDeclaredMethod("filterBroadcastAction", Intent.class);
            if (load.getReturnType() != boolean.class || touch.getReturnType() != boolean.class
                    || perform.getReturnType() != void.class || filter.getReturnType() != boolean.class) return;

            // 模板在后台加载，触摸路径只检查已经确认的根节点。
            if (!module.hookMethodIfPresent(load, "Rear calls: template", chain -> {
                Object result = chain.proceed();
                Object current = chain.getThisObject();
                try {
                    phoneRoots.remove(current);
                    if (Boolean.TRUE.equals(result) && phoneTemplate(current)) {
                        phoneRoots.add(current);
                        debug("template verified");
                    }
                } catch (Throwable error) {
                    debug("template unavailable " + error.getClass().getSimpleName());
                }
                return result;
            })) return;

            if (!module.hookMethodIfPresent(touch, "Rear calls: touch", chain -> {
                Tap tap = null;
                try {
                    if (chain.getThisObject() instanceof View v && chain.getArgs().get(0) instanceof MotionEvent e
                            && e.getActionMasked() == MotionEvent.ACTION_UP && e.getPointerCount() == 1
                            && e.isFromSource(InputDevice.SOURCE_TOUCHSCREEN)
                            && (e.getFlags() & (MotionEvent.FLAG_WINDOW_IS_OBSCURED
                                | MotionEvent.FLAG_WINDOW_IS_PARTIALLY_OBSCURED)) == 0
                            && v.isShown() && v.isAttachedToWindow() && v.getDisplay() != null
                            && v.getDisplay().getDisplayId() == Constants.SYSTEM_SECONDARY_DISPLAY_ID) {
                        Object screen = viewRoot.get(v);
                        if (screen != null && phoneRoots.contains(screen)
                                && PrefsBridge.shouldFixRearCallButtons(module)) tap = new Tap(screen, v);
                    }
                } catch (Throwable ignored) {}
                if (tap == null) return chain.proceed();
                Tap previous = active.get();
                active.set(tap);
                try {
                    return chain.proceed();
                } finally {
                    if (previous == null) active.remove();
                    else active.set(previous);
                }
            })) return;

            module.hookMethodIfPresent(perform, "Rear calls: controls", chain -> {
                Tap tap = active.get();
                if (tap == null) return chain.proceed();
                Object element = chain.getThisObject();
                try {
                    if (rootOf.invoke(element) == tap.root) {
                        String button = (String) nameOf.invoke(element);
                        if ("onAnswer".equals(button) || "onEnd".equals(button) || "onSpeaker".equals(button)) {
                            if (tap.handled) return null;
                            Object vars = variables.invoke(element);
                            if (Boolean.TRUE.equals(exists.invoke(vars, "call_state"))
                                    && (double) number.invoke(vars, "aod_state") == 0) {
                                String action = RearCallButtons.action(button, (double) number.invoke(vars, "call_state"));
                                if (action != null) {
                                    Intent command = new Intent(action).setPackage(RearCallButtons.PHONE_PACKAGE);
                                    // 宿主能自行处理时沿用原流程。通话画面始终由电话组件的状态更新驱动。
                                    if (Boolean.FALSE.equals(filter.invoke(null, command))) {
                                        tap.handled = true;
                                        tap.view.getContext().sendBroadcast(command);
                                        debug("button delivered to system");
                                        Object cancel = find.invoke(tap.root, button + "Cancel");
                                        if (function.isInstance(cancel)) perform.invoke(cancel);
                                        return null;
                                    }
                                }
                            }
                        }
                    }
                } catch (Throwable error) {
                    debug("button unavailable " + error.getClass().getSimpleName());
                    if (tap.handled) return null;
                }
                return chain.proceed();
            });
        } catch (Throwable error) {
            module.log(Log.WARN, Constants.LOG_TAG, "Rear calls unavailable: " + error.getClass().getSimpleName());
        }
    }

    private static boolean phoneTemplate(Object root) throws Exception {
        Object context = root.getClass().getMethod("getContext").invoke(root);
        Object resources = context.getClass().getField("mResourceManager").get(context);
        Object loader = resources.getClass().getMethod("getResourceLoader").invoke(resources);
        if (!loader.getClass().getName().equals(MAML + "util.ZipResourceLoader")) return false;
        String path = (String) loader.getClass().getMethod("getResourcePath").invoke(loader);
        return RearCallButtons.isPhonePath(path, Process.myUid() / 100000)
                && RearCallButtons.matchesTemplate(new File(path));
    }

    private void debug(String text) {
        if (BuildConfig.DEBUG) module.log(Log.DEBUG, Constants.LOG_TAG, "Rear calls: " + text);
    }
}
