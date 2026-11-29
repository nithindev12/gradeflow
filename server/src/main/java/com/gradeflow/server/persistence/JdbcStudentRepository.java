package com.gradeflow.server.persistence;

import com.gradeflow.exception.DataAccessException;
import com.gradeflow.exception.DuplicateRollNumberException;
import com.gradeflow.exception.StudentNotFoundException;
import com.gradeflow.model.Student;
import com.gradeflow.repository.StudentRepository;
import org.springframework.jdbc.core.JdbcTemplate;

import java.sql.Date;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Stores one teacher's students in the {@code students} and {@code student_marks}
 * tables. Implements the same {@link StudentRepository} contract as the desktop
 * app's JSON repository, so {@code StudentService} works unchanged.
 *
 * <p>An instance lives for a single request, inside a database transaction (see
 * {@code WorkspaceService}). It reads the teacher's students once, answers
 * queries from that snapshot, and writes every change straight to the database.
 * If a write fails, the transaction is rolled back, so the data stays unchanged
 * (the "all-or-nothing" rule of the interface).</p>
 */
public class JdbcStudentRepository implements StudentRepository {

    /** Oldest backups beyond this number are removed. */
    static final int BACKUPS_KEPT = 20;

    private final JdbcTemplate jdbc;
    private final String ownerId;
    private final Clock clock;
    private NavigableMap<Integer, Student> students;
    private int nextRollNumber;

    public JdbcStudentRepository(JdbcTemplate jdbc, String ownerId, Clock clock) throws DataAccessException {
        this.jdbc = Objects.requireNonNull(jdbc, "jdbc");
        this.ownerId = Objects.requireNonNull(ownerId, "ownerId");
        this.clock = Objects.requireNonNull(clock, "clock");
        try {
            load();
        } catch (org.springframework.dao.DataAccessException e) {
            throw new DataAccessException("Student records could not be loaded from the database.", e);
        }
    }

    private void load() {
        Integer next = jdbc.queryForObject("SELECT next_roll_number FROM workspaces WHERE owner_id = ?",
                Integer.class, ownerId);
        Map<Integer, Map<String, Integer>> marks = new HashMap<>();
        jdbc.query("SELECT roll_number, subject_id, marks FROM student_marks WHERE owner_id = ? "
                        + "ORDER BY roll_number, subject_id",
                rs -> {
                    marks.computeIfAbsent(rs.getInt("roll_number"), k -> new LinkedHashMap<>())
                            .put(rs.getString("subject_id"), rs.getInt("marks"));
                }, ownerId);
        NavigableMap<Integer, Student> loaded = new TreeMap<>();
        jdbc.query("SELECT roll_number, name, date_of_birth, remarks FROM students WHERE owner_id = ? "
                        + "ORDER BY roll_number",
                rs -> {
                    int roll = rs.getInt("roll_number");
                    loaded.put(roll, new Student(roll, rs.getString("name"),
                            rs.getDate("date_of_birth").toLocalDate(), rs.getString("remarks"),
                            marks.getOrDefault(roll, Map.of())));
                }, ownerId);
        int highest = loaded.isEmpty() ? 0 : loaded.lastKey();
        students = loaded;
        nextRollNumber = Math.max(Math.max(1, next == null ? 1 : next), highest + 1);
    }

    // ------------------------------------------------------------------ queries

    @Override
    public List<Student> findAll() {
        return List.copyOf(students.values());
    }

    @Override
    public Optional<Student> findByRollNumber(int rollNumber) {
        return Optional.ofNullable(students.get(rollNumber));
    }

    @Override
    public boolean existsByRollNumber(int rollNumber) {
        return students.containsKey(rollNumber);
    }

    @Override
    public int count() {
        return students.size();
    }

    @Override
    public int peekNextRollNumber() {
        return nextRollNumber;
    }

    // ------------------------------------------------------------------ commands

    @Override
    public void insert(Student student) throws DataAccessException {
        insertAll(List.of(student));
    }

    @Override
    public void insertAll(List<Student> newStudents) throws DataAccessException {
        NavigableMap<Integer, Student> copy = new TreeMap<>(students);
        int next = nextRollNumber;
        for (Student student : newStudents) {
            int roll = student.getRollNumber();
            if (copy.containsKey(roll) || roll < nextRollNumber) {
                throw new DuplicateRollNumberException(roll);
            }
            copy.put(roll, student);
            next = Math.max(next, roll + 1);
        }
        int newNext = next;
        write("Your changes could not be saved.", () -> {
            for (Student student : newStudents) {
                insertRow(student);
            }
            saveNextRollNumber(newNext);
        });
        students = copy;
        nextRollNumber = newNext;
    }

    @Override
    public void update(Student student) throws DataAccessException, StudentNotFoundException {
        if (!students.containsKey(student.getRollNumber())) {
            throw new StudentNotFoundException(student.getRollNumber());
        }
        write("Your changes could not be saved.", () -> {
            jdbc.update("UPDATE students SET name = ?, date_of_birth = ?, remarks = ? "
                            + "WHERE owner_id = ? AND roll_number = ?",
                    student.getName(), Date.valueOf(student.getDateOfBirth()), student.getRemarks(),
                    ownerId, student.getRollNumber());
            jdbc.update("DELETE FROM student_marks WHERE owner_id = ? AND roll_number = ?",
                    ownerId, student.getRollNumber());
            insertMarks(student);
        });
        NavigableMap<Integer, Student> copy = new TreeMap<>(students);
        copy.put(student.getRollNumber(), student);
        students = copy;
    }

