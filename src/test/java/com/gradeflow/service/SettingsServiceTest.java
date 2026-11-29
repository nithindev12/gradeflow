package com.gradeflow.service;

import com.gradeflow.AppContext;
import com.gradeflow.TestFixtures;
import com.gradeflow.config.AppSettings;
import com.gradeflow.config.GradeBand;
import com.gradeflow.exception.ValidationException;
import com.gradeflow.model.ResultStatus;
import com.gradeflow.model.StudentResult;
import com.gradeflow.model.Subject;
import com.gradeflow.service.SettingsInput.GradeBandInput;
import com.gradeflow.service.SettingsInput.SubjectInput;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static com.gradeflow.TestFixtures.SGPA_NINE;
import static com.gradeflow.TestFixtures.input;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SettingsServiceTest {

    @TempDir
    Path dataFolder;

    private final SettingsValidator validator = new SettingsValidator();

    private static List<SubjectInput> defaultSubjects() {
        List<SubjectInput> subjects = new ArrayList<>();
        for (Subject subject : AppSettings.defaultSubjects()) {
            subjects.add(new SubjectInput(subject.getId(), subject.getName(),
                    String.valueOf(subject.getCredits()), String.valueOf(subject.getMaxMarks())));
        }
        return subjects;
    }

    private static List<GradeBandInput> defaultBands() {
        List<GradeBandInput> bands = new ArrayList<>();
        for (GradeBand band : AppSettings.defaults().getGradingPolicy().getBands()) {
            bands.add(new GradeBandInput(band.getLabel(), String.valueOf((int) band.getMinPercentage()),
                    String.valueOf(band.getGradePoint())));
        }
        return bands;
    }

    private static SettingsInput settings(List<SubjectInput> subjects, List<GradeBandInput> bands) {
        AppSettings defaults = AppSettings.defaults();
        return new SettingsInput(defaults.getInstitutionName(), defaults.getClassName(), defaults.getAcademicYear(),
                subjects, bands, "F");
    }

    private static SettingsInput withSubjects(List<SubjectInput> subjects) {
        return settings(subjects, defaultBands());
    }

    private static SettingsInput withYear(String year) {
        SettingsInput base = withSubjects(defaultSubjects());
        return new SettingsInput(base.getInstitutionName(), base.getClassName(), year,
                base.getSubjects(), base.getGradeBands(), base.getFailLabel());
    }

    private static StudentResult result(AppContext context, int roll) {
        return context.getMarksheetService().findResult(roll).orElseThrow();
    }

    @Test
    void validatorRebuildsTheDefaults() throws ValidationException {
        assertEquals(AppSettings.defaults(), validator.validate(withSubjects(defaultSubjects())));
    }

    @Test
    void validatorExplainsSubjectProblems() {
        List<SubjectInput> subjects = List.of(
                new SubjectInput(TestFixtures.LAPLACE, "Laplace Transforms", "ten", "100"),
                new SubjectInput(TestFixtures.DISCRETE, "Discrete Mathematical Structures", "25", "100"),
                new SubjectInput(TestFixtures.DDCO, "laplace transforms", "4", "100"),
                new SubjectInput(TestFixtures.DATA_STRUCTURES, "Data Structures + Data Structures Lab", "4", "0"),
                new SubjectInput(TestFixtures.OOP, " ", "4", "100"));
        Map<String, String> errors = assertThrows(ValidationException.class,
                () -> validator.validate(withSubjects(subjects))).getFieldErrors();
        assertTrue(errors.get(SettingsValidator.subjectField(0, SettingsValidator.SUBJECT_CREDITS)).contains("0 to 20"));
        assertTrue(errors.containsKey(SettingsValidator.subjectField(1, SettingsValidator.SUBJECT_CREDITS)));
        assertTrue(errors.get(SettingsValidator.subjectField(2, SettingsValidator.SUBJECT_NAME)).contains("more than once"));
        assertTrue(errors.containsKey(SettingsValidator.subjectField(3, SettingsValidator.SUBJECT_MAX)));
        assertTrue(errors.containsKey(SettingsValidator.subjectField(4, SettingsValidator.SUBJECT_NAME)));
    }

    @Test
    void aSemesterMustHaveCredits() {
        List<SubjectInput> subjects = List.of(new SubjectInput(null, "Seminar", "0", "100"),
                new SubjectInput(null, "Audit Course", "0", "100"));
        Map<String, String> errors = assertThrows(ValidationException.class,
                () -> validator.validate(withSubjects(subjects))).getFieldErrors();
        assertTrue(errors.containsKey(SettingsService.FIELD_SUBJECTS));
    }

    @Test
    void validatorRejectsOverlappingOrInconsistentGrades() {
        List<GradeBandInput> bands = List.of(
                new GradeBandInput("O", "90", "10"),
                new GradeBandInput("A+", "90", "9"),   // overlaps O
                new GradeBandInput("A", "70", "11"),   // above the 10-point maximum
                new GradeBandInput("B", "60", "8"),
                new GradeBandInput("C", "50", "9"),    // worth more than the grade above
                new GradeBandInput("o", "45", "4"));   // duplicate label
        SettingsInput input = new SettingsInput("Institute", "SEM 3 A", "2026-2027", defaultSubjects(), bands, "");
        Map<String, String> errors = assertThrows(ValidationException.class, () -> validator.validate(input))
                .getFieldErrors();
        assertTrue(errors.get(SettingsValidator.gradeField(1, SettingsValidator.GRADE_MIN)).contains("lower than"));
        assertTrue(errors.containsKey(SettingsValidator.gradeField(2, SettingsValidator.GRADE_POINT)));
        assertTrue(errors.get(SettingsValidator.gradeField(4, SettingsValidator.GRADE_POINT)).contains("more grade points"));
        assertTrue(errors.containsKey(SettingsValidator.gradeField(5, SettingsValidator.GRADE_LABEL)));
        assertTrue(errors.containsKey(SettingsValidator.FIELD_FAIL_LABEL));
    }

    @Test
    void academicYearFormats() throws ValidationException {
        for (String year : List.of("2026-2027", "2026\u20132027", "2026-27", "Odd Semester")) {
            assertEquals(year, validator.validate(withYear(year)).getAcademicYear());
        }
        assertThrows(ValidationException.class, () -> validator.validate(withYear("2026-2028")));
    }

    @Test
    void newSubjectsGetUniqueIds() throws ValidationException {
        List<SubjectInput> subjects = new ArrayList<>(defaultSubjects());
        subjects.add(new SubjectInput(null, "Technical Seminar", "1", "50"));
        AppSettings settings = validator.validate(withSubjects(subjects));
        assertEquals("technical-seminar", settings.getSubjects().get(7).getId());
        assertEquals(22, settings.getTotalCredits());
    }

    @Test
    void settingsArePersisted() throws Exception {
        AppContext context = TestFixtures.openContext(dataFolder);
        List<SubjectInput> subjects = new ArrayList<>(defaultSubjects());
        subjects.add(new SubjectInput(null, "Technical Seminar", "1", "50"));
        context.getSettingsService().updateSettings(validator.validate(withSubjects(subjects)));

        AppContext restarted = TestFixtures.openContext(dataFolder);
        assertEquals("Technical Seminar", restarted.getSettingsService().getSubjects().get(7).getName());
        assertEquals(1, restarted.getSettingsService().getSubjects().get(7).getCredits());
        assertEquals(22, restarted.getSettingsService().getSettings().getTotalCredits());
    }

    @Test
    void addingASubjectMakesExistingRecordsIncompleteWithoutLosingMarks() throws Exception {
        AppContext context = TestFixtures.openContext(dataFolder);
        context.getStudentService().addStudent(input("Satya Nadella", SGPA_NINE));
        assertEquals("9.00", result(context, 1).getResult().getSgpaDisplay());

        List<SubjectInput> added = new ArrayList<>(defaultSubjects());
        added.add(new SubjectInput(null, "Technical Seminar", "1", "50"));
        AppSettings updated = validator.validate(withSubjects(added));
        List<String> impact = context.getSettingsService().describeImpact(updated);
        assertEquals(1, impact.size());
        assertTrue(impact.get(0).contains("Technical Seminar") && impact.get(0).contains("Pending"), impact.get(0));

        context.getSettingsService().updateSettings(updated);
        StudentResult after = result(context, 1);
        assertEquals(ResultStatus.INCOMPLETE, after.getStatus());
        assertEquals("Pending", after.getResult().getSgpaDisplay());
        assertEquals(7, context.getStudentService().getStudent(1).getMarks().size(), "no marks were lost");
    }

    @Test
    void removingASubjectKeepsItsMarksInTheRecord() throws Exception {
        AppContext context = TestFixtures.openContext(dataFolder);
        context.getStudentService().addStudent(input("Satya Nadella", SGPA_NINE));
        List<SubjectInput> fewer = new ArrayList<>(defaultSubjects());
        fewer.remove(6); // Unix Shell Programming
        AppSettings updated = validator.validate(withSubjects(fewer));
        assertTrue(context.getSettingsService().describeImpact(updated).get(0).contains("Unix Shell Programming"));
        context.getSettingsService().updateSettings(updated);

        assertEquals(6, result(context, 1).getResult().getSubjectCount());
        assertEquals(20, result(context, 1).getResult().getTotalCredits());
        assertEquals("8.95", result(context, 1).getResult().getSgpaDisplay()); // 179 / 20
        assertEquals(91, context.getStudentService().getStudent(1).getMark(TestFixtures.UNIX).getAsInt(),
                "the removed subject's marks stay in the data file");

        context.getSettingsService().updateSettings(AppSettings.defaults());
        assertEquals("9.00", result(context, 1).getResult().getSgpaDisplay(), "restoring the subject restores the result");
    }

    @Test
    void loweringAMaximumBelowRecordedMarksIsRejected() throws Exception {
        AppContext context = TestFixtures.openContext(dataFolder);
        context.getStudentService().addStudent(input("Satya Nadella", SGPA_NINE));
        List<SubjectInput> lowered = new ArrayList<>(defaultSubjects());
        lowered.set(0, new SubjectInput(TestFixtures.LAPLACE, "Laplace Transforms", "3", "80")); // 84 recorded
        SettingsService settings = context.getSettingsService();
        assertThrows(ValidationException.class, () -> settings.updateSettings(validator.validate(withSubjects(lowered))));
        assertEquals(AppSettings.defaults(), settings.getSettings(), "nothing changed after a rejected update");
    }

    @Test
    void renamingASubjectKeepsExistingMarks() throws Exception {
        AppContext context = TestFixtures.openContext(dataFolder);
        context.getStudentService().addStudent(input("Satya Nadella", SGPA_NINE));
        List<SubjectInput> renamed = new ArrayList<>(defaultSubjects());
        renamed.set(2, new SubjectInput(TestFixtures.DDCO, "DDCO", "4", "100"));
        context.getSettingsService().updateSettings(validator.validate(withSubjects(renamed)));

        var row = result(context, 1).getResult().getSubjectResults().get(2);
        assertEquals("DDCO", row.getSubject().getName());
        assertEquals(93, row.getMarksOrZero());
        assertEquals("9.00", result(context, 1).getResult().getSgpaDisplay());
    }

    @Test
    void changingCreditsRecalculatesTheSgpa() throws Exception {
        AppContext context = TestFixtures.openContext(dataFolder);
        context.getStudentService().addStudent(input("Satya Nadella", SGPA_NINE));
        List<SubjectInput> reweighted = new ArrayList<>(defaultSubjects());
        reweighted.set(6, new SubjectInput(TestFixtures.UNIX, "Unix Shell Programming", "4", "100"));
        AppSettings updated = validator.validate(withSubjects(reweighted));
        assertTrue(context.getSettingsService().describeImpact(updated).get(0).contains("Credits"));
        context.getSettingsService().updateSettings(updated);
        // (189 - 10 + 40) / 24 = 219 / 24 = 9.125 -> 9.13
        assertEquals("9.13", result(context, 1).getResult().getSgpaDisplay());
    }

    @Test
    void changingTheGradingScaleChangesGradesAndSgpaEverywhere() throws Exception {
        AppContext context = TestFixtures.openContext(dataFolder);
        context.getStudentService().addStudent(input("Satya Nadella", SGPA_NINE));
        List<GradeBandInput> bands = new ArrayList<>(defaultBands());
        bands.set(1, new GradeBandInput("A+", "75", "9")); // 76 and 72... 76 becomes A+
        SettingsInput input = settings(defaultSubjects(), bands);
        AppSettings updated = validator.validate(input);
        assertTrue(context.getSettingsService().describeImpact(updated).stream().anyMatch(n -> n.contains("grading scale")));
        context.getSettingsService().updateSettings(updated);

        var discrete = result(context, 1).getResult().getSubjectResults().get(1);
        assertEquals("A+", discrete.getGradeDisplay());
        assertEquals(9, discrete.getGradePoint());
        assertEquals("9.14", result(context, 1).getResult().getSgpaDisplay()); // 192 / 21
    }

    @Test
    void noImpactWarningsWithoutRecords() throws Exception {
        AppContext context = TestFixtures.openContext(dataFolder);
        List<SubjectInput> added = new ArrayList<>(defaultSubjects());
        added.add(new SubjectInput(null, "Technical Seminar", "1", "50"));
        assertTrue(context.getSettingsService().describeImpact(validator.validate(withSubjects(added))).isEmpty());
    }

    @Test
    void restoringDefaultsNeverDeletesStudents() throws Exception {
        AppContext context = TestFixtures.openContext(dataFolder);
        context.getStudentService().addStudent(input("Satya Nadella", SGPA_NINE));
        context.getStudentService().addStudent(input("Fei-Fei Li", 81, 79, null, 85));
        SettingsInput custom = new SettingsInput("Another Institute", "SEM 4 B", "2027-2028",
                defaultSubjects(), defaultBands(), "F");
        context.getSettingsService().updateSettings(validator.validate(custom));
        context.getSettingsService().updateSettings(AppSettings.defaults());

        assertEquals(AppSettings.defaults(), context.getSettingsService().getSettings());
        assertEquals(2, context.getStudentService().count());
        assertEquals(2, TestFixtures.openContext(dataFolder).getStudentService().count(), "still there after a restart");
        assertFalse(context.getStudentService().getStudent(2).getMarks().isEmpty());
    }
}
