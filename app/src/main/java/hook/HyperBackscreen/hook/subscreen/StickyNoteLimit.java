package hook.HyperBackscreen.hook.subscreen;

import java.util.ArrayList;

/** 仅在便利贴新增操作中调整容量检查。列表的写入、保存和遍历始终使用全部条目。 */
final class StickyNoteLimit {
    static final int STOCK = 9;
    private final ThreadLocal<Check> current = new ThreadLocal<>();

    enum Source { MANAGER, SNAPSHOT }

    final class Check implements AutoCloseable {
        private final Check previous;
        private final Source source;
        private int count = -1;

        private Check(Source source) {
            this.source = source;
            previous = current.get();
            current.set(this);
        }

        boolean exceeded() { return count >= STOCK; }

        @Override public void close() {
            if (previous == null) current.remove();
            else current.set(previous);
        }
    }

    Check begin(Source source) { return new Check(source); }

    /** PinManager 在持有自身锁时读取一次数量，紧接着会把同一个列表交给保存方法。 */
    ArrayList<Object> managedItems(Object manager, ArrayList<?> items) {
        return new ArrayList<>(items) {
            @Override public int size() {
                int actual = super.size();
                Check check = current.get();
                if (check == null || check.source != Source.MANAGER || check.count >= 0
                        || !Thread.holdsLock(manager)) return actual;
                check.count = actual;
                return Math.min(actual, STOCK - 1);
            }
        };
    }

    /** 系统助手单次或批量添加时，容量检查读取的是 PinManager 提供的副本。 */
    ArrayList<?> forValidation(ArrayList<?> snapshot) {
        Check check = current.get();
        if (check == null || check.source != Source.SNAPSHOT) return snapshot;
        check.count = snapshot.size();
        return check.exceeded() ? new SizeCappedList(snapshot, STOCK - 1) : snapshot;
    }

    /** 批量操作的结果也用最后一次副本计数，向调用方返回真实总数。 */
    int batchCount(int reported) {
        Check check = current.get();
        return check != null && check.source == Source.SNAPSHOT && check.exceeded() && reported == STOCK - 1
                ? check.count : reported;
    }
}