    @Override
    public Student delete(int rollNumber) throws DataAccessException, StudentNotFoundException {
        Student existing = students.get(rollNumber);
        if (existing == null) {
            throw new StudentNotFoundException(rollNumber);
        }
        write("The student could not be deleted.", () -> {
            jdbc.update("DELETE FROM student_marks WHERE owner_id = ? AND roll_number = ?", ownerId, rollNumber);
            jdbc.update("DELETE FROM students WHERE owner_id = ? AND roll_number = ?", ownerId, rollNumber);
        });
        NavigableMap<Integer, Student> copy = new TreeMap<>(students);
        copy.remove(rollNumber);
        students = copy;
        return existing;
    }

    @Override
    public void replaceAll(List<Student> replacements) throws DataAccessException {
        NavigableMap<Integer, Student> copy = new TreeMap<>();
        int next = nextRollNumber;
        for (Student student : replacements) {
            int roll = student.getRollNumber();
            if (copy.containsKey(roll) || roll < nextRollNumber) {
                throw new DuplicateRollNumberException(roll);
            }
            copy.put(roll, student);
            next = Math.max(next, roll + 1);
        }
        int newNext = next;
        write("The student records could not be replaced.", () -> {
            jdbc.update("DELETE FROM student_marks WHERE owner_id = ?", ownerId);
            jdbc.update("DELETE FROM students WHERE owner_id = ?", ownerId);
            for (Student student : replacements) {
                insertRow(student);
            }
            saveNextRollNumber(newNext);
        });
        students = copy;
        nextRollNumber = newNext;
    }

    /**
     * Replaces every student with the given ones, keeping their roll numbers.
     * Used when importing the desktop app's data. The counter becomes the larger of
     * the current counter and {@code importedNextRollNumber}.
     */
    public void replaceAllKeepingRollNumbers(List<Student> replacements, int importedNextRollNumber)
            throws DataAccessException {
        NavigableMap<Integer, Student> copy = new TreeMap<>();
        int next = Math.max(nextRollNumber, importedNextRollNumber);
        for (Student student : replacements) {
            if (copy.put(student.getRollNumber(), student) != null) {
                throw new DuplicateRollNumberException(student.getRollNumber());
            }
            next = Math.max(next, student.getRollNumber() + 1);
        }
        int newNext = next;
        write("The imported records could not be saved.", () -> {
            jdbc.update("DELETE FROM student_marks WHERE owner_id = ?", ownerId);
            jdbc.update("DELETE FROM students WHERE owner_id = ?", ownerId);
            for (Student student : replacements) {
                insertRow(student);
            }
            saveNextRollNumber(newNext);
        });
        students = copy;
        nextRollNumber = newNext;
    }

    @Override
    public String createBackup(String reason) throws DataAccessException {
        if (students.isEmpty()) {
            return "There were no records yet, so no backup was needed.";
        }
        String label = reason == null || reason.isBlank() ? "manual" : reason.trim();
        if (label.length() > 100) {
            label = label.substring(0, 100);
        }
        String content = StudentsJson.write(findAll(), nextRollNumber);
        String finalLabel = label;
        write("A backup of the student records could not be created.", () -> {
            jdbc.update("INSERT INTO backups (owner_id, created_at, reason, content) VALUES (?, ?, ?, ?)",
                    ownerId, OffsetDateTime.now(clock).withOffsetSameInstant(ZoneOffset.UTC), finalLabel, content);
            jdbc.update("DELETE FROM backups WHERE owner_id = ? AND id NOT IN ("
                    + "SELECT id FROM (SELECT id FROM backups WHERE owner_id = ? ORDER BY id DESC LIMIT "
                    + BACKUPS_KEPT + ") AS kept)", ownerId, ownerId);
        });
        return "An online backup was saved (" + finalLabel + ").";
    }

    @Override
    public String describeLocation() {
        return "Online database";
    }

    // ------------------------------------------------------------------ internals

    private void insertRow(Student student) {
        jdbc.update("INSERT INTO students (owner_id, roll_number, name, date_of_birth, remarks) VALUES (?, ?, ?, ?, ?)",
                ownerId, student.getRollNumber(), student.getName(), Date.valueOf(student.getDateOfBirth()),
                student.getRemarks());
        insertMarks(student);
    }

    private void insertMarks(Student student) {
        List<Object[]> rows = new ArrayList<>();
        student.getMarks().forEach((subjectId, marks) ->
                rows.add(new Object[]{ownerId, student.getRollNumber(), subjectId, marks}));
        if (!rows.isEmpty()) {
            jdbc.batchUpdate("INSERT INTO student_marks (owner_id, roll_number, subject_id, marks) VALUES (?, ?, ?, ?)",
                    rows);
        }
    }

    private void saveNextRollNumber(int next) {
        jdbc.update("UPDATE workspaces SET next_roll_number = ? WHERE owner_id = ?", next, ownerId);
    }

    private static void write(String userMessage, Runnable action) throws DataAccessException {
        try {
            action.run();
        } catch (org.springframework.dao.DataAccessException e) {
            throw new DataAccessException(userMessage + " The database could not be reached or refused the change; "
                    + "nothing was saved. Please try again.", e);
        }
    }
}
