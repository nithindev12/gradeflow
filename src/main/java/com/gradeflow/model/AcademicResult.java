package com.gradeflow.model;

import com.gradeflow.util.Formatters;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.stream.Collectors;

/**
 * The calculated semester result for one set of marks: graded subject rows,
 * totals, credits, weighted grade points, percentage, SGPA and overall status.
 *
 * <p>Instances are produced only by {@code ResultCalculator}. The SGPA and the
 * percentage exist only when every subject has marks; until then they are
 * reported as pending, so an incomplete record can never show a misleading
 * final figure.</p>
 */
public final class AcademicResult {

    /** Shown instead of SGPA or percentage while marks are missing. */
    public static final String PENDING = "Pending";

    private final List<SubjectResult> subjectResults;
    private final int totalMarks;
    private final int maxTotalMarks;
    private final int totalCredits;
    private final int weightedGradePoints;
    private final Sgpa sgpa;
    private final Double percentage;
    private final ResultStatus status;
    private final List<String> reasons;

    public AcademicResult(List<SubjectResult> subjectResults, int totalMarks, int maxTotalMarks, int totalCredits,
                          int weightedGradePoints, Sgpa sgpa, Double percentage, ResultStatus status,
                          List<String> reasons) {
        this.subjectResults = List.copyOf(subjectResults);
        this.totalMarks = totalMarks;
        this.maxTotalMarks = maxTotalMarks;
        this.totalCredits = totalCredits;
        this.weightedGradePoints = weightedGradePoints;
        this.sgpa = sgpa;
        this.percentage = percentage;
        this.status = Objects.requireNonNull(status, "status");
        this.reasons = List.copyOf(reasons);
    }

    public List<SubjectResult> getSubjectResults() {
        return subjectResults;
    }

    public int getSubjectCount() {
        return subjectResults.size();
    }

    /** Number of subjects that have marks entered. */
    public int getCompletedSubjectCount() {
        return (int) subjectResults.stream().filter(SubjectResult::isEntered).count();
    }

    public boolean isComplete() {
        return getCompletedSubjectCount() == subjectResults.size();
    }

    /** "5 of 7" style progress text. */
    public String getCompletionDisplay() {
        return getCompletedSubjectCount() + " of " + getSubjectCount();
    }

    /** Sum of the marks entered so far. */
    public int getTotalMarks() {
        return totalMarks;
    }

    /** Sum of the maximum marks of all configured subjects (700 by default). */
    public int getMaxTotalMarks() {
        return maxTotalMarks;
    }

    /** Total semester credits: the SGPA denominator (21 by default). */
    public int getTotalCredits() {
        return totalCredits;
    }

    /** Sum of credits x grade point over subjects with marks. */
    public int getWeightedGradePoints() {
        return weightedGradePoints;
    }

    /** The final SGPA, or empty while any subject is pending. */
    public Optional<Sgpa> getSgpa() {
        return Optional.ofNullable(sgpa);
    }

    /** Total marks as a percentage of the maximum total, or empty while any subject is pending. */
    public OptionalDouble getPercentage() {
        return percentage == null ? OptionalDouble.empty() : OptionalDouble.of(percentage);
    }

    public String getSgpaDisplay() {
        return sgpa == null ? PENDING : sgpa.format();
    }

    public String getPercentageDisplay() {
        return percentage == null ? PENDING : Formatters.percent(percentage);
    }

    public ResultStatus getStatus() {
        return status;
    }

    public boolean isPassed() {
        return status == ResultStatus.PASS;
    }

    public List<Subject> getFailedSubjects() {
        return subjectResults.stream().filter(SubjectResult::isFailed)
                .map(SubjectResult::getSubject).collect(Collectors.toList());
    }

    public List<Subject> getPendingSubjects() {
        return subjectResults.stream().filter(row -> !row.isEntered())
                .map(SubjectResult::getSubject).collect(Collectors.toList());
    }

    /** Explanations of a FAIL or INCOMPLETE status; empty for PASS. */
    public List<String> getReasons() {
        return reasons;
    }

    /** One or two sentences explaining the overall result, suitable for a marksheet. */
    public String describeOutcome() {
        if (status == ResultStatus.PASS) {
            return "All subjects completed with a passing grade.";
        }
        return String.join(" ", reasons);
    }
}
