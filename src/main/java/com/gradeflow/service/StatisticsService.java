package com.gradeflow.service;

import com.gradeflow.config.AppSettings;
import com.gradeflow.model.ResultStatus;
import com.gradeflow.model.Sgpa;
import com.gradeflow.model.Student;
import com.gradeflow.model.StudentResult;
import com.gradeflow.model.Subject;
import com.gradeflow.model.SubjectResult;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.stream.Collectors;

/**
 * Computes class-level semester statistics and the SGPA leaderboard. A pure
 * calculation: given the same results it always returns the same figures, and it
 * never touches storage or Swing. All SGPAs come from the results it is given,
 * which were produced by {@link ResultCalculator}.
 *
 * <h2>Leaderboard tie policy</h2>
 * <p>Only complete results are ranked. Students are ordered by their exact SGPA
 * (compared as fractions, so no rounding is involved). Students with exactly the
 * same SGPA share a rank and the next rank is skipped (1, 2, 2, 4). Within a tie,
 * students are listed by roll number. Incomplete results are listed separately
 * as Pending.</p>
 */
public class StatisticsService {

    public static final int TOP_PERFORMER_LIMIT = 5;

    /** Highest SGPA first; equal SGPAs ordered by roll number for a stable display. */
    static final Comparator<StudentResult> BY_SGPA = Comparator
            .comparing((StudentResult r) -> r.getSgpa().orElseThrow()).reversed()
            .thenComparingInt(StudentResult::getRollNumber);

    /** Lower bounds of the SGPA distribution bands (on the displayed SGPA); the last band includes 10. */
    private static final int[] SGPA_BAND_STARTS = {0, 5, 6, 7, 8, 9};

    public ClassStatistics compute(List<StudentResult> results, AppSettings settings) {
        List<StudentResult> complete = results.stream()
                .filter(r -> r.getSgpa().isPresent()).collect(Collectors.toList());

        Map<ResultStatus, Integer> distribution = new EnumMap<>(ResultStatus.class);
        for (ResultStatus status : ResultStatus.values()) {
            distribution.put(status, 0);
        }
        results.forEach(r -> distribution.merge(r.getStatus(), 1, Integer::sum));

        BigDecimal averageSgpa = null;
        Double averagePercentage = null;
        if (!complete.isEmpty()) {
            BigDecimal sum = complete.stream().map(r -> r.getSgpa().orElseThrow().value())
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            averageSgpa = sum.divide(BigDecimal.valueOf(complete.size()), 10, RoundingMode.HALF_UP);
            averagePercentage = complete.stream().mapToDouble(r -> r.getPercentage().orElseThrow()).average().orElseThrow();
        }

        List<StudentResult> pending = results.stream().filter(r -> r.getSgpa().isEmpty())
                .sorted(Comparator.comparingInt(StudentResult::getRollNumber)).collect(Collectors.toList());

        return new ClassStatistics(results.size(), settings.getTotalCredits(), distribution, averageSgpa,
                averagePercentage, extremes(complete, true), extremes(complete, false),
                gradeDistribution(results, settings), sgpaDistribution(complete),
                subjectStatistics(results, settings.getSubjects()), rank(results), pending);
    }

    /** Ranks every complete result by SGPA (see tie policy in the class comment). */
    public List<RankedResult> rank(List<StudentResult> results) {
        List<StudentResult> sorted = results.stream().filter(r -> r.getSgpa().isPresent())
                .sorted(BY_SGPA).collect(Collectors.toList());
        List<RankedResult> ranked = new ArrayList<>();
        int rank = 0;
        for (int i = 0; i < sorted.size(); i++) {
            Sgpa current = sorted.get(i).getSgpa().orElseThrow();
            if (i == 0 || current.compareTo(sorted.get(i - 1).getSgpa().orElseThrow()) != 0) {
                rank = i + 1;
            }
            ranked.add(new RankedResult(rank, sorted.get(i)));
        }
        return ranked;
    }

    private static List<StudentResult> extremes(List<StudentResult> complete, boolean highest) {
        if (complete.isEmpty()) {
            return List.of();
        }
        Comparator<Sgpa> order = Comparator.naturalOrder();
        Sgpa target = complete.stream().map(r -> r.getSgpa().orElseThrow())
                .reduce((a, b) -> (highest ? order.compare(a, b) >= 0 : order.compare(a, b) <= 0) ? a : b)
                .orElseThrow();
        return complete.stream()
                .filter(r -> r.getSgpa().orElseThrow().compareTo(target) == 0)
                .sorted(Comparator.comparingInt(StudentResult::getRollNumber))
                .collect(Collectors.toList());
    }

