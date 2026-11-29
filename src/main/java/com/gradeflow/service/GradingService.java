package com.gradeflow.service;

import com.gradeflow.config.GradingPolicy;
import com.gradeflow.model.Subject;
import com.gradeflow.model.SubjectResult;

import java.util.Objects;

/**
 * Maps a subject's marks to its letter grade, grade point and pass/fail status.
 *
 * <p>This is the only place in the application where marks become grades. The
 * student form, the student table, the dashboard, analytics, marksheets and
 * exports all obtain grades through it (via {@link ResultCalculator}).</p>
 *
 * <p>Marks are converted to a percentage of the subject's maximum (the same
 * number when the maximum is 100) and looked up in the {@link GradingPolicy}
 * without any rounding, so 89 is an A+ and 90 is an O.</p>
 */
public class GradingService {

    /**
     * Grades one subject.
     *
     * @param marks the marks obtained, or {@code null} if not entered yet (pending, never zero)
     */
    public SubjectResult grade(Subject subject, Integer marks, GradingPolicy policy) {
        Objects.requireNonNull(subject, "subject");
        Objects.requireNonNull(policy, "policy");
        if (marks == null) {
            return SubjectResult.pending(subject);
        }
        double percentage = subject.percentageOf(marks);
        return SubjectResult.graded(subject, marks, policy.gradeFor(percentage),
                policy.gradePointFor(percentage), policy.isPassing(percentage));
    }
}
