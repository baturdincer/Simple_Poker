package simplepoker.ui;

import java.util.ArrayDeque;
import java.util.Deque;

/** Collects scheduled tasks so tests decide when the computer player "finishes thinking". */
public final class ManualScheduler implements Scheduler {
    private final Deque<Runnable> tasks = new ArrayDeque<>();

    @Override
    public void later(int delayMs, Runnable task) {
        tasks.add(task);
    }

    public boolean hasPending() {
        return !tasks.isEmpty();
    }

    /** Runs queued tasks (and tasks they schedule) until none are left. */
    public void runAll() {
        int guard = 0;
        while (!tasks.isEmpty()) {
            tasks.poll().run();
            if (++guard > 1000) {
                throw new IllegalStateException("scheduler loop");
            }
        }
    }
}
