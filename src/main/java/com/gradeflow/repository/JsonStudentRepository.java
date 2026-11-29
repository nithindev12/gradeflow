package com.gradeflow.repository;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.gradeflow.exception.DataAccessException;
import com.gradeflow.exception.DataLoadException;
import com.gradeflow.exception.DuplicateRollNumberException;
import com.gradeflow.exception.StudentNotFoundException;
import com.gradeflow.model.Student;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Stores students in a single JSON file using Gson.
 *
 * <h2>File format</h2>
 * <pre>
 * {
 *   "schemaVersion": 1,
 *   "nextRollNumber": 15,
 *   "students": [
 *     { "rollNumber": 1, "name": "Aarav Sharma", "dateOfBirth": "2008-03-14",
 *       "remarks": "...", "marks": { "laplace-transforms": 84, "data-structures": 72, ... } }
 *   ]
 * }
 * </pre>
 *
 * <h2>Safety rules</h2>
 * <ul>
 *   <li>A missing file means "no students yet" and starts an empty dataset.</li>
 *   <li>A damaged file makes {@link #load()} throw, and the repository then
 *       <em>refuses every write</em>, so the damaged file is never replaced by
 *       an empty list. The user must explicitly choose
 *       {@link #recoverFromDamagedFile()}, which backs the file up first.</li>
 *   <li>Every change is written to a copy of the in-memory data first; the copy
 *       only replaces the live data after the file was saved successfully.</li>
 *   <li>{@code nextRollNumber} is persisted, and on load it is never lower
 *       than the highest stored roll number + 1.</li>
 * </ul>
 */
public class JsonStudentRepository implements StudentRepository {

    static final int SCHEMA_VERSION = 1;

    private static final Logger LOG = Logger.getLogger(JsonStudentRepository.class.getName());
    private static final Pattern ROLL_NUMBER_IN_TEXT =
            Pattern.compile("\"(?:rollNumber|nextRollNumber)\"\\s*:\\s*(\\d{1,9})");

    private final JsonFileStore store;
    private final Path backupDirectory;
    private final Gson gson = GsonFactory.create();

    private NavigableMap<Integer, Student> students = new TreeMap<>();
    private int nextRollNumber = 1;
    /** Only true after a successful load() or an explicit recovery. */
    private boolean writable;

    public JsonStudentRepository(Path file, Path backupDirectory) {
        this.store = new JsonFileStore(file);
        this.backupDirectory = Objects.requireNonNull(backupDirectory, "backupDirectory");
    }

    /**
     * Reads the records file. Must be called before any other method.
     *
     * @throws DataLoadException if the file exists but cannot be read or understood
     */
    public synchronized void load() throws DataLoadException {
        writable = false;
        Optional<String> text;
        try {
            text = store.read();
        } catch (IOException e) {
            throw new DataLoadException("GradeFlow could not open the student records file:\n" + store.getFile()
                    + "\nCheck that you have permission to read it.", e);
        }
        if (text.isEmpty()) {
            students = new TreeMap<>();
            nextRollNumber = 1;
            writable = true;
            LOG.info("No student file yet; starting with an empty dataset at " + store.getFile());
            return;
        }

        StudentFile data;
        try {
            data = gson.fromJson(text.get(), StudentFile.class);
        } catch (JsonParseException | IllegalStateException e) {
            throw new DataLoadException("The student records file is damaged and could not be read.", e);
        }
        if (data == null) {
            throw new DataLoadException("The student records file is empty or damaged.");
        }
        if (data.schemaVersion > SCHEMA_VERSION) {
            throw new DataLoadException("The student records file was created by a newer version of GradeFlow.");
        }

        NavigableMap<Integer, Student> loaded = new TreeMap<>();
        List<StudentRecord> records = data.students == null ? List.of() : data.students;
        for (int i = 0; i < records.size(); i++) {
            Student student;
            try {
                student = toStudent(records.get(i));
            } catch (IllegalArgumentException | NullPointerException | DateTimeParseException e) {
                throw new DataLoadException("Record " + (i + 1) + " in the student records file is invalid ("
                        + e.getMessage() + ").", e);
            }
            if (loaded.put(student.getRollNumber(), student) != null) {
                throw new DataLoadException("The student records file contains roll number "
                        + student.getRollNumber() + " more than once.");
            }
        }
        int highestRoll = loaded.isEmpty() ? 0 : loaded.lastKey();
        students = loaded;
        nextRollNumber = Math.max(Math.max(1, data.nextRollNumber), highestRoll + 1);
        writable = true;
        LOG.info("Loaded " + loaded.size() + " students from " + store.getFile());
    }

    /** False after a failed {@link #load()}; writes are refused until recovery. */
    public synchronized boolean isWritable() {
        return writable;
    }

    /**
     * Recovery path chosen by the user after a failed load: the damaged file is
     * copied to the backup folder, then an empty dataset is saved in its place.
     * The roll-number counter continues after the highest roll number that can
     * still be found in the damaged text, so old roll numbers are not reissued.
     *
     * @return the backup file, or {@code null} if there was no file to back up
     */
    public synchronized Path recoverFromDamagedFile() throws DataAccessException {
        Path backup;
        try {
            backup = store.backupTo(backupDirectory, "damaged").orElse(null);
        } catch (IOException e) {
            throw new DataAccessException("The damaged student file could not be backed up, so it was left untouched.", e);
        }
        int salvagedNext = salvageNextRollNumber();
        NavigableMap<Integer, Student> empty = new TreeMap<>();
        write(empty, salvagedNext);
        students = empty;
        nextRollNumber = salvagedNext;
        writable = true;
        LOG.warning("Recovered from damaged student file; backup at " + backup + ", next roll number " + salvagedNext);
        return backup;
    }

    @Override
    public synchronized List<Student> findAll() {
        return List.copyOf(students.values());
    }

    @Override
    public synchronized Optional<Student> findByRollNumber(int rollNumber) {
        return Optional.ofNullable(students.get(rollNumber));
    }

    @Override
    public synchronized boolean existsByRollNumber(int rollNumber) {
        return students.containsKey(rollNumber);
    }

    @Override
    public synchronized int count() {
        return students.size();
    }

    @Override
    public synchronized int peekNextRollNumber() {
        return nextRollNumber;
    }

    @Override
    public synchronized void insert(Student student) throws DataAccessException {
        insertAll(List.of(student));
    }

    @Override
    public synchronized void insertAll(List<Student> newStudents) throws DataAccessException {
        ensureWritable();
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
        commit(copy, next);
    }

    @Override
    public synchronized void update(Student student) throws DataAccessException, StudentNotFoundException {
        ensureWritable();
        if (!students.containsKey(student.getRollNumber())) {
            throw new StudentNotFoundException(student.getRollNumber());
        }
        NavigableMap<Integer, Student> copy = new TreeMap<>(students);
        copy.put(student.getRollNumber(), student);
        commit(copy, nextRollNumber);
    }

    @Override
    public synchronized Student delete(int rollNumber) throws DataAccessException, StudentNotFoundException {
        ensureWritable();
        Student existing = students.get(rollNumber);
        if (existing == null) {
            throw new StudentNotFoundException(rollNumber);
        }
        NavigableMap<Integer, Student> copy = new TreeMap<>(students);
        copy.remove(rollNumber);
        commit(copy, nextRollNumber);
        return existing;
    }

    @Override
    public synchronized void replaceAll(List<Student> replacements) throws DataAccessException {
        ensureWritable();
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
        commit(copy, next);
    }

    @Override
    public synchronized String createBackup(String reason) throws DataAccessException {
        try {
            Optional<Path> backup = store.backupTo(backupDirectory, reason);
            return backup.map(Path::toString).orElse("No records file existed yet, so no backup was needed.");
        } catch (IOException e) {
            throw new DataAccessException("A backup of the student records could not be created.", e);
        }
    }

    @Override
    public String describeLocation() {
        return store.getFile().toString();
    }

    // ------------------------------------------------------------------ internals

    private void ensureWritable() throws DataAccessException {
        if (!writable) {
            throw new DataAccessException("Saving is disabled because the student records could not be loaded. "
                    + "This protects your existing file from being overwritten.");
        }
    }

    private void commit(NavigableMap<Integer, Student> newState, int newNextRoll) throws DataAccessException {
        write(newState, newNextRoll);
        students = newState;
        nextRollNumber = newNextRoll;
    }

    private void write(NavigableMap<Integer, Student> state, int next) throws DataAccessException {
        StudentFile file = new StudentFile();
        file.schemaVersion = SCHEMA_VERSION;
        file.nextRollNumber = next;
        file.students = new ArrayList<>();
        for (Student student : state.values()) {
            file.students.add(toRecord(student));
        }
        try {
            store.writeAtomically(gson.toJson(file));
        } catch (IOException e) {
            LOG.log(Level.SEVERE, "Failed to write " + store.getFile(), e);
            throw new DataAccessException("Your changes could not be saved to:\n" + store.getFile()
                    + "\nCheck that the disk is not full and the folder is writable. Nothing was changed.", e);
        }
    }

    private int salvageNextRollNumber() {
        int highest = 0;
        try {
            String text = store.read().orElse("");
            Matcher matcher = ROLL_NUMBER_IN_TEXT.matcher(text);
            while (matcher.find()) {
                highest = Math.max(highest, Integer.parseInt(matcher.group(1)));
            }
        } catch (IOException | NumberFormatException e) {
            LOG.log(Level.WARNING, "Could not scan damaged file for roll numbers", e);
        }
        // "nextRollNumber" is already the next value; "rollNumber" needs +1. Using +1 for both is always safe.
        return Math.max(1, highest + 1);
    }

    private static Student toStudent(StudentRecord record) {
        Objects.requireNonNull(record, "empty record");
        if (record.dateOfBirth == null) {
            throw new IllegalArgumentException("date of birth is missing");
        }
        Map<String, Integer> marks = record.marks == null ? Map.of() : record.marks;
        return new Student(record.rollNumber, record.name, LocalDate.parse(record.dateOfBirth),
                record.remarks, marks);
    }

    private static StudentRecord toRecord(Student student) {
        StudentRecord record = new StudentRecord();
        record.rollNumber = student.getRollNumber();
        record.name = student.getName();
        record.dateOfBirth = student.getDateOfBirth().toString();
        record.remarks = student.getRemarks();
        record.marks = new LinkedHashMap<>(student.getMarks());
        return record;
    }

    // ------------------------------------------------------------------ JSON shape

    /** Persistence DTO: the exact shape of students.json. */
    static final class StudentFile {
        int schemaVersion;
        int nextRollNumber;
        List<StudentRecord> students;
    }

    /** Persistence DTO for one student. Converted to/from the immutable domain {@link Student}. */
    static final class StudentRecord {
        int rollNumber;
        String name;
        String dateOfBirth;
        String remarks;
        Map<String, Integer> marks;
    }
}
