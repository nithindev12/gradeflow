package com.gradeflow.service;

import com.gradeflow.model.ResultStatus;
import com.gradeflow.model.Sgpa;
import com.gradeflow.model.StudentResult;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;

/**
 * Class-wide semester figures for the dashboard, analytics and leaderboard,
 * computed from real records by {@link StatisticsService}.
 *
 * <p>Definitions:</p>
 * <ul>
 *   <li><b>Class average SGPA</b>: arithmetic mean of the final SGPAs of students with
 *       complete results. Incomplete records are excluded.</li>
 *   <li><b>Class average percentage</b>: arithmetic mean of the percentages
 *       (total / maximum total) of students with complete results.</li>
 *   <li><b>Grade distribution</b>: how many entered subject marks earned each letter grade,
 *       across all students (pending subjects are not counted).</li>
 * </ul>
 * <p>Every value is well defined for an empty class or a class with no complete
 * results: counts are zero, averages are empty, and lists are empty.</p>
 */
public final class ClassStatistics {

    private final int totalStudents;
    private final int totalCredits;
    private final Map<ResultStatus, Integer> resultDistribution;
    private final BigDecimal classAverageSgpa;
    private final Double classAveragePercentage;
    private final List<StudentResult> highestSgpa;
    private final List<StudentResult> lowestSgpa;
    private final Map<String, Integer> gradeDistribution;
    private final List<SgpaBand> sgpaDistribution;
    private final List<SubjectStatistic> subjectStatistics;
    private final List<RankedResult> leaderboard;
    private final List<StudentResult> pendingResults;

    ClassStatistics(int totalStudents, int totalCredits, Map<ResultStatus, Integer> resultDistribution,
                    BigDecimal classAverageSgpa, Double classAveragePercentage,
                    List<StudentResult> highestSgpa, List<StudentResult> lowestSgpa,
                    Map<String, Integer> gradeDistribution, List<SgpaBand> sgpaDistribution,
                    List<SubjectStatistic> subjectStatistics, List<RankedResult> leaderboard,
                    List<StudentResult> pendingResults) {
        this.totalStudents = totalStudents;
        this.totalCredits = totalCredits;
        this.resultDistribution = Collections.unmodifiableMap(new EnumMap<>(resultDistribution));
        this.classAverageSgpa = classAverageSgpa;
        this.classAveragePercentage = classAveragePercentage;
        this.highestSgpa = List.copyOf(highestSgpa);
        this.lowestSgpa = List.copyOf(lowestSgpa);
        this.gradeDistribution = Collections.unmodifiableMap(new LinkedHashMap<>(gradeDistribution));
        this.sgpaDistribution = List.copyOf(sgpaDistribution);
        this.subjectStatistics = List.copyOf(subjectStatistics);
        this.leaderboard = List.copyOf(leaderboard);
        this.pendingResults = List.copyOf(pendingResults);
    }

    public boolean isEmpty() {
        return totalStudents == 0;
    }

    public int getTotalStudents() {
        return totalStudents;
    }

    /** Total credits of the configured semester (the SGPA denominator). */
    public int getTotalCredits() {
        return totalCredits;
    }

    /** Students with marks for every subject. */
    public int getCompleteCount() {
        return totalStudents - getIncompleteCount();
    }

    public int getIncompleteCount() {
        return resultDistribution.getOrDefault(ResultStatus.INCOMPLETE, 0);
    }

    public int getPassedCount() {
        return resultDistribution.getOrDefault(ResultStatus.PASS, 0);
    }

    public int getFailedCount() {
        return resultDistribution.getOrDefault(ResultStatus.FAIL, 0);
    }

    /** Count of students per overall result (PASS, FAIL, INCOMPLETE), all keys present. */
    public Map<ResultStatus, Integer> getResultDistribution() {
        return resultDistribution;
    }

    /** Passed students as a percentage of students with complete results; 0 when none are complete. */
    public double getPassPercentageOfComplete() {
        return getCompleteCount() == 0 ? 0.0 : getPassedCount() * 100.0 / getCompleteCount();
    }

    /** Mean final SGPA of complete results (unrounded), or empty if no result is complete. */
    public Optional<BigDecimal> getClassAverageSgpa() {
        return Optional.ofNullable(classAverageSgpa);
    }

    /** Mean percentage of complete results, or empty if no result is complete. */
    public OptionalDouble getClassAveragePercentage() {
        return classAveragePercentage == null ? OptionalDouble.empty() : OptionalDouble.of(classAveragePercentage);
    }

    /** Every complete result sharing the highest SGPA (more than one when tied). */
    public List<StudentResult> getHighestSgpa() {
        return highestSgpa;
    }

    /** Every complete result sharing the lowest SGPA. */
    public List<StudentResult> getLowestSgpa() {
        return lowestSgpa;
    }

    /** Highest final SGPA, if any result is complete. */
    public Optional<Sgpa> getHighestSgpaValue() {
        return highestSgpa.isEmpty() ? Optional.empty() : highestSgpa.get(0).getSgpa();
    }

    public Optional<Sgpa> getLowestSgpaValue() {
        return lowestSgpa.isEmpty() ? Optional.empty() : lowestSgpa.get(0).getSgpa();
    }

    /** Count of entered subject marks per letter grade, best grade first, including zero counts. */
    public Map<String, Integer> getGradeDistribution() {
        return gradeDistribution;
    }

    /** Complete results per SGPA band (below 5, 5-6, ..., 9-10). */
    public List<SgpaBand> getSgpaDistribution() {
        return sgpaDistribution;
    }

    public List<SubjectStatistic> getSubjectStatistics() {
        return subjectStatistics;
    }

    /** Every complete result ranked by SGPA, highest first; ties share a rank. */
    public List<RankedResult> getLeaderboard() {
        return leaderboard;
    }

    /** Leaderboard entries ranked within the top {@code limit} positions (more when tied at the cut-off). */
    public List<RankedResult> getTopRanked(int limit) {
        return leaderboard.stream().filter(entry -> entry.rank() <= limit).toList();
    }

    /** Incomplete results, ordered by roll number (shown as Pending, never ranked). */
    public List<StudentResult> getPendingResults() {
        return pendingResults;
    }
}
