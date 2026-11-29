package com.gradeflow.config;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.nio.file.Paths;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AppPathsTest {

    @Test
    void systemPropertyTakesPriority() {
        assertEquals(Paths.get("/data/gf"),
                AppPaths.resolveDataDirectory("/data/gf", "/env/gf", "Linux", "/home/a", null, null));
    }

    @Test
    void environmentVariableIsSecond() {
        assertEquals(Paths.get("/env/gf"),
                AppPaths.resolveDataDirectory(null, "/env/gf", "Linux", "/home/a", null, null));
    }

    @Test
    void platformDefaults() {
        assertEquals(Paths.get("C:\\Users\\a\\AppData\\Roaming", "GradeFlow"),
                AppPaths.resolveDataDirectory(null, null, "Windows 11", "C:\\Users\\a", "C:\\Users\\a\\AppData\\Roaming", null));
        assertEquals(Paths.get("/Users/a", "Library", "Application Support", "GradeFlow"),
                AppPaths.resolveDataDirectory(null, null, "Mac OS X", "/Users/a", null, null));
        assertEquals(Paths.get("/xdg", "gradeflow"),
                AppPaths.resolveDataDirectory(null, null, "Linux", "/home/a", null, "/xdg"));
        assertEquals(Paths.get("/home/a", ".local", "share", "gradeflow"),
                AppPaths.resolveDataDirectory(null, null, "Linux", "/home/a", null, ""));
    }

    @Test
    void filesLiveInsideTheDataFolder() {
        AppPaths paths = new AppPaths(Path.of("gf-data"));
        Path folder = paths.getDataDirectory();
        assertEquals(Path.of("gf-data").toAbsolutePath().normalize(), folder);
        assertEquals(folder.resolve("students.json"), paths.getStudentsFile());
        assertEquals(folder.resolve("settings.json"), paths.getSettingsFile());
        assertEquals(folder.resolve("backups"), paths.getBackupDirectory());
    }
}
