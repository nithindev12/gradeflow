package com.gradeflow.util;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.ConsoleHandler;
import java.util.logging.FileHandler;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;

/**
 * Sets up {@code java.util.logging}: technical details (stack traces) go to a
 * rotating log file in the data folder, never into dialogs shown to the user.
 */
public final class LoggingConfig {

    private static final int MAX_LOG_BYTES = 1_000_000;
    private static final int LOG_FILE_COUNT = 3;

    private LoggingConfig() {
    }

    public static void configure(Path logFile) {
        System.setProperty("java.util.logging.SimpleFormatter.format",
                "%1$tF %1$tT %4$-7s %3$s - %5$s%6$s%n");
        Logger root = Logger.getLogger("");
        for (Handler handler : root.getHandlers()) {
            root.removeHandler(handler);
        }
        ConsoleHandler console = new ConsoleHandler();
        console.setLevel(Level.WARNING);
        console.setFormatter(new SimpleFormatter());
        root.addHandler(console);
        root.setLevel(Level.INFO);

        // PDFBox logs a lot of font-cache chatter at INFO; keep it out of the log.
        Logger.getLogger("org.apache.pdfbox").setLevel(Level.WARNING);
        Logger.getLogger("org.apache.fontbox").setLevel(Level.WARNING);

        try {
            Files.createDirectories(logFile.getParent());
            String pattern = logFile.toAbsolutePath().toString().replace("%", "%%") + ".%g";
            FileHandler file = new FileHandler(pattern, MAX_LOG_BYTES, LOG_FILE_COUNT, true);
            file.setEncoding("UTF-8");
            file.setFormatter(new SimpleFormatter());
            file.setLevel(Level.INFO);
            root.addHandler(file);
        } catch (IOException | SecurityException e) {
            root.log(Level.WARNING, "File logging is unavailable; continuing with console logging only", e);
        }
    }
}
