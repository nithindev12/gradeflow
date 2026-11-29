package com.gradeflow.config;

import com.gradeflow.util.Formatters;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * The semester grading scale: ordered grade bands plus the fail grade below the lowest band.
 *
 * <p>This is the <strong>single place</strong> where grade boundaries and grade
 * points live. {@link #defaults()} is GradeFlow's default scale for marks out of 100:</p>
 * <pre>
 *   90-100      O     10
 *   80 to &lt;90  A+     9
 *   70 to &lt;80  A      8
 *   60 to &lt;70  B+     7
 *   55 to &lt;60  B      6
 *   50 to &lt;55  C      5
 *   45 to &lt;50  D      4
 *   40 to &lt;45  Pass   4
 *   below 40    F      0
 * </pre>
 * <p>The top four bands follow the project brief; the lower bands are proposed
 * defaults, not official university regulations, and every band is editable.</p>
 *
 * <p>Each band is a <em>lower bound</em> that runs up to the next band's
 * minimum, so a valid scale can never have gaps or overlaps. Grades are always
 * decided from the precise percentage, never from a rounded value.</p>
 */
public final class GradingPolicy {

    public static final String DEFAULT_FAIL_LABEL = "F";
    /** The fail grade is always worth zero grade points. */
    public static final int FAIL_GRADE_POINT = 0;

    private final List<GradeBand> bands;
    private final String failLabel;

    /**
     * @param bands     grade bands ordered from the highest threshold to the lowest
     * @param failLabel label for percentages below the lowest band (worth 0 points)
     */
    public GradingPolicy(List<GradeBand> bands, String failLabel) {
        Objects.requireNonNull(bands, "bands");
        if (bands.isEmpty()) {
            throw new IllegalArgumentException("At least one grade band is required");
        }
        if (failLabel == null || failLabel.isBlank()) {
            throw new IllegalArgumentException("A label for the fail grade is required");
        }
        if (failLabel.trim().length() > GradeBand.MAX_LABEL_LENGTH) {
            throw new IllegalArgumentException("The fail label must be at most " + GradeBand.MAX_LABEL_LENGTH + " characters");
        }
        Set<String> seen = new HashSet<>();
        seen.add(failLabel.trim().toUpperCase(Locale.ROOT));
        for (int i = 0; i < bands.size(); i++) {
            GradeBand band = Objects.requireNonNull(bands.get(i), "band");
            if (!seen.add(band.getLabel().toUpperCase(Locale.ROOT))) {
                throw new IllegalArgumentException("Grade labels must be unique: " + band.getLabel());
            }
            if (i > 0) {
                GradeBand above = bands.get(i - 1);
                if (band.getMinPercentage() >= above.getMinPercentage()) {
                    throw new IllegalArgumentException("Grade boundaries must decrease from the highest grade to the lowest");
                }
                if (band.getGradePoint() > above.getGradePoint()) {
                    throw new IllegalArgumentException("A lower grade cannot be worth more grade points than a higher grade");
                }
            }
        }
        this.bands = List.copyOf(bands);
        this.failLabel = failLabel.trim();
    }

    /** GradeFlow's default semester scale (see class comment). */
    public static GradingPolicy defaults() {
        return new GradingPolicy(List.of(
                new GradeBand("O", 90, 10),
                new GradeBand("A+", 80, 9),
                new GradeBand("A", 70, 8),
                new GradeBand("B+", 60, 7),
                new GradeBand("B", 55, 6),
                new GradeBand("C", 50, 5),
                new GradeBand("D", 45, 4),
                new GradeBand("Pass", 40, 4)), DEFAULT_FAIL_LABEL);
    }

    /** The band containing a precise (unrounded) percentage, or empty for the fail grade. */
    public Optional<GradeBand> bandFor(double percentage) {
        for (GradeBand band : bands) {
            if (percentage >= band.getMinPercentage()) {
                return Optional.of(band);
            }
        }
        return Optional.empty();
    }

    /** Letter grade for a precise percentage. */
    public String gradeFor(double percentage) {
        return bandFor(percentage).map(GradeBand::getLabel).orElse(failLabel);
    }

    /** Grade point for a precise percentage (0 for the fail grade). */
    public int gradePointFor(double percentage) {
        return bandFor(percentage).map(GradeBand::getGradePoint).orElse(FAIL_GRADE_POINT);
    }

    /** A subject is passed when its percentage reaches the lowest band (40% by default). */
    public double getMinimumPassPercentage() {
        return bands.get(bands.size() - 1).getMinPercentage();
    }

    public boolean isPassing(double percentage) {
        return percentage >= getMinimumPassPercentage();
    }

    public boolean isFailLabel(String grade) {
        return failLabel.equalsIgnoreCase(grade);
    }

    public List<GradeBand> getBands() {
        return bands;
    }

    public String getFailLabel() {
        return failLabel;
    }

    /** All grade labels from best to worst, including the fail label. */
    public List<String> getGradeLabels() {
        List<String> labels = new ArrayList<>();
        for (GradeBand band : bands) {
            labels.add(band.getLabel());
        }
        labels.add(failLabel);
        return labels;
    }

    /** Grade points for a label (0 for the fail label or an unknown label). */
    public int gradePointOf(String label) {
        return bands.stream().filter(b -> b.getLabel().equals(label)).map(GradeBand::getGradePoint)
                .findFirst().orElse(FAIL_GRADE_POINT);
    }

    /**
     * The scale in words, e.g. "O: 90-100% (10 points)", "A+: 80% to below 90% (9 points)",
     * ..., "F: below 40% (0 points)". Used on marksheets and in the student form.
     */
    public List<String> describeScale() {
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < bands.size(); i++) {
            GradeBand band = bands.get(i);
            String min = Formatters.compactNumber(band.getMinPercentage());
            String range = i == 0 ? min + "\u2013100%"
                    : min + "% to below " + Formatters.compactNumber(bands.get(i - 1).getMinPercentage()) + "%";
            lines.add(band.getLabel() + ": " + range + " (" + points(band.getGradePoint()) + ")");
        }
        lines.add(failLabel + ": below " + Formatters.compactNumber(getMinimumPassPercentage()) + "% ("
                + points(FAIL_GRADE_POINT) + ")");
        return lines;
    }

    private static String points(int gradePoint) {
        return gradePoint + (gradePoint == 1 ? " point" : " points");
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof GradingPolicy)) {
            return false;
        }
        GradingPolicy that = (GradingPolicy) other;
        return bands.equals(that.bands) && failLabel.equals(that.failLabel);
    }

    @Override
    public int hashCode() {
        return Objects.hash(bands, failLabel);
    }
}
