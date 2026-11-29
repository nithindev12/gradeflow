package com.gradeflow.service;

import com.gradeflow.config.AppSettings;
import com.gradeflow.exception.DataAccessException;
import com.gradeflow.exception.ValidationException;
import com.gradeflow.model.ActivityType;
import com.gradeflow.model.Student;
import com.gradeflow.model.Subject;
import com.gradeflow.repository.SettingsRepository;
import com.gradeflow.repository.StudentRepository;
import com.gradeflow.util.Formatters;
import com.gradeflow.util.TextUtils;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

/**
 * Owns the current {@link AppSettings} (the single authoritative subject list and
 * grading scale) and saves changes.
 *
 * <p>Changing settings never edits or deletes student records. Results are
 * always calculated on demand from the stored marks, so every screen
 * recalculates automatically after a change:</p>
 * <ul>
 *   <li>A newly added subject is <em>pending</em> for existing students (their SGPA
 *       shows as Pending until the new marks are entered).</li>
 *   <li>Marks of a removed subject stay in the data file but are no longer counted;
 *       they return if a subject with the same name is added again.</li>
 *   <li>Maximum marks cannot be lowered below marks that are already recorded.</li>
 * </ul>
 * <p>{@link #describeImpact(AppSettings)} lists these consequences so the UI can
 * warn the user before saving.</p>
 */
public class SettingsService {

    public static final String FIELD_SUBJECTS = "subjects";

    private final SettingsRepository repository;
    private final StudentRepository students;
    private final ActivityLog activityLog;
    private final List<Runnable> listeners = new CopyOnWriteArrayList<>();
    private volatile AppSettings current;

    public SettingsService(SettingsRepository repository, AppSettings initial,
                           StudentRepository students, ActivityLog activityLog) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.current = Objects.requireNonNull(initial, "initial");
        this.students = Objects.requireNonNull(students, "students");
        this.activityLog = Objects.requireNonNull(activityLog, "activityLog");
    }

    public AppSettings getSettings() {
        return current;
    }

    public List<Subject> getSubjects() {
        return current.getSubjects();
    }

    /**
     * Saves new settings after checking they are compatible with existing records.
     * On failure nothing is changed.
     */
    public void updateSettings(AppSettings updated) throws ValidationException, DataAccessException {
        Objects.requireNonNull(updated, "updated");
        checkCompatibleWithRecords(updated);
        repository.save(updated);
        current = updated;
        activityLog.record(ActivityType.SETTINGS_CHANGED, "Updated settings for " + updated.getClassName()
                + " (" + updated.getSubjects().size() + " subjects, " + updated.getTotalCredits() + " credits)");
        listeners.forEach(Runnable::run);
    }

    /** Throws if {@code updated} would make marks that are already stored invalid. */
    public void checkCompatibleWithRecords(AppSettings updated) throws ValidationException {
        List<Student> all = students.findAll();
        Map<String, String> errors = new LinkedHashMap<>();
        for (int i = 0; i < updated.getSubjects().size(); i++) {
            Subject subject = updated.getSubjects().get(i);
            int highest = all.stream()
                    .mapToInt(s -> s.getMark(subject.getId()).orElse(0))
                    .max().orElse(0);
            if (subject.getMaxMarks() < highest) {
                errors.put(SettingsValidator.subjectField(i, SettingsValidator.SUBJECT_MAX),
                        subject.getName() + ": maximum marks cannot be lower than " + highest
                                + ", the highest marks already recorded.");
            }
        }
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
    }

    /**
     * Plain-language consequences of saving {@code updated} for the existing
     * student records. Empty when there are no records or nothing academic changes.
     */
    public List<String> describeImpact(AppSettings updated) {
        int count = students.count();
        if (count == 0) {
            return List.of();
        }
        String everyone = Formatters.plural(count, "student", "students");
        List<String> notes = new ArrayList<>();
        List<String> added = updated.getSubjects().stream()
                .filter(s -> current.findSubject(s.getId()).isEmpty())
                .map(Subject::getName).collect(Collectors.toList());
        List<String> removed = current.getSubjects().stream()
                .filter(s -> updated.findSubject(s.getId()).isEmpty())
                .map(Subject::getName).collect(Collectors.toList());
        List<String> reweighted = new ArrayList<>();
        for (Subject subject : updated.getSubjects()) {
            Optional<Subject> before = current.findSubject(subject.getId());
            if (before.isPresent() && (before.get().getCredits() != subject.getCredits()
                    || before.get().getMaxMarks() != subject.getMaxMarks())) {
                reweighted.add(subject.getName());
            }
        }
        if (!added.isEmpty()) {
            notes.add("New " + (added.size() == 1 ? "subject " : "subjects ") + TextUtils.joinNatural(added)
                    + " will be pending for all " + everyone + " until marks are entered, so their SGPA will show as Pending.");
        }
        if (!removed.isEmpty()) {
            notes.add("Removed " + (removed.size() == 1 ? "subject " : "subjects ") + TextUtils.joinNatural(removed)
                    + " will no longer count towards totals or SGPA. Their marks stay in the data file and return "
                    + "if a subject with the same name is added again.");
        }
        if (!reweighted.isEmpty()) {
            notes.add("Credits or maximum marks change for " + TextUtils.joinNatural(reweighted)
                    + "; grades and SGPAs of all " + everyone + " will be recalculated.");
        }
        if (!updated.getGradingPolicy().equals(current.getGradingPolicy())) {
            notes.add("The grading scale changes; grades, grade points and SGPAs of all " + everyone
                    + " will be recalculated.");
        }
        return notes;
    }

    public String describeLocation() {
        return repository.describeLocation();
    }

    public void addChangeListener(Runnable listener) {
        listeners.add(Objects.requireNonNull(listener, "listener"));
    }
}
