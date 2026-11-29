package com.gradeflow.service;

import com.gradeflow.config.AppSettings;
import com.gradeflow.config.GradingPolicy;
import com.gradeflow.model.AcademicResult;
import com.gradeflow.model.ResultStatus;
import com.gradeflow.model.Sgpa;
import com.gradeflow.model.Student;
import com.gradeflow.model.StudentResult;
import com.gradeflow.model.Subject;
import com.gradeflow.model.SubjectResult;
import com.gradeflow.util.Formatters;
import com.gradeflow.util.TextUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Builds a student's complete semester result from their marks, using
 * {@link GradingService} for every grade and {@link SgpaCalculator} for the SGPA.
 * Every screen and export obtains results from here, so there is exactly one
 * implementation of the grading rules.
 *
 * <h2>Overall result rule</h2>
 * <ul>
 *   <li><b>INCOMPLETE</b> while any configured subject has no marks.</li>
 *   <li><b>FAIL</b> when all marks are in and at least one subject earns the fail grade
 *       (below the lowest grade band: 40% by default). A high SGPA does not override this.</li>
 *   <li><b>PASS</b> when all marks are in and every subject earns a passing grade.</li>
 * </ul>
 * <p>The passing requirement is configurable through the grading scale (the lowest
 * band's minimum). GradeFlow does not apply any other university progression rule.</p>
 */
public class ResultCalculator {

    private final GradingService gradingService;
    private final SgpaCalculator sgpaCalculator;

    public ResultCalculator() {
        this(new GradingService(), new SgpaCalculator());
    }

    public ResultCalculator(GradingService gradingService, SgpaCalculator sgpaCalculator) {
        this.gradingService = Objects.requireNonNull(gradingService, "gradingService");
        this.sgpaCalculator = Objects.requireNonNull(sgpaCalculator, "sgpaCalculator");
    }

    /** Calculates the result for a stored student under the given settings. */
    public StudentResult evaluate(Student student, AppSettings settings) {
        Objects.requireNonNull(student, "student");
        return new StudentResult(student,
                evaluate(student.getMarks(), settings.getSubjects(), settings.getGradingPolicy()));
    }

    /**
     * Calculates a result from raw marks. Used for saved students and for the live
     * preview while marks are being typed into the form.
     *
     * @param marksBySubjectId marks keyed by subject id; a missing subject is pending (not zero).
     *                         Marks for subjects that are not configured are ignored.
     */
    public AcademicResult evaluate(Map<String, Integer> marksBySubjectId, List<Subject> subjects, GradingPolicy policy) {
        Objects.requireNonNull(marksBySubjectId, "marksBySubjectId");
        Objects.requireNonNull(subjects, "subjects");
        Objects.requireNonNull(policy, "policy");

        List<SubjectResult> rows = new ArrayList<>(subjects.size());
        int totalMarks = 0;
        int maxTotal = 0;
        for (Subject subject : subjects) {
            SubjectResult row = gradingService.grade(subject, marksBySubjectId.get(subject.getId()), policy);
            rows.add(row);
            totalMarks += row.getMarksOrZero();
            maxTotal += subject.getMaxMarks();
        }

        int totalCredits = sgpaCalculator.totalCredits(rows);
        int weighted = sgpaCalculator.weightedGradePoints(rows);
        Optional<Sgpa> sgpa = sgpaCalculator.calculate(rows);
        boolean complete = rows.stream().allMatch(SubjectResult::isEntered);
        Double percentage = complete && maxTotal > 0 ? totalMarks * 100.0 / maxTotal : null;

        List<String> pendingNames = rows.stream().filter(row -> !row.isEntered())
                .map(row -> row.getSubject().getName()).collect(Collectors.toList());
        List<String> failedNames = rows.stream().filter(SubjectResult::isFailed)
                .map(row -> row.getSubject().getName()).collect(Collectors.toList());

        List<String> reasons = new ArrayList<>();
        ResultStatus status;
        if (!complete) {
            status = ResultStatus.INCOMPLETE;
            reasons.add("Marks pending for " + Formatters.plural(pendingNames.size(), "subject", "subjects")
                    + " (" + TextUtils.joinNatural(pendingNames) + "); SGPA will be calculated once all marks are entered.");
            if (!failedNames.isEmpty()) {
                reasons.add("Grade " + policy.getFailLabel() + " so far in " + TextUtils.joinNatural(failedNames) + ".");
            }
        } else if (!failedNames.isEmpty()) {
            status = ResultStatus.FAIL;
            reasons.add("Grade " + policy.getFailLabel() + " (below "
                    + Formatters.compactNumber(policy.getMinimumPassPercentage()) + "%) in "
                    + TextUtils.joinNatural(failedNames) + ".");
        } else {
            status = ResultStatus.PASS;
        }
        return new AcademicResult(rows, totalMarks, maxTotal, totalCredits, weighted,
                sgpa.orElse(null), percentage, status, reasons);
    }
}
