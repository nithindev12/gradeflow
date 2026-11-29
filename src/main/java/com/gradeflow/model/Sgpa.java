package com.gradeflow.model;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * A Semester Grade Point Average, stored exactly as a fraction:
 *
 * <pre>
 *            sum of (grade point x credits)     weightedGradePoints
 *   SGPA  =  ------------------------------  =  -------------------
 *                   sum of credits                  totalCredits
 * </pre>
 *
 * <p>Keeping the numerator and denominator as integers means there is no
 * floating-point error: 189 / 21 is exactly 9, and two students with equal
 * fractions are exactly tied. Rounding to two decimals (half-up) happens only
 * when the value is displayed.</p>
 */
public final class Sgpa implements Comparable<Sgpa> {

    public static final int DISPLAY_SCALE = 2;
    private static final int INTERNAL_SCALE = 10;

    private final int weightedGradePoints;
    private final int totalCredits;

    public Sgpa(int weightedGradePoints, int totalCredits) {
        if (totalCredits <= 0) {
            throw new IllegalArgumentException("SGPA needs at least one credit");
        }
        if (weightedGradePoints < 0) {
            throw new IllegalArgumentException("Weighted grade points cannot be negative");
        }
        this.weightedGradePoints = weightedGradePoints;
        this.totalCredits = totalCredits;
    }

    /** Sum of (grade point x credits) over all subjects, e.g. 189. */
    public int getWeightedGradePoints() {
        return weightedGradePoints;
    }

    /** Sum of credits over all subjects, e.g. 21. */
    public int getTotalCredits() {
        return totalCredits;
    }

    /** The value with ten decimal places, for averaging and charts. */
    public BigDecimal value() {
        return BigDecimal.valueOf(weightedGradePoints)
                .divide(BigDecimal.valueOf(totalCredits), INTERNAL_SCALE, RoundingMode.HALF_UP);
    }

    /** The value rounded half-up to two decimals, computed directly from the exact fraction. */
    public BigDecimal rounded() {
        return BigDecimal.valueOf(weightedGradePoints)
                .divide(BigDecimal.valueOf(totalCredits), DISPLAY_SCALE, RoundingMode.HALF_UP);
    }

    /** Display form, e.g. "9.00" or "9.48". */
    public String format() {
        return rounded().toPlainString();
    }

    public double doubleValue() {
        return (double) weightedGradePoints / totalCredits;
    }

    /** Exact comparison by cross-multiplication (no rounding involved). */
    @Override
    public int compareTo(Sgpa other) {
        return Long.compare((long) weightedGradePoints * other.totalCredits,
                (long) other.weightedGradePoints * totalCredits);
    }

    /** Two SGPAs are equal when their exact values are equal (e.g. 189/21 equals 9/1). */
    @Override
    public boolean equals(Object other) {
        return other instanceof Sgpa && compareTo((Sgpa) other) == 0;
    }

    @Override
    public int hashCode() {
        int gcd = BigInteger.valueOf(weightedGradePoints).gcd(BigInteger.valueOf(totalCredits)).intValue();
        int divisor = gcd == 0 ? 1 : gcd;
        return Objects.hash(weightedGradePoints / divisor, totalCredits / divisor);
    }

    @Override
    public String toString() {
        return format() + " (" + weightedGradePoints + "/" + totalCredits + ")";
    }
}
