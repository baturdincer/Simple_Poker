package simplepoker.ui;

import javax.swing.Timer;

/** Runs UI work later; the Swing implementation uses a one-shot {@link Timer} on the EDT. */
@FunctionalInterface
public interface Scheduler {
    void later(int delayMs, Runnable task);

    static Scheduler swing() {
        return (delayMs, task) -> {
            Timer timer = new Timer(delayMs, e -> task.run());
            timer.setRepeats(false);
            timer.start();
        };
    }
}
