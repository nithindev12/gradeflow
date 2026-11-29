package com.gradeflow.service;

import com.gradeflow.model.Sgpa;
import com.gradeflow.model.Subject;
import com.gradeflow.model.SubjectResult;

import java.util.List;
import java.util.Optional;

/**
 * Calculates the Semester Grade Point Average with credit weighting:
 *
 * <pre>
 *   SGPA = sum(G_i x C_i) / sum(C_i)      over all n configured subjects
 * </pre>
 *
 * <p>where G_i is the grade point earned in subject i and C_i its credits. With the
 * default subjects the denominator is 21.</p>
 *
 * <p>Rules:</p>
 * <ul>
 *   <li>The SGPA is final only when <b>every</b> configured subject has marks. A
 *       missing mark is never counted as zero, and the SGPA is never computed over
 *       just the completed subjects.</li>
 *   <li>The denominator is the total credits of <b>all</b> configured subjects.</li>
 *   <li>If the total credits are zero there is no SGPA (no division by zero).</li>
 *   <li>Arithmetic is exact (integer numerator and denominator, see {@link Sgpa});
 *       only the displayed value is rounded, half-up to two decimals.</li>
 * </ul>
 */
public class SgpaCalculator {

    /** The final SGPA, or empty if any subject is pending or there are no credits. */
    public Optional<Sgpa> calculate(List<SubjectResult> subjectResults) {
        if (subjectResults.isEmpty() || subjectResults.stream().anyMatch(row -> !row.isEntered())) {
            return Optional.empty();
        }
        int credits = totalCredits(subjectResults);
        if (credits <= 0) {
            return Optional.empty();
        }
        return Optional.of(new Sgpa(weightedGradePoints(subjectResults), credits));
    }

    /** Sum of credits x grade point over the subjects that have marks. */
    public int weightedGradePoints(List<SubjectResult> subjectResults) {
        return subjectResults.stream().mapToInt(SubjectResult::getWeightedGradePoints).sum();
    }

    /** Sum of credits of every listed subject, entered or not: the SGPA denominator. */
    public int totalCredits(List<SubjectResult> subjectResults) {
        return subjectResults.stream().mapToInt(SubjectResult::getCredits).sum();
    }

    /** Total credits of a subject list (21 for the default semester). */
    public static int totalCreditsOf(List<Subject> subjects) {
        return subjects.stream().mapToInt(Subject::getCredits).sum();
    }
}
