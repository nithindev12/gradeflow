package com.gradeflow.service;

import com.gradeflow.config.AppSettings;
import com.gradeflow.exception.StudentNotFoundException;
import com.gradeflow.model.AcademicResult;
import com.gradeflow.model.Marksheet;
import com.gradeflow.model.ResultsReport;
import com.gradeflow.model.Student;
import com.gradeflow.model.StudentResult;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Produces calculated results and marksheets from the stored students and the
 * current settings, always through the single {@link ResultCalculator}.
 */
public class MarksheetService {

    private final StudentService students;
    private final SettingsService settings;
    private final ResultCalculator calculator;
    private final Clock clock;

    public MarksheetService(StudentService students, SettingsService settings, ResultCalculator calculator, Clock clock) {
        this.students = Objects.requireNonNull(students, "students");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.calculator = Objects.requireNonNull(calculator, "calculator");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    public StudentResult resultFor(Student student) {
        return calculator.evaluate(student, settings.getSettings());
    }

    /** Results for every student, ordered by roll number. */
    public List<StudentResult> getAllResults() {
        AppSettings current = settings.getSettings();
        return students.getAllStudents().stream()
                .map(student -> calculator.evaluate(student, current))
                .collect(Collectors.toList());
    }

    public Optional<StudentResult> findResult(int rollNumber) {
        return students.findStudent(rollNumber).map(this::resultFor);
    }

    /** Live preview for the student form: evaluates whatever marks are valid so far. */
    public AcademicResult previewMarks(Map<String, Integer> marksBySubjectId) {
        AppSettings current = settings.getSettings();
        return calculator.evaluate(marksBySubjectId, current.getSubjects(), current.getGradingPolicy());
    }

    public Marksheet createMarksheet(int rollNumber) throws StudentNotFoundException {
        return toMarksheet(resultFor(students.getStudent(rollNumber)));
    }

    public List<Marksheet> createAllMarksheets() {
        return getAllResults().stream().map(this::toMarksheet).collect(Collectors.toList());
    }

    public Marksheet toMarksheet(StudentResult result) {
        AppSettings current = settings.getSettings();
        return new Marksheet(current.getInstitutionName(), current.getClassName(), current.getAcademicYear(),
                result, current.getGradingPolicy(), LocalDate.now(clock));
    }

    /** Snapshot of the whole class for CSV export. */
    public ResultsReport createResultsReport() {
        AppSettings current = settings.getSettings();
        return new ResultsReport(current.getInstitutionName(), current.getClassName(), current.getAcademicYear(),
                current.getSubjects(), getAllResults(), LocalDate.now(clock));
    }
}
