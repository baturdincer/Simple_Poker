package simplepoker.ui;

import java.util.PriorityQueue;
import java.util.function.BooleanSupplier;

/** A scheduler with a virtual clock: tasks run in due-time order and the clock jumps forward. */
public final class VirtualTime implements Scheduler {
    private record Task(long due, long seq, Runnable run) {
    }

    private final PriorityQueue<Task> tasks = new PriorityQueue<>((a, b) ->
            a.due != b.due ? Long.compare(a.due, b.due) : Long.compare(a.seq, b.seq));
    private long now;
    private long seq;

    public long now() {
        return now;
    }

    @Override
    public void later(int delayMs, Runnable task) {
        tasks.add(new Task(now + delayMs, seq++, task));
    }

    public boolean hasPending() {
        return !tasks.isEmpty();
    }

    /** Time of the next task, or -1. */
    public long nextDue() {
        return tasks.isEmpty() ? -1 : tasks.peek().due;
    }

    /** Runs the next task (moving the clock to its due time). */
    public void runNext() {
        Task t = tasks.poll();
        now = Math.max(now, t.due);
        t.run.run();
    }

    /** Moves the clock forward, running every task that falls due. */
    public void advance(long ms) {
        long target = now + ms;
        while (!tasks.isEmpty() && tasks.peek().due <= target) {
            runNext();
        }
        now = target;
    }

    /** Runs tasks until {@code stop} is true (checked before each task) or none are left. */
    public void runUntil(BooleanSupplier stop) {
        int guard = 0;
        while (!stop.getAsBoolean() && !tasks.isEmpty()) {
            runNext();
            if (++guard > 100_000) {
                throw new IllegalStateException("scheduler loop");
            }
        }
    }
}
