package com.gradeflow.service;

import com.gradeflow.config.AppSettings;
import com.gradeflow.config.GradeBand;
import com.gradeflow.config.GradingPolicy;
import com.gradeflow.exception.ValidationException;
import com.gradeflow.model.Subject;
import com.gradeflow.service.SettingsInput.GradeBandInput;
import com.gradeflow.service.SettingsInput.SubjectInput;
import com.gradeflow.util.TextUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Validates the Settings page and builds a consistent {@link AppSettings}.
 *
 * <p>Guarantees:</p>
 * <ul>
 *   <li>1 to {@value AppSettings#MAX_SUBJECTS} subjects with unique, non-blank names;</li>
 *   <li>credits are whole numbers from 0 to {@value Subject#MAX_CREDITS}, and the semester
 *       has at least one credit (so the SGPA denominator can never be zero);</li>
 *   <li>maximum marks are whole numbers from 1 to {@value Subject#UPPER_LIMIT_FOR_MAX_MARKS};</li>
 *   <li>grade labels are unique; minimum percentages strictly decrease from the top
 *       grade down; grade points are whole numbers from 1 to 10 and never increase
 *       for a lower grade. Because each band is a lower bound running up to the band
 *       above, a valid scale has no gaps or overlaps.</li>
 * </ul>
 */
public class SettingsValidator {

    public static final String FIELD_INSTITUTION = "institutionName";
    public static final String FIELD_CLASS = "className";
    public static final String FIELD_ACADEMIC_YEAR = "academicYear";
    public static final String FIELD_FAIL_LABEL = "failLabel";
    public static final String FIELD_GRADES = "grades";

    public static final String SUBJECT_NAME = "name";
    public static final String SUBJECT_CREDITS = "credits";
    public static final String SUBJECT_MAX = "maxMarks";
    public static final String GRADE_LABEL = "label";
    public static final String GRADE_MIN = "minPercentage";
    public static final String GRADE_POINT = "gradePoint";

    public static final int MAX_INSTITUTION_LENGTH = 80;
    public static final int MAX_CLASS_LENGTH = 40;
    public static final int MAX_ACADEMIC_YEAR_LENGTH = 20;

    private static final Pattern WHOLE_NUMBER = Pattern.compile("\\d{1,4}");
    private static final Pattern PERCENT_NUMBER = Pattern.compile("\\d{1,3}(\\.\\d{1,2})?");
    private static final Pattern YEAR_RANGE = Pattern.compile("(\\d{4})\\s*[-\u2013/]\\s*(\\d{2}|\\d{4})");

    public static String subjectField(int index, String part) {
        return "subjects." + index + "." + part;
    }

    public static String gradeField(int index, String part) {
        return "grades." + index + "." + part;
    }

    public AppSettings validate(SettingsInput input) throws ValidationException {
        Map<String, String> errors = new LinkedHashMap<>();

        String institution = requireText(input.getInstitutionName(), "Institution name", MAX_INSTITUTION_LENGTH,
                FIELD_INSTITUTION, errors);
        String className = requireText(input.getClassName(), "Class/semester", MAX_CLASS_LENGTH, FIELD_CLASS, errors);
        String year = requireText(input.getAcademicYear(), "Academic year", MAX_ACADEMIC_YEAR_LENGTH,
                FIELD_ACADEMIC_YEAR, errors);
        if (year != null) {
            checkAcademicYear(year, errors);
        }

        List<Subject> subjects = validateSubjects(input.getSubjects(), errors);
        GradingPolicy policy = validateGrading(input.getGradeBands(), input.getFailLabel(), errors);

        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
        return new AppSettings(institution, className, year, subjects, policy);
    }

    private static String requireText(String raw, String label, int maxLength, String field, Map<String, String> errors) {
        String value = TextUtils.collapseWhitespace(raw);
        if (value.isEmpty()) {
            errors.put(field, label + " is required.");
            return null;
        }
        if (value.length() > maxLength) {
            errors.put(field, label + " can be at most " + maxLength + " characters.");
            return null;
        }
        return value;
    }

    private static void checkAcademicYear(String year, Map<String, String> errors) {
        Matcher matcher = YEAR_RANGE.matcher(year);
        if (!matcher.matches()) {
            return; // free text such as "Odd semester" is allowed
        }
        int first = Integer.parseInt(matcher.group(1));
        String secondText = matcher.group(2);
        int second = Integer.parseInt(secondText);
        boolean consecutive = secondText.length() == 4 ? second == first + 1 : second == (first + 1) % 100;
        if (!consecutive) {
            errors.put(FIELD_ACADEMIC_YEAR, "The academic year should span consecutive years, e.g. 2026-2027.");
        }
    }

    private static List<Subject> validateSubjects(List<SubjectInput> rows, Map<String, String> errors) {
        List<Subject> subjects = new ArrayList<>();
        if (rows.isEmpty()) {
            errors.put(SettingsService.FIELD_SUBJECTS, "Add at least one subject.");
            return subjects;
        }
        if (rows.size() > AppSettings.MAX_SUBJECTS) {
            errors.put(SettingsService.FIELD_SUBJECTS, "At most " + AppSettings.MAX_SUBJECTS
                    + " subjects are supported so that each marksheet fits on one page.");
            return subjects;
        }
        Set<String> names = new HashSet<>();
        Set<String> usedIds = new HashSet<>();
        for (SubjectInput row : rows) {
            if (row.getId() != null) {
                usedIds.add(row.getId());
            }
        }
        int totalCredits = 0;
        boolean allCreditsValid = true;
        for (int i = 0; i < rows.size(); i++) {
            SubjectInput row = rows.get(i);
            String name = TextUtils.collapseWhitespace(row.getName());
            boolean ok = true;
            if (name.isEmpty()) {
                errors.put(subjectField(i, SUBJECT_NAME), "Subject " + (i + 1) + " needs a name.");
                ok = false;
            } else if (name.length() > Subject.MAX_NAME_LENGTH) {
                errors.put(subjectField(i, SUBJECT_NAME), "Subject names can be at most "
                        + Subject.MAX_NAME_LENGTH + " characters.");
                ok = false;
            } else if (!names.add(name.toLowerCase(Locale.ROOT))) {
                errors.put(subjectField(i, SUBJECT_NAME), "\"" + name + "\" is listed more than once.");
                ok = false;
            }
            String label = name.isEmpty() ? "Subject " + (i + 1) : name;

            Integer credits = parseWholeNumber(row.getCredits());
            if (credits == null || credits > Subject.MAX_CREDITS) {
                errors.put(subjectField(i, SUBJECT_CREDITS), label + ": credits must be a whole number from 0 to "
                        + Subject.MAX_CREDITS + ".");
                ok = false;
                allCreditsValid = false;
            } else {
                totalCredits += credits;
            }
            Integer max = parseWholeNumber(row.getMaxMarks());
            if (max == null || max < 1 || max > Subject.UPPER_LIMIT_FOR_MAX_MARKS) {
                errors.put(subjectField(i, SUBJECT_MAX), label + ": maximum marks must be a whole number from 1 to "
                        + Subject.UPPER_LIMIT_FOR_MAX_MARKS + ".");
                ok = false;
            }
            if (ok) {
                String id = row.getId() != null ? row.getId() : uniqueId(Subject.toId(name), usedIds);
                subjects.add(new Subject(id, name, credits, max));
            }
        }
        if (allCreditsValid && totalCredits == 0) {
            errors.put(SettingsService.FIELD_SUBJECTS,
                    "The semester needs at least one credit in total, otherwise no SGPA can be calculated.");
        }
        return subjects;
    }

    private static GradingPolicy validateGrading(List<GradeBandInput> rows, String failLabelRaw,
                                                 Map<String, String> errors) {
        int errorsBefore = errors.size();
        List<GradeBand> bands = new ArrayList<>();
        Set<String> labels = new HashSet<>();
        String failLabel = TextUtils.collapseWhitespace(failLabelRaw);
        if (failLabel.isEmpty()) {
            errors.put(FIELD_FAIL_LABEL, "Enter the fail grade label (e.g. F).");
        } else if (failLabel.length() > GradeBand.MAX_LABEL_LENGTH) {
            errors.put(FIELD_FAIL_LABEL, "Grade labels can be at most " + GradeBand.MAX_LABEL_LENGTH + " characters.");
        } else {
            labels.add(failLabel.toUpperCase(Locale.ROOT));
        }
        if (rows.isEmpty()) {
            errors.put(FIELD_GRADES, "At least one passing grade is required.");
        }
        Double previousMin = null;
        Integer previousPoint = null;
        for (int i = 0; i < rows.size(); i++) {
            GradeBandInput row = rows.get(i);
            String label = TextUtils.collapseWhitespace(row.getLabel());
            String name = label.isEmpty() ? "Grade " + (i + 1) : label;
            boolean ok = true;
            if (label.isEmpty()) {
                errors.put(gradeField(i, GRADE_LABEL), "Grade " + (i + 1) + " needs a label.");
                ok = false;
            } else if (label.length() > GradeBand.MAX_LABEL_LENGTH) {
                errors.put(gradeField(i, GRADE_LABEL), "Grade labels can be at most "
                        + GradeBand.MAX_LABEL_LENGTH + " characters.");
                ok = false;
            } else if (!labels.add(label.toUpperCase(Locale.ROOT))) {
                errors.put(gradeField(i, GRADE_LABEL), "Grade label \"" + label + "\" is used more than once.");
                ok = false;
            }

            String minText = row.getMinPercentage().trim();
            Double min = PERCENT_NUMBER.matcher(minText).matches() ? new BigDecimal(minText).doubleValue() : null;
            if (min == null || min <= 0 || min > 100) {
                errors.put(gradeField(i, GRADE_MIN), name
                        + ": the minimum percentage must be a number greater than 0 and at most 100.");
                ok = false;
            } else if (previousMin != null && min >= previousMin) {
                errors.put(gradeField(i, GRADE_MIN), name + ": each grade's minimum must be lower than the grade above it"
                        + " (equal or higher boundaries would overlap).");
                ok = false;
            }

            Integer point = parseWholeNumber(row.getGradePoint());
            if (point == null || point < GradeBand.MIN_GRADE_POINT || point > GradeBand.MAX_GRADE_POINT) {
                errors.put(gradeField(i, GRADE_POINT), name + ": grade points must be a whole number from "
                        + GradeBand.MIN_GRADE_POINT + " to " + GradeBand.MAX_GRADE_POINT
                        + " (the fail grade is always worth 0).");
                ok = false;
            } else if (previousPoint != null && point > previousPoint) {
                errors.put(gradeField(i, GRADE_POINT), name + ": a lower grade cannot be worth more grade points"
                        + " than the grade above it.");
                ok = false;
            }

            if (min != null) {
                previousMin = min;
            }
            if (point != null) {
                previousPoint = point;
            }
            if (ok) {
                bands.add(new GradeBand(label, min, point));
            }
        }
        if (errors.size() > errorsBefore) {
            return null;
        }
        return new GradingPolicy(bands, failLabel);
    }

    private static Integer parseWholeNumber(String raw) {
        String text = raw == null ? "" : raw.trim();
        return WHOLE_NUMBER.matcher(text).matches() ? Integer.valueOf(text) : null;
    }

    private static String uniqueId(String base, Set<String> used) {
        String candidate = base;
        int suffix = 2;
        while (used.contains(candidate)) {
            candidate = base + "-" + suffix++;
        }
        used.add(candidate);
        return candidate;
    }
}
