package hook.HyperBackscreen.hook.subscreen;

import static hook.HyperBackscreen.hook.subscreen.StickyNoteLimit.Source.MANAGER;
import static hook.HyperBackscreen.hook.subscreen.StickyNoteLimit.Source.SNAPSHOT;
import static org.junit.Assert.*;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import org.junit.Test;

public class StickyNoteLimitTest {
    private final StickyNoteLimit limit = new StickyNoteLimit();
    private final Object owner = new Object();

    @Test public void textImagesAndMixedNotesSurviveEverySaveAfterTheNinth() {
        for (List<Integer> types : List.of(List.of(4), List.of(5), List.of(4, 5))) {
            ArrayList<Integer> expected = new ArrayList<>();
            ArrayList<Object> notes = limit.managedItems(owner, expected);
            for (int i = 0; i < 40; i++) {
                int type = types.get(i % types.size());
                synchronized (owner) {
                    try (var receive = limit.begin(MANAGER)) {
                        assertEquals(Math.min(i, 8), notes.size());
                        assertEquals(i >= 9, receive.exceeded());
                    }
                    try (var commit = limit.begin(MANAGER)) {
                        assertTrue(notes.size() < 9);
                        notes.add(type);
                        expected.add(type);
                        assertEquals(i + 1, notes.size());
                        assertEquals(expected, new ArrayList<>(notes));
                    }
                }
            }
            assertEquals(expected, limit.managedItems(owner, notes));
        }
    }

    @Test public void disabledCheckRetainsAllItemsAndAllowsNormalDeletion() {
        ArrayList<Object> notes = limit.managedItems(owner, sequence(12));
        synchronized (owner) {
            assertEquals(12, notes.size());
            assertEquals(11, notes.remove(11));
            assertEquals(11, notes.size());
            assertSame(notes, limit.forValidation(notes));
            assertEquals(sequence(11), new ArrayList<>(notes));
            notes.clear();
            assertTrue(notes.isEmpty());
        }
    }

    @Test public void onlyOneReadInsideTheManagerLockCanBeACapacityCheck() {
        ArrayList<Object> notes = limit.managedItems(owner, sequence(13));
        try (var scope = limit.begin(MANAGER)) {
            assertEquals(13, notes.size());
            assertFalse(scope.exceeded());
            synchronized (owner) {
                assertEquals(8, notes.size());
                assertEquals(13, notes.size());
                assertSame(notes, limit.forValidation(notes));
            }
        }
    }

    @Test public void validationUsesCopiesAndBatchResultHasTheFullCount() {
        try (var scope = limit.begin(SNAPSHOT)) {
            for (int count = 0; count <= 25; count++) {
                ArrayList<Integer> raw = sequence(count);
                ArrayList<?> copy = limit.forValidation(raw);
                assertEquals(Math.min(8, count), copy.size());
                assertEquals(count, limit.batchCount(copy.size()));
                assertEquals(count, raw.size());
                assertEquals(count >= 9, scope.exceeded());
                assertEquals(raw, new ArrayList<>(copy));
            }
            assertEquals(5, limit.batchCount(5));
        }
        assertEquals(8, limit.batchCount(8));
    }

    @Test public void nestedCallbacksExceptionsAndOtherThreadsKeepIndependentCounts() throws Exception {
        ArrayList<Object> notes = limit.managedItems(owner, sequence(10));
        try (var batch = limit.begin(SNAPSHOT)) {
            assertEquals(8, limit.forValidation(sequence(10)).size());
            assertThrows(IllegalStateException.class, () -> {
                try (var submit = limit.begin(MANAGER)) {
                    FutureTask<Integer> other = new FutureTask<>(() -> {
                        synchronized (owner) { return notes.size(); }
                    });
                    new Thread(other).start();
                    assertEquals(10, other.get(2, TimeUnit.SECONDS).intValue());
                    synchronized (owner) { assertEquals(8, notes.size()); }
                    throw new IllegalStateException();
                }
            });
            assertEquals(10, limit.batchCount(8));
            synchronized (owner) { assertEquals(10, notes.size()); }
        }
        assertEquals(8, limit.batchCount(8));
    }

    private static ArrayList<Integer> sequence(int n) {
        ArrayList<Integer> notes = new ArrayList<>();
        for (int i = 0; i < n; i++) notes.add(i);
        return notes;
    }
}
