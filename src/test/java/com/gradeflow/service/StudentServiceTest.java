package com.gradeflow.service;

import com.gradeflow.AppContext;
import com.gradeflow.TestFixtures;
import com.gradeflow.exception.StudentNotFoundException;
import com.gradeflow.exception.ValidationException;
import com.gradeflow.model.Student;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import static com.gradeflow.TestFixtures.input;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StudentServiceTest {

    @TempDir
    Path dataFolder;

    private StudentService service;

    @BeforeEach
    void setUp() throws Exception {
        service = TestFixtures.openContext(dataFolder).getStudentService();
    }

    @Test
    void addAssignsSequentialRollNumbersAndSaves() throws Exception {
        Student first = service.addStudent(input("Aarav Sharma", 95, 92, 98, 91));
        Student second = service.addStudent(input("Diya Nair", 90, 89, 90, 90));
        assertEquals(1, first.getRollNumber());
        assertEquals(2, second.getRollNumber());
        assertEquals(LocalDate.of(2006, 3, 14), first.getDateOfBirth());
        assertEquals(95, first.getMark(TestFixtures.LAPLACE).getAsInt());
        assertTrue(Files.exists(dataFolder.resolve("students.json")));
        assertEquals(2, service.count());
    }

    @Test
    void invalidInputNeverReachesStorage() {
        assertThrows(ValidationException.class, () -> service.addStudent(input("", 95, 92, 98, 101)));
        assertEquals(0, service.count());
        assertEquals(1, service.peekNextRollNumber(), "a rejected student must not consume a roll number");
    }

    @Test
    void updateKeepsRollNumberAndPreservesData() throws Exception {
        Student original = service.addStudent(input("Rohan Iyer", 98, 97, 99, 30));
        Student updated = service.updateStudent(original.getRollNumber(), new StudentInput("Rohan K. Iyer", "21/11/2007",
                "Improved in Data Structures", input("x", 98, 97, 99, 45).getMarks()));
        assertEquals(original.getRollNumber(), updated.getRollNumber());
        assertEquals("Rohan K. Iyer", updated.getName());
        assertEquals(45, updated.getMark(TestFixtures.DATA_STRUCTURES).getAsInt());
        assertEquals(updated, service.getStudent(original.getRollNumber()));
        assertEquals(1, service.count());
    }

    @Test
    void failedUpdateLeavesStudentUnchanged() throws Exception {
        Student original = service.addStudent(input("Rohan Iyer", 98, 97, 99, 30));
        assertThrows(ValidationException.class,
                () -> service.updateStudent(original.getRollNumber(), input("Rohan Iyer", 98, 97, 99, 130)));
        assertEquals(original, service.getStudent(original.getRollNumber()));
    }

    @Test
    void updatingOrDeletingAMissingStudentIsReported() {
        assertThrows(StudentNotFoundException.class, () -> service.updateStudent(42, input("Nobody Here", 1, 2, 3, 4)));
        assertThrows(StudentNotFoundException.class, () -> service.deleteStudent(42));
    }

    @Test
    void deletedRollNumbersAreNeverReused() throws Exception {
        service.addStudent(input("Aarav Sharma", 95, 92, 98, 91));
        Student second = service.addStudent(input("Diya Nair", 90, 89, 90, 90));
        service.deleteStudent(second.getRollNumber());
        Student third = service.addStudent(input("Kabir Mehta", 72, 68, 75, 70));
        assertEquals(3, third.getRollNumber());
        assertFalse(service.findStudent(2).isPresent());
    }

    @Test
    void rollNumbersStayUniqueAfterDeletionAndRestart() throws Exception {
        service.addStudent(input("Aarav Sharma", 95, 92, 98, 91));
        service.addStudent(input("Diya Nair", 90, 89, 90, 90));
        service.addStudent(input("Rohan Iyer", 98, 97, 99, 30));
        service.deleteStudent(3); // delete the newest student
        service.deleteStudent(2);

        StudentService afterRestart = TestFixtures.openContext(dataFolder).getStudentService();
        assertEquals(1, afterRestart.count());
        Student next = afterRestart.addStudent(input("Kabir Mehta", 72, 68, 75, 70));
        assertEquals(4, next.getRollNumber(), "rolls 2 and 3 were deleted but must not be reissued");
    }

    @Test
    void searchMatchesRollNumberExactlyAndNamesCaseInsensitively() throws Exception {
        for (String name : List.of("Aarav Sharma", "Diya Nair", "Ananya Reddy", "Kabir Mehta",
                "Ishita Banerjee", "Vihaan Gupta", "Meera Krishnan", "Arjun Patil", "Sneha Kulkarni",
                "Aditya Rao", "Priya Menon", "Farhan Qureshi")) {
            service.addStudent(input(name, 60, 60, 60, 60));
        }
        assertEquals(List.of(1), rolls(service.search("1")));
        assertEquals(List.of(12), rolls(service.search("#12")));
        assertEquals(List.of(1, 8, 9, 12), rolls(service.search("ar")));
        assertEquals(List.of(3), rolls(service.search("REDDY")));
        assertEquals(12, service.search("  ").size(), "a blank search shows everyone");
        assertTrue(service.search("zzz").isEmpty());
    }

    @Test
    void supportsMoreThanTenStudents() throws Exception {
        List<StudentInput> inputs = new ArrayList<>();
        for (int i = 0; i < 25; i++) {
            inputs.add(input("Student " + (char) ('A' + i) + "lpha", 50, 50, 50, 50));
        }
        service.addStudents(inputs);
        assertEquals(25, service.count());
        assertEquals(26, service.peekNextRollNumber());
    }

    @Test
    void batchAddIsAllOrNothing() {
        List<StudentInput> inputs = List.of(input("Valid Student", 50, 50, 50, 50), input("Broken Student", 50, 50, 50, 500));
        assertThrows(ValidationException.class, () -> service.addStudents(inputs));
        assertEquals(0, service.count());
    }

    @Test
    void listenersAreNotifiedAfterSuccessfulChangesOnly() throws Exception {
        AtomicInteger notifications = new AtomicInteger();
        service.addChangeListener(notifications::incrementAndGet);
        Student student = service.addStudent(input("Aarav Sharma", 95, 92, 98, 91));
        assertThrows(ValidationException.class, () -> service.addStudent(input("", 1, 1, 1, 1)));
        service.updateStudent(student.getRollNumber(), input("Aarav Sharma", 96, 92, 98, 91));
        service.deleteStudent(student.getRollNumber());
        assertEquals(3, notifications.get());
    }

    @Test
    void deleteAllCreatesABackupAndKeepsCountingRollNumbers() throws Exception {
        AppContext context = TestFixtures.openContext(dataFolder);
        StudentService students = context.getStudentService();
        students.addStudent(input("Aarav Sharma", 95, 92, 98, 91));
        students.addStudent(input("Diya Nair", 90, 89, 90, 90));
        assertEquals(2, students.deleteAllStudents());
        assertEquals(0, students.count());
        try (var backups = Files.list(dataFolder.resolve("backups"))) {
            assertEquals(1, backups.count());
        }
        assertEquals(3, students.addStudent(input("Kabir Mehta", 72, 68, 75, 70)).getRollNumber());
    }

    @Test
    void blankMarksAreSavedAsNotEnteredNeverAsZero() throws Exception {
        Student partial = service.addStudent(input("Fei-Fei Li", 81, 79, null, 85, 90, null, 88));
        assertEquals(5, partial.getMarks().size());
        assertTrue(partial.getMark(TestFixtures.DDCO).isEmpty());
        assertTrue(partial.getMark(TestFixtures.UHV).isEmpty());

        StudentService afterRestart = TestFixtures.openContext(dataFolder).getStudentService();
        Student reloaded = afterRestart.getStudent(partial.getRollNumber());
        assertTrue(reloaded.getMark(TestFixtures.DDCO).isEmpty(), "still blank after a restart, not 0");
    }

    @Test
    void enteringTheMissingMarksLaterCompletesTheRecord() throws Exception {
        Student partial = service.addStudent(input("Fei-Fei Li", 81, 79, null, 85, 90, null, 88));
        Student complete = service.updateStudent(partial.getRollNumber(), input("Fei-Fei Li", 81, 79, 72, 85, 90, 91, 88));
        assertEquals(7, complete.getMarks().size());
    }

    @Test
    void editingKeepsMarksOfSubjectsNoLongerConfigured() throws Exception {
        TestFixtures.seedStudents(dataFolder, new Student(1, "Grace Hopper", LocalDate.of(2005, 12, 9), "",
                java.util.Map.of("physics", 88, TestFixtures.LAPLACE, 90)));
        AppContext context = TestFixtures.openContext(dataFolder);
        Student updated = context.getStudentService().updateStudent(1, input("Grace Hopper", 91));
        assertEquals(88, updated.getMark("physics").getAsInt(), "marks for a removed subject are kept");
        assertEquals(91, updated.getMark(TestFixtures.LAPLACE).getAsInt());
    }

    @Test
    void countsRecordsCreatedWithADifferentSubjectList() throws Exception {
        TestFixtures.seedStudents(dataFolder,
                new Student(1, "Old Record", LocalDate.of(2005, 1, 1), "", java.util.Map.of("physics", 70)),
                new Student(2, "Mixed Record", LocalDate.of(2005, 1, 1), "",
                        java.util.Map.of("physics", 70, TestFixtures.UNIX, 80)),
                new Student(3, "No Marks Yet", LocalDate.of(2005, 1, 1), "", java.util.Map.of()));
        AppContext context = TestFixtures.openContext(dataFolder);
        assertEquals(1, context.getStudentService().countRecordsFromEarlierSubjectList());
    }

    private static List<Integer> rolls(List<Student> students) {
        return students.stream().map(Student::getRollNumber).collect(Collectors.toList());
    }
}
