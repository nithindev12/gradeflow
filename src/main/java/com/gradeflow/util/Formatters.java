package com.gradeflow.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Consistent number and date formatting for the UI, marksheets and exports.
 *
 * <p>All numeric formatting uses {@link Locale#ROOT} so a decimal point is
 * always a dot, whatever the computer's regional settings are. Values are
 * rounded half-up to two decimals for <em>display only</em>; calculations keep
 * full precision.</p>
 */
public final class Formatters {

    private static final DateTimeFormatter DISPLAY_DATE = DateTimeFormatter.ofPattern("dd MMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter INPUT_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm", Locale.ENGLISH);
    private static final DateTimeFormatter FILE_STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss", Locale.ROOT);

    private Formatters() {
    }

    /** Two decimal places, e.g. 89.75 or 94.00. */
    public static String twoDecimals(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    /** Two decimal places followed by a percent sign, e.g. 89.75%. */
    public static String percent(double value) {
        return twoDecimals(value) + "%";
    }

    /** Shortest form with at most two decimals: 90 stays "90", 32.5 stays "32.5". */
    public static String compactNumber(double value) {
        BigDecimal rounded = BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP).stripTrailingZeros();
        return rounded.scale() < 0 ? rounded.setScale(0, RoundingMode.UNNECESSARY).toPlainString() : rounded.toPlainString();
    }

    /** Readable date, e.g. 14 Mar 2008. */
    public static String displayDate(LocalDate date) {
        return date == null ? "" : DISPLAY_DATE.format(date);
    }

    /** Date in the form the student form accepts, e.g. 14/03/2008. */
    public static String inputDate(LocalDate date) {
        return date == null ? "" : INPUT_DATE.format(date);
    }

    public static String dateTime(Instant instant, ZoneId zone) {
        return DATE_TIME.format(instant.atZone(zone));
    }

    /** Timestamp safe for file names, e.g. 20261128-104512. */
    public static String fileStamp(Instant instant, ZoneId zone) {
        return FILE_STAMP.format(instant.atZone(zone));
    }

    /** "just now", "5 min ago", "3 h ago", "yesterday", "4 days ago", then a date. */
    public static String relativeTime(Instant then, Instant now, ZoneId zone) {
        Duration elapsed = Duration.between(then, now);
        if (elapsed.isNegative() || elapsed.toMinutes() < 1) {
            return "just now";
        }
        if (elapsed.toHours() < 1) {
            return elapsed.toMinutes() + " min ago";
        }
        if (elapsed.toDays() < 1) {
            return elapsed.toHours() + " h ago";
        }
        if (elapsed.toDays() < 2) {
            return "yesterday";
        }
        if (elapsed.toDays() < 7) {
            return elapsed.toDays() + " days ago";
        }
        return displayDate(then.atZone(zone).toLocalDate());
    }

    /** A short ordinal-free count phrase: "1 student", "3 students". */
    public static String plural(int count, String singular, String plural) {
        return count + " " + (count == 1 ? singular : plural);
    }
}
