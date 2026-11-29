package com.gradeflow.config;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.Objects;

/**
 * Where GradeFlow keeps its files.
 *
 * <p>The data folder is chosen in this order:</p>
 * <ol>
 *   <li>the {@code gradeflow.dataDir} system property
 *       (e.g. {@code -Dgradeflow.dataDir=D:\GradeFlowData});</li>
 *   <li>the {@code GRADEFLOW_DATA_DIR} environment variable;</li>
 *   <li>the operating system's standard per-user application-data folder:
 *     <ul>
 *       <li>Windows: {@code %APPDATA%\GradeFlow}</li>
 *       <li>macOS: {@code ~/Library/Application Support/GradeFlow}</li>
 *       <li>Linux: {@code $XDG_DATA_HOME/gradeflow}, or {@code ~/.local/share/gradeflow}</li>
 *     </ul>
 *   </li>
 * </ol>
 */
public final class AppPaths {

    public static final String DATA_DIR_PROPERTY = "gradeflow.dataDir";
    public static final String DATA_DIR_ENV = "GRADEFLOW_DATA_DIR";

    private final Path dataDirectory;

    public AppPaths(Path dataDirectory) {
        this.dataDirectory = Objects.requireNonNull(dataDirectory, "dataDirectory").toAbsolutePath().normalize();
    }

    /** Resolves the data folder from the current JVM and environment. */
    public static AppPaths resolveDefault() {
        return new AppPaths(resolveDataDirectory(
                System.getProperty(DATA_DIR_PROPERTY),
                System.getenv(DATA_DIR_ENV),
                System.getProperty("os.name", ""),
                System.getProperty("user.home", "."),
                System.getenv("APPDATA"),
                System.getenv("XDG_DATA_HOME")));
    }

    /** Pure function behind {@link #resolveDefault()}, kept separate so it can be unit tested. */
    static Path resolveDataDirectory(String property, String environment, String osName,
                                     String userHome, String appData, String xdgDataHome) {
        if (property != null && !property.isBlank()) {
            return Paths.get(property.trim());
        }
        if (environment != null && !environment.isBlank()) {
            return Paths.get(environment.trim());
        }
        String os = osName.toLowerCase(Locale.ROOT);
        if (os.contains("win")) {
            String base = (appData != null && !appData.isBlank()) ? appData : Paths.get(userHome, "AppData", "Roaming").toString();
            return Paths.get(base, "GradeFlow");
        }
        if (os.contains("mac")) {
            return Paths.get(userHome, "Library", "Application Support", "GradeFlow");
        }
        if (xdgDataHome != null && !xdgDataHome.isBlank()) {
            return Paths.get(xdgDataHome, "gradeflow");
        }
        return Paths.get(userHome, ".local", "share", "gradeflow");
    }

    public Path getDataDirectory() {
        return dataDirectory;
    }

    public Path getStudentsFile() {
        return dataDirectory.resolve("students.json");
    }

    public Path getSettingsFile() {
        return dataDirectory.resolve("settings.json");
    }

    public Path getActivityFile() {
        return dataDirectory.resolve("activity.json");
    }

    public Path getLogFile() {
        return dataDirectory.resolve("gradeflow.log");
    }

    public Path getBackupDirectory() {
        return dataDirectory.resolve("backups");
    }
}
