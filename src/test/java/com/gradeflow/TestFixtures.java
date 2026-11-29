package com.gradeflow;

import com.gradeflow.config.AppPaths;
import com.gradeflow.config.AppSettings;
import com.gradeflow.exception.DataLoadException;
import com.gradeflow.model.Student;
import com.gradeflow.model.Subject;
import com.gradeflow.repository.JsonActivityRepository;
import com.gradeflow.repository.JsonSettingsRepository;
import com.gradeflow.repository.JsonStudentRepository;
import com.gradeflow.service.StudentInput;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Shared helpers for tests: a fixed clock, quick builders for the seven default
 * SEM 3 subjects, and a real application context in a temporary folder.
 *
 * <p>Marks are always given in the default subject order: Laplace Transforms,
 * Discrete Mathematical Structures, Digital Design and Computer Organization,
 * Data Structures + Lab, Object Oriented Programming + Lab, Universal Human
 * Values, Unix Shell Programming. A {@code null} mark means "not entered".</p>
 */
public final class TestFixtures {

    /** "Today" for every test: 15 June 2026. */
    public static final Clock CLOCK = Clock.fixed(Instant.parse("2026-06-15T10:00:00Z"), ZoneOffset.UTC);

    /** Ids of the default subjects, in order. */
    public static final List<String> SUBJECT_IDS = AppSettings.defaultSubjects().stream().map(Subject::getId).toList();

    public static final String LAPLACE = SUBJECT_IDS.get(0);
    public static final String DISCRETE = SUBJECT_IDS.get(1);
    public static final String DDCO = SUBJECT_IDS.get(2);
    public static final String DATA_STRUCTURES = SUBJECT_IDS.get(3);
    public static final String OOP = SUBJECT_IDS.get(4);
    public static final String UHV = SUBJECT_IDS.get(5);
    public static final String UNIX = SUBJECT_IDS.get(6);

    /** Marks giving grade points 9, 8, 10, 8, 9, 10, 10: weighted 189 over 21 credits, SGPA 9.00. */
    public static final Integer[] SGPA_NINE = {84, 76, 93, 72, 88, 95, 91};

    private TestFixtures() {
    }

    /** Marks for the default subjects in order; {@code null} leaves a subject out (pending). */
    public static Map<String, Integer> marks(Integer... values) {
        if (values.length > SUBJECT_IDS.size()) {
            throw new IllegalArgumentException("At most " + SUBJECT_IDS.size() + " marks");
        }
        Map<String, Integer> marks = new LinkedHashMap<>();
        for (int i = 0; i < values.length; i++) {
            if (values[i] != null) {
                marks.put(SUBJECT_IDS.get(i), values[i]);
            }
        }
        return marks;
    }

    /** The same marks for every default subject. */
    public static Integer[] all(int mark) {
        Integer[] values = new Integer[SUBJECT_IDS.size()];
        java.util.Arrays.fill(values, mark);
        return values;
    }

    public static Student student(int roll, String name, Integer... marks) {
        return new Student(roll, name, LocalDate.of(2006, 3, 14), "", marks(marks));
    }

    /** Raw form input for the default subjects; a blank or missing string means "not entered". */
    public static StudentInput input(String name, String dateOfBirth, String... marks) {
        Map<String, String> raw = new LinkedHashMap<>();
        for (int i = 0; i < SUBJECT_IDS.size(); i++) {
            raw.put(SUBJECT_IDS.get(i), i < marks.length ? marks[i] : "");
        }
        return new StudentInput(name, dateOfBirth, "", raw);
    }

    public static StudentInput input(String name, Integer... marks) {
        String[] text = new String[marks.length];
        for (int i = 0; i < marks.length; i++) {
            text[i] = marks[i] == null ? "" : String.valueOf(marks[i]);
        }
        return input(name, "14/03/2006", text);
    }

    /** Writes student records straight into a data folder's students file (e.g. records from an earlier version). */
    public static void seedStudents(Path dataFolder, Student... students) throws Exception {
        AppPaths paths = new AppPaths(dataFolder);
        JsonStudentRepository repository = new JsonStudentRepository(paths.getStudentsFile(), paths.getBackupDirectory());
        repository.load();
        repository.insertAll(List.of(students));
    }

    /**
     * Opens the real application wiring (repositories + services) on a data folder,
     * exactly as the application does at start-up. Opening the same folder again
     * simulates restarting the application.
     */
    public static AppContext openContext(Path dataFolder) throws DataLoadException {
        AppPaths paths = new AppPaths(dataFolder);
        JsonSettingsRepository settingsRepository =
                new JsonSettingsRepository(paths.getSettingsFile(), paths.getBackupDirectory());
        AppSettings settings = settingsRepository.loadOrRecover().settings();
        JsonStudentRepository studentRepository =
                new JsonStudentRepository(paths.getStudentsFile(), paths.getBackupDirectory());
        studentRepository.load();
        JsonActivityRepository activityRepository = new JsonActivityRepository(paths.getActivityFile());
        return new AppContext(paths, CLOCK, studentRepository, settingsRepository, settings,
                activityRepository, activityRepository.load());
    }
}
