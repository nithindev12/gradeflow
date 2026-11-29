package com.gradeflow.repository;

import com.gradeflow.config.AppSettings;
import com.gradeflow.config.GradeBand;
import com.gradeflow.config.GradingPolicy;
import com.gradeflow.exception.DataLoadException;
import com.gradeflow.exception.OutdatedDataException;
import com.gradeflow.model.Subject;
import com.gradeflow.repository.JsonSettingsRepository.LoadOutcome;
import com.gradeflow.repository.JsonSettingsRepository.LoadResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JsonSettingsRepositoryTest {

    /** A settings file as saved by the earlier school version (no credits, no grade points). */
    static final String VERSION_1_FILE = """
            {"schemaVersion": 1, "institutionName": "MIT SCHOOL OF SCIENCE", "className": "STD XII C",
             "academicYear": "2024-2025",
             "subjects": [{"id": "physics", "name": "Physics", "maxMarks": 100, "passMarks": 35},
                          {"id": "english", "name": "English", "maxMarks": 100, "passMarks": 35}],
             "grading": {"bands": [{"label": "A+", "minPercentage": 90}, {"label": "B", "minPercentage": 40}],
                         "failLabel": "FAIL"}}
            """;

    @TempDir
    Path folder;

    private JsonSettingsRepository repository() {
        return new JsonSettingsRepository(folder.resolve("settings.json"), folder.resolve("backups"));
    }

    private List<Path> backups() throws Exception {
        Path directory = folder.resolve("backups");
        if (!Files.isDirectory(directory)) {
            return List.of();
        }
        try (var files = Files.list(directory)) {
            return files.toList();
        }
    }

    @Test
    void missingFileGivesTheSemesterDefaults() throws Exception {
        assertEquals(AppSettings.defaults(), repository().load());
        LoadResult result = repository().loadOrRecover();
        assertEquals(LoadOutcome.FIRST_RUN, result.outcome());
        assertEquals(AppSettings.defaults(), result.settings());
        assertFalse(Files.exists(folder.resolve("settings.json")), "nothing is written just by starting");
    }

    @Test
    void customSettingsRoundTripIncludingCreditsAndGradePoints() throws Exception {
        AppSettings custom = new AppSettings("Another Institute", "SEM 5 B", "2027-2028",
                List.of(new Subject("compiler-design", "Compiler Design", 4, 100),
                        new Subject("mini-project", "Mini Project", 2, 50),
                        new Subject("audit", "Audit Course", 0, 100)),
                new GradingPolicy(List.of(new GradeBand("S", 91, 10), new GradeBand("A", 75.5, 8),
                        new GradeBand("E", 35, 4)), "F"));
        repository().save(custom);
        assertEquals(custom, repository().load());
        assertEquals(LoadOutcome.LOADED, repository().loadOrRecover().outcome());
        String json = Files.readString(folder.resolve("settings.json"));
        assertTrue(json.contains("\"schemaVersion\": 2"), json);
        assertTrue(json.contains("\"credits\": 4"), json);
        assertTrue(json.contains("\"gradePoint\": 10"), json);
    }

    @Test
    void anEarlierVersionFileIsRecognisedAsOutdated() throws Exception {
        Files.writeString(folder.resolve("settings.json"), VERSION_1_FILE);
        assertThrows(OutdatedDataException.class, () -> repository().load());

        Files.writeString(folder.resolve("settings.json"), """
                {"schemaVersion": 2, "institutionName": "X", "className": "Y", "academicYear": "2026-2027",
                 "subjects": [{"id": "maths", "name": "Maths", "maxMarks": 100}],
                 "grading": {"bands": [{"label": "A", "minPercentage": 50, "gradePoint": 8}], "failLabel": "F"}}
                """);
        assertThrows(OutdatedDataException.class, () -> repository().load(), "a subject without credits");
    }

    @Test
    void upgradingBacksUpTheOldFileThenUsesTheNewDefaults() throws Exception {
        Files.writeString(folder.resolve("settings.json"), VERSION_1_FILE);
        LoadResult result = repository().loadOrRecover();
        assertEquals(LoadOutcome.UPGRADED, result.outcome());
        assertEquals(AppSettings.defaults(), result.settings());
        assertNotNull(result.backup());
        assertEquals(VERSION_1_FILE, Files.readString(result.backup()), "the old file is kept unchanged");
        assertTrue(result.backup().getFileName().toString().contains("before-upgrade"), result.backup().toString());

        assertEquals(AppSettings.defaults(), repository().load(), "the upgraded file is saved");
        assertEquals(LoadOutcome.LOADED, repository().loadOrRecover().outcome(), "the upgrade happens only once");
        assertEquals(1, backups().size());
    }

    @Test
    void damagedFilesAreBackedUpButNeverOverwrittenAutomatically() throws Exception {
        Path file = folder.resolve("settings.json");
        Files.writeString(file, "{ not json");
        assertThrows(DataLoadException.class, () -> repository().load());

        LoadResult result = repository().loadOrRecover();
        assertEquals(LoadOutcome.DAMAGED, result.outcome());
        assertEquals(AppSettings.defaults(), result.settings());
        assertEquals("{ not json", Files.readString(result.backup()));
        assertEquals("{ not json", Files.readString(file), "left in place until the user saves settings");
    }

    @Test
    void invalidValuesAndNewerVersionsAreRejected() throws Exception {
        Path file = folder.resolve("settings.json");
        Files.writeString(file, """
                {"schemaVersion": 2, "institutionName": "X", "className": "Y", "academicYear": "2026-2027",
                 "subjects": [{"id": "maths", "name": "Maths", "credits": 99, "maxMarks": 100}],
                 "grading": {"bands": [{"label": "A", "minPercentage": 50, "gradePoint": 8}], "failLabel": "F"}}
                """);
        DataLoadException invalid = assertThrows(DataLoadException.class, () -> repository().load());
        assertFalse(invalid instanceof OutdatedDataException);

        Files.writeString(file, "{\"schemaVersion\": 9}");
        assertThrows(DataLoadException.class, () -> repository().load());
    }

    @Test
    void damagedFileCanBeBackedUp() throws Exception {
        Files.writeString(folder.resolve("settings.json"), "{ not json");
        Optional<Path> backup = repository().backupDamagedFile();
        assertTrue(backup.isPresent());
        assertEquals("{ not json", Files.readString(backup.get()));
    }
}
