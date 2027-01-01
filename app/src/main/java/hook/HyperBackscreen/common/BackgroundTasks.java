package hook.HyperBackscreen.common;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

/** Per-process, bounded I/O worker. The worker exits after an idle period. */
public final class BackgroundTasks {
    private static final ThreadPoolExecutor WORKER = worker("Farside-IO", 32);
    // 通知页的读取不能排在 USB 采样、应用扫描等耗时操作后面。
    private static final ThreadPoolExecutor NOTICES = worker("Farside-Notices", 2);

    private static ThreadPoolExecutor worker(String name, int capacity) {
        ThreadPoolExecutor worker = new ThreadPoolExecutor(1, 1, 30,
                TimeUnit.SECONDS, new ArrayBlockingQueue<>(capacity), task -> {
                    Thread thread = new Thread(task, name);
                    thread.setDaemon(true);
                    return thread;
                });
        worker.allowCoreThreadTimeOut(true);
        return worker;
    }

    private BackgroundTasks() {}

    public static void execute(Runnable task) { WORKER.execute(task); }

    public static void executeNotice(Runnable task) { NOTICES.execute(task); }
}
