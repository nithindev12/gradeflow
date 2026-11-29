package com.gradeflow.service;

import com.gradeflow.exception.DataAccessException;
import com.gradeflow.exception.StudentNotFoundException;
import com.gradeflow.exception.ValidationException;
import com.gradeflow.model.ActivityType;
import com.gradeflow.model.Student;
import com.gradeflow.model.Subject;
import com.gradeflow.repository.StudentRepository;
import com.gradeflow.service.StudentValidator.ValidStudentData;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

/**
 * Use cases for student records: add, edit, delete, search.
 *
 * <p>The service validates input, assigns roll numbers, delegates storage to a
 * {@link StudentRepository} and notifies listeners (the screens) after every
 * successful change. It contains no Swing code and no file handling.</p>
 */
public class StudentService {

    private final StudentRepository repository;
    private final SettingsService settings;
    private final StudentValidator validator;
    private final ActivityLog activityLog;
    private final List<Runnable> listeners = new CopyOnWriteArrayList<>();

    public StudentService(StudentRepository repository, SettingsService settings,
                          StudentValidator validator, ActivityLog activityLog) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.validator = Objects.requireNonNull(validator, "validator");
        this.activityLog = Objects.requireNonNull(activityLog, "activityLog");
    }

    // ---------------------------------------------------------------- queries

    /** All students ordered by roll number. */
    public List<Student> getAllStudents() {
        return repository.findAll();
    }

    public int count() {
        return repository.count();
    }

    public Optional<Student> findStudent(int rollNumber) {
        return repository.findByRollNumber(rollNumber);
    }

    public Student getStudent(int rollNumber) throws StudentNotFoundException {
        return repository.findByRollNumber(rollNumber).orElseThrow(() -> new StudentNotFoundException(rollNumber));
    }

    /** The roll number that will be given to the next student added. */
    public int peekNextRollNumber() {
        return repository.peekNextRollNumber();
    }

    /** Students whose roll number equals, or whose name contains, the query. Blank query returns everyone. */
    public List<Student> search(String query) {
        return repository.findAll().stream().filter(s -> matchesQuery(s, query)).collect(Collectors.toList());
    }

    /**
     * Search rule shared by {@link #search(String)} and the student table's filter:
     * a number matches a roll number exactly (a leading "#" is allowed); any text
     * matches names case-insensitively.
     */
    public static boolean matchesQuery(Student student, String query) {
        if (query == null || query.isBlank()) {
            return true;
        }
        String q = query.trim().toLowerCase(Locale.ROOT);
        String digits = q.startsWith("#") ? q.substring(1).trim() : q;
        if (!digits.isEmpty() && digits.chars().allMatch(Character::isDigit)
                && digits.equals(String.valueOf(student.getRollNumber()))) {
            return true;
        }
        return student.getName().toLowerCase(Locale.ROOT).contains(q);
    }

    // ---------------------------------------------------------------- commands

    /** Validates and saves a new student with the next roll number. */
    public Student addStudent(StudentInput input) throws ValidationException, DataAccessException {
        ValidStudentData data = validator.validate(input, settings.getSubjects());
        Student student = toStudent(repository.peekNextRollNumber(), data);
        repository.insert(student);
        activityLog.record(ActivityType.STUDENT_ADDED, "Added " + describe(student));
        fireChanged();
        return student;
    }

    /** Validates and saves several students in one write (all or nothing). */
    public List<Student> addStudents(List<StudentInput> inputs) throws ValidationException, DataAccessException {
        List<Student> created = buildNewStudents(inputs);
        repository.insertAll(created);
        if (!created.isEmpty()) {
            activityLog.record(ActivityType.STUDENT_ADDED, "Added " + created.size() + " students");
            fireChanged();
        }
        return created;
    }

    /** Validates and saves changes to an existing student. The roll number never changes. */
    public Student updateStudent(int rollNumber, StudentInput input)
            throws ValidationException, StudentNotFoundException, DataAccessException {
        Student existing = getStudent(rollNumber); // fail fast with a clear message if it was deleted meanwhile
        ValidStudentData data = validator.validate(input, settings.getSubjects());
        Student updated = new Student(rollNumber, data.getName(), data.getDateOfBirth(), data.getRemarks(),
                keepUnconfiguredMarks(existing, data.getMarks()));
        repository.update(updated);
        activityLog.record(ActivityType.STUDENT_UPDATED, "Updated " + describe(updated));
        fireChanged();
        return updated;
    }

    /** Deletes a student. The roll number is retired and will not be given to anyone else. */
    public Student deleteStudent(int rollNumber) throws StudentNotFoundException, DataAccessException {
        Student removed = repository.delete(rollNumber);
        activityLog.record(ActivityType.STUDENT_DELETED, "Deleted " + describe(removed));
        fireChanged();
        return removed;
    }

    /**
     * Backs up the current records, then replaces them all with new students in a
     * single write. Used to load the demonstration dataset.
     *
     * @return the new students
     */
    public List<Student> replaceAllStudents(List<StudentInput> inputs, String reason)
            throws ValidationException, DataAccessException {
        List<Student> replacements = buildNewStudents(inputs);
        int previousCount = repository.count();
        if (previousCount > 0) {
            repository.createBackup("before-" + reason);
        }
        repository.replaceAll(replacements);
        activityLog.record(ActivityType.DATA_RESET, previousCount > 0
                ? "Replaced " + previousCount + " records with " + replacements.size() + " " + reason + " students (backup saved)"
                : "Loaded " + replacements.size() + " " + reason + " students");
        fireChanged();
        return replacements;
    }

    /** Backs up and then removes every student record. Roll numbers keep counting upwards. */
    public int deleteAllStudents() throws DataAccessException {
        int removed = repository.count();
        if (removed == 0) {
            return 0;
        }
        repository.createBackup("before-delete-all");
        repository.replaceAll(List.of());
        activityLog.record(ActivityType.DATA_RESET, "Deleted all " + removed + " student records (backup saved)");
        fireChanged();
        return removed;
    }

    /** Copies the records file to the backups folder. */
    public String createBackup() throws DataAccessException {
        return repository.createBackup("manual");
    }

    public String describeLocation() {
        return repository.describeLocation();
    }

    /**
     * Number of students whose recorded marks all belong to subjects that are not in
     * the current subject list, e.g. records created by an earlier version of GradeFlow
     * with a different set of subjects. Such records are kept unchanged and simply show
     * as incomplete until marks for the current subjects are entered.
     */
    public int countRecordsFromEarlierSubjectList() {
        Set<String> configured = settings.getSubjects().stream().map(Subject::getId).collect(Collectors.toSet());
        return (int) repository.findAll().stream()
                .filter(s -> !s.getMarks().isEmpty() && s.getMarks().keySet().stream().noneMatch(configured::contains))
                .count();
    }

    /** Re-validates raw marks into a map for the given subjects, dropping invalid entries. */
    public static Map<String, Integer> parseValidMarks(Map<String, String> rawMarks, List<Subject> subjects) {
        Map<String, Integer> marks = new LinkedHashMap<>();
        for (Subject subject : subjects) {
            StudentValidator.MarkCheck check = StudentValidator.checkMark(rawMarks.get(subject.getId()), subject);
            if (check.isValid()) {
                marks.put(subject.getId(), check.getValue());
            }
        }
        return marks;
    }

    public void addChangeListener(Runnable listener) {
        listeners.add(Objects.requireNonNull(listener, "listener"));
    }

    // ---------------------------------------------------------------- helpers

    private List<Student> buildNewStudents(List<StudentInput> inputs) throws ValidationException {
        List<Student> created = new ArrayList<>();
        int roll = repository.peekNextRollNumber();
        for (StudentInput input : inputs) {
            created.add(toStudent(roll++, validator.validate(input, settings.getSubjects())));
        }
        return created;
    }

    /**
     * Marks recorded for subjects that are no longer configured (for example after a
     * subject was removed in Settings) are kept, so editing a student never silently
     * deletes data. They are ignored by every calculation until the subject returns.
     */
    private Map<String, Integer> keepUnconfiguredMarks(Student existing, Map<String, Integer> editedMarks) {
        Set<String> configured = settings.getSubjects().stream().map(Subject::getId).collect(Collectors.toSet());
        Map<String, Integer> merged = new LinkedHashMap<>(editedMarks);
        existing.getMarks().forEach((subjectId, marks) -> {
            if (!configured.contains(subjectId)) {
                merged.put(subjectId, marks);
            }
        });
        return merged;
    }

    private static Student toStudent(int rollNumber, ValidStudentData data) {
        return new Student(rollNumber, data.getName(), data.getDateOfBirth(), data.getRemarks(), data.getMarks());
    }

    private static String describe(Student student) {
        return student.getName() + " (Roll " + student.getRollNumber() + ")";
    }

    private void fireChanged() {
        listeners.forEach(Runnable::run);
    }
}