    private static Map<String, Integer> gradeDistribution(List<StudentResult> results, AppSettings settings) {
        Map<String, Integer> distribution = new LinkedHashMap<>();
        for (String label : settings.getGradingPolicy().getGradeLabels()) {
            distribution.put(label, 0);
        }
        for (StudentResult result : results) {
            for (SubjectResult row : result.getResult().getSubjectResults()) {
                row.getGrade().ifPresent(grade -> distribution.merge(grade, 1, Integer::sum));
            }
        }
        return distribution;
    }

    private static List<SgpaBand> sgpaDistribution(List<StudentResult> complete) {
        List<SgpaBand> bands = new ArrayList<>();
        for (String label : sgpaBandLabels()) {
            int count = (int) complete.stream().filter(r -> label.equals(sgpaBandOf(r.getSgpa().orElseThrow())))
                    .count();
            bands.add(new SgpaBand(label, count));
        }
        return bands;
    }

    /** Labels of the SGPA bands, lowest first: "Below 5.00", "5.00\u20135.99", ..., "9.00\u201310.00". */
    public static List<String> sgpaBandLabels() {
        List<String> labels = new ArrayList<>();
        for (int i = 0; i < SGPA_BAND_STARTS.length; i++) {
            labels.add(bandLabel(i));
        }
        return labels;
    }

    /**
     * The band an SGPA falls in. Bands are based on the SGPA as displayed (two
     * decimals), so a student shown with 9.00 is always counted in "9.00\u201310.00".
     */
    public static String sgpaBandOf(Sgpa sgpa) {
        BigDecimal shown = sgpa.rounded();
        for (int i = SGPA_BAND_STARTS.length - 1; i > 0; i--) {
            if (shown.compareTo(BigDecimal.valueOf(SGPA_BAND_STARTS[i])) >= 0) {
                return bandLabel(i);
            }
        }
        return bandLabel(0);
    }

    private static String bandLabel(int index) {
        if (index == 0) {
            return "Below " + SGPA_BAND_STARTS[1] + ".00";
        }
        int start = SGPA_BAND_STARTS[index];
        return index == SGPA_BAND_STARTS.length - 1
                ? start + ".00\u201310.00"
                : start + ".00\u2013" + (SGPA_BAND_STARTS[index + 1] - 1) + ".99";
    }

    private static List<SubjectStatistic> subjectStatistics(List<StudentResult> results, List<Subject> subjects) {
        List<SubjectStatistic> statistics = new ArrayList<>();
        for (Subject subject : subjects) {
            int sum = 0;
            int counted = 0;
            int passed = 0;
            int failed = 0;
            int pending = 0;
            int highest = Integer.MIN_VALUE;
            int lowest = Integer.MAX_VALUE;
            List<Student> topScorers = new ArrayList<>();
            for (StudentResult result : results) {
                SubjectResult row = findRow(result, subject);
                if (row == null || !row.isEntered()) {
                    pending++;
                    continue;
                }
                int marks = row.getMarksOrZero();
                sum += marks;
                counted++;
                if (row.isPassed()) {
                    passed++;
                } else {
                    failed++;
                }
                lowest = Math.min(lowest, marks);
                if (marks > highest) {
                    highest = marks;
                    topScorers.clear();
                }
                if (marks == highest) {
                    topScorers.add(result.getStudent());
                }
            }
            statistics.add(new SubjectStatistic(subject, counted,
                    counted == 0 ? OptionalDouble.empty() : OptionalDouble.of((double) sum / counted),
                    counted == 0 ? OptionalInt.empty() : OptionalInt.of(highest),
                    counted == 0 ? OptionalInt.empty() : OptionalInt.of(lowest),
                    topScorers, passed, failed, pending));
        }
        return statistics;
    }

    private static SubjectResult findRow(StudentResult result, Subject subject) {
        for (SubjectResult row : result.getResult().getSubjectResults()) {
            if (row.getSubject().getId().equals(subject.getId())) {
                return row;
            }
        }
        return null;
    }
}
