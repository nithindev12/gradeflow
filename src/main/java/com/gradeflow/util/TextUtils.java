package com.gradeflow.util;

import java.util.List;

/** Small string helpers shared by validators, exports and the UI. */
public final class TextUtils {

    private TextUtils() {
    }

    public static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    /** Trims and collapses runs of spaces/tabs into one space; null becomes "". */
    public static String collapseWhitespace(String value) {
        if (value == null) {
            return "";
        }
        return value.trim().replaceAll("[\\s&&[^\\n]]+", " ");
    }

    /** Joins names as "A", "A and B", or "A, B and C". */
    public static String joinNatural(List<String> items) {
        if (items.isEmpty()) {
            return "";
        }
        if (items.size() == 1) {
            return items.get(0);
        }
        return String.join(", ", items.subList(0, items.size() - 1)) + " and " + items.get(items.size() - 1);
    }

    /** Makes a string safe for use as a file name on Windows, macOS and Linux. */
    public static String toFileName(String value) {
        String cleaned = collapseWhitespace(value).replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "").replace(' ', '_');
        return cleaned.isEmpty() ? "export" : cleaned;
    }
}
