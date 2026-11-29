package com.gradeflow.model;

import java.util.Locale;
import java.util.Objects;

/**
 * A subject (course) in the semester: its name, credit value and maximum marks.
 *
 * <p>{@code Subject} is immutable. Each subject has a stable {@link #getId() id}
 * that students' marks are keyed by, so a subject can be renamed in Settings
 * without losing any marks already recorded against it.</p>
 *
 * <p>Credits weight the subject in the SGPA: a 4-credit subject counts four
 * times as much as a 1-credit subject.</p>
 */
public final class Subject {

    public static final int DEFAULT_MAX_MARKS = 100;
    public static final int MAX_NAME_LENGTH = 80;
    public static final int UPPER_LIMIT_FOR_MAX_MARKS = 1000;
    public static final int MAX_CREDITS = 20;

    private final String id;
    private final String name;
    private final int credits;
    private final int maxMarks;

    public Subject(String id, String name, int credits, int maxMarks) {
        if (id == null || !id.matches("[a-z0-9]+(-[a-z0-9]+)*")) {
            throw new IllegalArgumentException("Subject id must be lowercase letters, digits and hyphens: " + id);
        }
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Subject name is required");
        }
        if (name.trim().length() > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException("Subject name must be at most " + MAX_NAME_LENGTH + " characters");
        }
        if (credits < 0 || credits > MAX_CREDITS) {
            throw new IllegalArgumentException("Credits must be between 0 and " + MAX_CREDITS);
        }
        if (maxMarks < 1 || maxMarks > UPPER_LIMIT_FOR_MAX_MARKS) {
            throw new IllegalArgumentException("Maximum marks must be between 1 and " + UPPER_LIMIT_FOR_MAX_MARKS);
        }
        this.id = id;
        this.name = name.trim();
        this.credits = credits;
        this.maxMarks = maxMarks;
    }

    /** Derives a stable id from a display name, e.g. "Computer Science" becomes "computer-science". */
    public static String toId(String name) {
        String slug = Objects.requireNonNull(name, "name")
                .trim()
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-+)|(-+$)", "");
        return slug.isEmpty() ? "subject" : slug;
    }

    /** True when {@code marks} is a legal score for this subject (0 to maximum). */
    public boolean isValidScore(int marks) {
        return marks >= 0 && marks <= maxMarks;
    }

    /** Marks as a percentage of this subject's maximum (marks out of 100 when the maximum is 100). */
    public double percentageOf(int marks) {
        return marks * 100.0 / maxMarks;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    /**
     * A compact label for chart axes: the name itself if it is short, otherwise the
     * initials of its main words, keeping "+" between combined parts. For example
     * "Discrete Mathematical Structures" becomes "DMS" and
     * "Data Structures + Data Structures Lab" becomes "DS + Lab" (a part that repeats
     * the previous part's name shows only the extra words).
     * Tables and tooltips always show the full name.
     */
    public String getShortName() {
        if (name.length() <= 12) {
            return name;
        }
        StringBuilder label = new StringBuilder();
        String previous = null;
        for (String rawPart : name.split("\\s*[+&]\\s*")) {
            String part = rawPart.trim();
            if (previous != null && part.toLowerCase(java.util.Locale.ROOT).startsWith(previous.toLowerCase(java.util.Locale.ROOT))
                    && part.length() > previous.length()) {
                String extra = part.substring(previous.length()).trim();
                previous = part;
                if (!extra.isEmpty() && extra.length() <= 4) {
                    label.append(label.length() > 0 ? " + " : "").append(extra);
                    continue;
                }
                part = extra;
            } else {
                previous = part;
            }
            StringBuilder initials = new StringBuilder();
            for (String word : part.split("[\\s/-]+")) {
                if (word.isEmpty() || MINOR_WORDS.contains(word.toLowerCase(java.util.Locale.ROOT))) {
                    continue;
                }
                initials.append(Character.isDigit(word.charAt(0)) ? word : String.valueOf(word.charAt(0)));
            }
            if (initials.length() > 0) {
                if (label.length() > 0) {
                    label.append(" + ");
                }
                label.append(initials.toString().toUpperCase(java.util.Locale.ROOT));
            }
        }
        return label.length() == 0 ? name.substring(0, 12) : label.toString();
    }

    private static final java.util.Set<String> MINOR_WORDS = java.util.Set.of("and", "of", "the", "for", "in", "to",
            "with", "a", "an");

    public int getCredits() {
        return credits;
    }

    public int getMaxMarks() {
        return maxMarks;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Subject)) {
            return false;
        }
        Subject that = (Subject) other;
        return credits == that.credits && maxMarks == that.maxMarks
                && id.equals(that.id) && name.equals(that.name);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, name, credits, maxMarks);
    }

    @Override
    public String toString() {
        return name + " (" + credits + " credits, max " + maxMarks + ")";
    }
}
