package com.gradeflow.ui;

import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Window;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

/**
 * Runs slow work (exports, printing) off the Event Dispatch Thread so the window
 * stays responsive, then reports back on the EDT.
 */
public final class BackgroundTask {

    /** Work that may throw; runs on a background thread. */
    @FunctionalInterface
    public interface Work<T> {
        T run() throws Exception;
    }

    private BackgroundTask() {
    }

    public static <T> void run(Component owner, Work<T> work, Consumer<T> onSuccess, Consumer<Exception> onFailure) {
        Window window = owner instanceof Window w ? w : SwingUtilities.getWindowAncestor(owner);
        if (window != null) {
            window.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        }
        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() throws Exception {
                return work.run();
            }

            @Override
            protected void done() {
                if (window != null) {
                    window.setCursor(Cursor.getDefaultCursor());
                }
                try {
                    onSuccess.accept(get());
                } catch (ExecutionException e) {
                    Throwable cause = e.getCause();
                    onFailure.accept(cause instanceof Exception ex ? ex : new RuntimeException(cause));
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }.execute();
    }
}
