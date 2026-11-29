package com.gradeflow.ui;

import com.gradeflow.ui.dialogs.Dialogs;

import javax.swing.SwingUtilities;
import java.awt.GraphicsEnvironment;
import java.awt.KeyboardFocusManager;
import java.awt.Window;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Last line of defence for programming errors: logs the full stack trace and
 * shows the user a calm message instead of a crash or a stack trace.
 */
public final class GlobalExceptionHandler implements Thread.UncaughtExceptionHandler {

    private static final Logger LOG = Logger.getLogger(GlobalExceptionHandler.class.getName());

    private final Path logFile;
    private final AtomicBoolean dialogShowing = new AtomicBoolean();

    public GlobalExceptionHandler(Path logFile) {
        this.logFile = logFile;
    }

    @Override
    public void uncaughtException(Thread thread, Throwable error) {
        LOG.log(Level.SEVERE, "Unexpected error on thread " + thread.getName(), error);
        if (GraphicsEnvironment.isHeadless()) {
            return;
        }
        SwingUtilities.invokeLater(() -> {
            if (!dialogShowing.compareAndSet(false, true)) {
                return; // never stack up several error dialogs
            }
            try {
                Window active = KeyboardFocusManager.getCurrentKeyboardFocusManager().getActiveWindow();
                Dialogs.error(active, "Something went wrong",
                        "GradeFlow ran into an unexpected problem. Your saved records are safe.\n\n"
                                + "If this keeps happening, the technical details in this log file will help:\n"
                                + logFile.getParent().resolve(logFile.getFileName() + ".0"));
            } finally {
                dialogShowing.set(false);
            }
        });
    }
}
