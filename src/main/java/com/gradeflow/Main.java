package com.gradeflow;

import com.gradeflow.config.AppPaths;
import com.gradeflow.ui.GlobalExceptionHandler;
import com.gradeflow.ui.MainFrame;
import com.gradeflow.ui.StartupLoader;
import com.gradeflow.ui.theme.GradeFlowLaf;
import com.gradeflow.util.LoggingConfig;

import javax.swing.SwingUtilities;
import java.awt.GraphicsEnvironment;
import java.util.Optional;
import java.util.logging.Logger;

/**
 * Entry point. Deliberately small: it configures logging and error handling,
 * then builds the user interface on the Swing Event Dispatch Thread.
 */
public final class Main {

    private static final Logger LOG = Logger.getLogger(Main.class.getName());

    private Main() {
    }

    public static void main(String[] args) {
        AppPaths paths = AppPaths.resolveDefault();
        LoggingConfig.configure(paths.getLogFile());
        Thread.setDefaultUncaughtExceptionHandler(new GlobalExceptionHandler(paths.getLogFile()));
        LOG.info("Starting GradeFlow; data folder: " + paths.getDataDirectory());

        if (GraphicsEnvironment.isHeadless()) {
            System.err.println("GradeFlow is a desktop application and needs a graphical display.");
            System.exit(1);
        }

        // All Swing work happens on the Event Dispatch Thread.
        SwingUtilities.invokeLater(() -> {
            GradeFlowLaf.install();
            Optional<AppContext> context = StartupLoader.load(paths);
            if (context.isEmpty()) {
                LOG.info("User chose to exit during start-up");
                System.exit(0);
                return;
            }
            new MainFrame(context.get()).setVisible(true);
        });
    }
}
