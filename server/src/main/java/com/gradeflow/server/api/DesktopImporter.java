package com.gradeflow.server.api;

import com.gradeflow.config.AppSettings;
import com.gradeflow.exception.DataLoadException;
import com.gradeflow.exception.OutdatedDataException;
import com.gradeflow.exception.ValidationException;
import com.gradeflow.model.Student;
import com.gradeflow.repository.JsonSettingsRepository;
import com.gradeflow.repository.JsonStudentRepository;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

/**
 * Reads files saved by the desktop app ({@code students.json}, {@code settings.json}).
 * The desktop app's own repositories do the parsing, so every check the desktop
 * app makes when it opens these files (damaged files, duplicate roll numbers,
 * newer versions) applies here too.
 */
final class DesktopImporter {

    record ImportedStudents(List<Student> students, int nextRollNumber) {
    }

    private DesktopImporter() {
    }

    static ImportedStudents readStudents(byte[] content) throws ValidationException {
        Path folder = null;
        try {
            folder = Files.createTempDirectory("gradeflow-import");
            Path file = folder.resolve("students.json");
            Files.write(file, content);
            JsonStudentRepository repository = new JsonStudentRepository(file, folder.resolve("backups"));
            repository.load();
            return new ImportedStudents(repository.findAll(), repository.peekNextRollNumber());
        } catch (DataLoadException e) {
            throw new ValidationException("studentsFile", "students.json: " + e.getMessage());
        } catch (IOException e) {
            throw new ValidationException("studentsFile", "The uploaded students file could not be read.");
        } finally {
            deleteQuietly(folder);
        }
    }

    static AppSettings readSettings(byte[] content) throws ValidationException {
        try {
            return JsonSettingsRepository.fromJson(new String(content, StandardCharsets.UTF_8));
        } catch (OutdatedDataException e) {
            throw new ValidationException("settingsFile", "This settings.json was saved by the earlier school version "
                    + "of GradeFlow (no credits or grade points), so it cannot be imported. Import students.json "
                    + "on its own and adjust the subjects in Settings.");
        } catch (DataLoadException e) {
            throw new ValidationException("settingsFile", "settings.json: " + e.getMessage());
        }
    }

    private static void deleteQuietly(Path folder) {
        if (folder == null) {
            return;
        }
        try (Stream<Path> files = Files.walk(folder)) {
            files.sorted((a, b) -> b.getNameCount() - a.getNameCount()).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (IOException ignored) {
                    // temporary file
                }
            });
        } catch (IOException ignored) {
            // nothing else to do
        }
    }
}
