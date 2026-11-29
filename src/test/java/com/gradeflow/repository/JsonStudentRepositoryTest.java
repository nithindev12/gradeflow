package com.gradeflow.repository;

import com.gradeflow.TestFixtures;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.gradeflow.exception.DataAccessException;
import com.gradeflow.exception.DataLoadException;
import com.gradeflow.exception.DuplicateRollNumberException;
import com.gradeflow.exception.StudentNotFoundException;
import com.gradeflow.model.Student;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static com.gradeflow.TestFixtures.marks;
import static com.gradeflow.TestFixtures.student;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class JsonStudentRepositoryTest {

    @TempDir
    Path folder;

    private Path file() {
        return folder.resolve("students.json");
    }

    private JsonStudentRepository open() throws DataLoadException {
        JsonStudentRepository repository = new JsonStudentRepository(file(), folder.resolve("backups"));
        repository.load();
        return repository;
    }

    @Test
    void missingFileStartsAnEmptyDataset() throws Exception {
        JsonStudentRepository repository = open();
        assertTrue(repository.findAll().isEmpty());
        assertEquals(1, repository.peekNextRollNumber());
        assertTrue(repository.isWritable());
        assertFalse(Files.exists(file()), "nothing is written until there is something to save");
    }

    @Test
    void studentsSurviveARestartExactly() throws Exception {
        Student aarav = new Student(1, "Aarav Sharma", LocalDate.of(2008, 3, 14), "Class representative, \"star\"",
                marks(95, 92, 98, 91));
        Student zoe = new Student(2, "Zo\u00EB Fernandes", LocalDate.of(2007, 12, 1), "", marks(60, 61, 62, 63));
        JsonStudentRepository repository = open();
        repository.insert(aarav);
        repository.insert(zoe);

        JsonStudentRepository reopened = open();
        assertEquals(List.of(aarav, zoe), reopened.findAll());
        assertEquals(3, reopened.peekNextRollNumber());
    }

    @Test
    void serialisedJsonHasTheDocumentedShape() throws Exception {
        open().insert(student(1, "Aarav Sharma", 95, 92, 98, 91));
        JsonObject root = JsonParser.parseString(Files.readString(file(), StandardCharsets.UTF_8)).getAsJsonObject();
        assertEquals(1, root.get("schemaVersion").getAsInt());
        assertEquals(2, root.get("nextRollNumber").getAsInt());
        JsonObject first = root.getAsJsonArray("students").get(0).getAsJsonObject();
        assertEquals("2006-03-14", first.get("dateOfBirth").getAsString());
        assertEquals(98, first.getAsJsonObject("marks").get(TestFixtures.DDCO).getAsInt());
    }

    @Test
    void retiredRollNumbersAreRememberedAcrossRestarts() throws Exception {
        JsonStudentRepository repository = open();
        repository.insert(student(1, "Asha Rao", 50, 50, 50, 50));
        repository.insert(student(2, "Bala Iyer", 50, 50, 50, 50));
        repository.delete(2);

        JsonStudentRepository reopened = open();
        assertEquals(3, reopened.peekNextRollNumber());
        assertThrows(DuplicateRollNumberException.class, () -> reopened.insert(student(2, "Chitra Das", 50, 50, 50, 50)));
        assertThrows(DuplicateRollNumberException.class, () -> reopened.insert(student(1, "Dev Menon", 50, 50, 50, 50)));
    }

    @Test
    void duplicateRollNumbersAreRejected() throws Exception {
        JsonStudentRepository repository = open();
        repository.insert(student(1, "Asha Rao", 50, 50, 50, 50));
        assertThrows(DuplicateRollNumberException.class, () -> repository.insert(student(1, "Asha Again", 50, 50, 50, 50)));
        assertThrows(DuplicateRollNumberException.class, () -> repository.insertAll(List.of(
                student(5, "Five One", 50, 50, 50, 50), student(5, "Five Two", 50, 50, 50, 50))));
        assertEquals(1, repository.count());
    }

    @Test
    void nextRollNumberIsNeverBelowTheHighestStoredRoll() throws Exception {
        Files.writeString(file(), """
                {"schemaVersion": 1, "nextRollNumber": 1, "students": [
                  {"rollNumber": 7, "name": "Hand Edited", "dateOfBirth": "2008-01-01", "remarks": "",
                   "marks": {"physics": 50, "chemistry": 50, "mathematics": 50, "english": 50}}]}
                """);
        assertEquals(8, open().peekNextRollNumber());
    }

    @Test
    void updatingOrDeletingAMissingStudentFails() throws Exception {
        JsonStudentRepository repository = open();
        assertThrows(StudentNotFoundException.class, () -> repository.update(student(9, "Ghost Student", 1, 1, 1, 1)));
        assertThrows(StudentNotFoundException.class, () -> repository.delete(9));
    }

    @Test
    void corruptedJsonIsReportedAndTheFileIsNeverOverwritten() throws Exception {
        String damaged = "{\"schemaVersion\": 1, \"nextRollNumber\": 13, \"students\": [ {\"rollNumber\": 12, \"name\": ";
        Files.writeString(file(), damaged);
        JsonStudentRepository repository = new JsonStudentRepository(file(), folder.resolve("backups"));
        assertThrows(DataLoadException.class, repository::load);
        assertFalse(repository.isWritable());

        DataAccessException refused = assertThrows(DataAccessException.class,
                () -> repository.insert(student(1, "New Student", 50, 50, 50, 50)));
        assertTrue(refused.getMessage().contains("disabled"));
        assertEquals(damaged, Files.readString(file()), "the damaged file must be left exactly as it was");
    }

    @Test
    void invalidRecordsAreReportedInsteadOfLoaded() throws Exception {
        for (String record : List.of(
                "{\"rollNumber\": 1, \"name\": \"\", \"dateOfBirth\": \"2008-01-01\", \"marks\": {}}",
                "{\"rollNumber\": 1, \"name\": \"Asha\", \"dateOfBirth\": \"2008-02-31\", \"marks\": {}}",
                "{\"rollNumber\": 1, \"name\": \"Asha\", \"dateOfBirth\": \"2008-01-01\", \"marks\": {\"physics\": -5}}",
                "{\"rollNumber\": 0, \"name\": \"Asha\", \"dateOfBirth\": \"2008-01-01\", \"marks\": {}}",
                "{\"rollNumber\": 1, \"name\": \"Asha\", \"marks\": {}}")) {
            Files.writeString(file(), "{\"schemaVersion\": 1, \"nextRollNumber\": 2, \"students\": [" + record + "]}");
            assertThrows(DataLoadException.class, this::open, record);
        }
        Files.writeString(file(), "{\"schemaVersion\": 1, \"students\": ["
                + "{\"rollNumber\": 1, \"name\": \"A B\", \"dateOfBirth\": \"2008-01-01\", \"marks\": {}},"
                + "{\"rollNumber\": 1, \"name\": \"C D\", \"dateOfBirth\": \"2008-01-01\", \"marks\": {}}]}");
        assertThrows(DataLoadException.class, this::open, "duplicate roll numbers in the file");
        Files.writeString(file(), "   ");
        assertThrows(DataLoadException.class, this::open, "blank file");
    }

    @Test
    void recoveryBacksUpTheDamagedFileAndContinuesRollNumbers() throws Exception {
        String damaged = "{ \"nextRollNumber\": 13, \"students\": [ {\"rollNumber\": 12, \"name\": \"Asha\" ";
        Files.writeString(file(), damaged);
        JsonStudentRepository repository = new JsonStudentRepository(file(), folder.resolve("backups"));
        assertThrows(DataLoadException.class, repository::load);

        Path backup = repository.recoverFromDamagedFile();
        assertNotNull(backup);
        assertEquals(damaged, Files.readString(backup));
        assertTrue(repository.isWritable());
        assertEquals(14, repository.peekNextRollNumber(), "roll numbers seen in the damaged file are not reissued");
        repository.insert(student(14, "After Recovery", 50, 50, 50, 50));
        assertEquals(1, open().count());
    }

    @Test
    void savesAreAtomicAndLeaveNoTemporaryFiles() throws Exception {
        JsonStudentRepository repository = open();
        for (int roll = 1; roll <= 5; roll++) {
            repository.insert(student(roll, "Student " + (char) ('A' + roll), 50, 50, 50, 50));
        }
        try (Stream<Path> files = Files.list(folder)) {
            assertEquals(List.of("students.json"), files.map(p -> p.getFileName().toString()).toList());
        }
    }

    @Test
    void aFailedWriteChangesNothingInMemory() throws Exception {
        Path blocker = folder.resolve("not-a-folder");
        Files.writeString(blocker, "this is a file, so nothing can be saved inside it");
        JsonStudentRepository repository = new JsonStudentRepository(blocker.resolve("students.json"), folder.resolve("b"));
        repository.load();
        assertThrows(DataAccessException.class, () -> repository.insert(student(1, "Asha Rao", 50, 50, 50, 50)));
        assertTrue(repository.findAll().isEmpty());
        assertEquals(1, repository.peekNextRollNumber());
    }

    @Test
    void replaceAllKeepsCountingRollNumbers() throws Exception {
        JsonStudentRepository repository = open();
        repository.insert(student(1, "Asha Rao", 50, 50, 50, 50));
        repository.replaceAll(List.of(student(2, "Bala Iyer", 60, 60, 60, 60)));
        assertEquals(List.of(2), repository.findAll().stream().map(Student::getRollNumber).toList());
        assertEquals(3, repository.peekNextRollNumber());
        assertThrows(DuplicateRollNumberException.class,
                () -> repository.replaceAll(List.of(student(1, "Reused Roll", 60, 60, 60, 60))));
        assertEquals(TestFixtures.marks(60, 60, 60, 60),
                repository.findByRollNumber(2).orElseThrow().getMarks());
    }
}
