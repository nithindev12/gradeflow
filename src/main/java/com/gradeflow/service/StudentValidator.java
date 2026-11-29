package com.gradeflow.service;

import com.gradeflow.exception.ValidationException;
import com.gradeflow.model.Subject;
import com.gradeflow.util.TextUtils;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Turns raw form text into validated values, or explains exactly what is wrong.
 *
 * <p>Nothing reaches the domain model until it has passed through here, so an
 * invalid student can never be saved.</p>
 */
public class StudentValidator {

    public static final String FIELD_NAME = "name";
    public static final String FIELD_DATE_OF_BIRTH = "dateOfBirth";
    public static final String FIELD_REMARKS = "remarks";

    public static final int MIN_NAME_LENGTH = 2;
    public static final int MAX_NAME_LENGTH = 80;
    public static final int MAX_REMARKS_LENGTH = 300;
    public static final LocalDate EARLIEST_DATE_OF_BIRTH = LocalDate.of(1900, 1, 1);
    public static final String DATE_FORMAT_HINT = "DD/MM/YYYY";

    /** Letters from any language, with spaces, apostrophes, hyphens and full stops between them. */
    private static final Pattern NAME_PATTERN = Pattern.compile("[\\p{L}\\p{M}][\\p{L}\\p{M} .'\u2019-]*");
    private static final Pattern DAY_MONTH_YEAR = Pattern.compile("\\d{1,2}[/.-]\\d{1,2}[/.-]\\d{4}");
    private static final Pattern ISO_DATE = Pattern.compile("\\d{4}-\\d{2}-\\d{2}");
    private static final Pattern WHOLE_NUMBER = Pattern.compile("\\d{1,6}");
    private static final Pattern DECIMAL_NUMBER = Pattern.compile("-?\\d*[.,]\\d+");
    private static final Pattern NEGATIVE_NUMBER = Pattern.compile("-\\d+");

    /** STRICT resolving rejects dates such as 31/02/2008 instead of rolling them into March. */
    private static final DateTimeFormatter DAY_MONTH_YEAR_FORMAT =
            DateTimeFormatter.ofPattern("d/M/uuuu").withResolverStyle(ResolverStyle.STRICT);

    private final Clock clock;

    public StudentValidator(Clock clock) {
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /** The validated, typed values of a form. Marks contain only the subjects that were entered. */
    public static final class ValidStudentData {
        private final String name;
        private final LocalDate dateOfBirth;
        private final String remarks;
        private final Map<String, Integer> marks;

        ValidStudentData(String name, LocalDate dateOfBirth, String remarks, Map<String, Integer> marks) {
            this.name = name;
            this.dateOfBirth = dateOfBirth;
            this.remarks = remarks;
            this.marks = Collections.unmodifiableMap(new LinkedHashMap<>(marks));
        }

        public String getName() {
            return name;
        }

        public LocalDate getDateOfBirth() {
            return dateOfBirth;
        }

        public String getRemarks() {
            return remarks;
        }

        public Map<String, Integer> getMarks() {
            return marks;
        }
    }

    /**
     * Validates every field and reports all problems at once.
     *
     * <p>Marks may be left blank: a blank subject is simply not entered yet (the
     * result shows as incomplete). Anything typed must be a whole number from 0 to
     * the subject's maximum; invalid text is rejected, never converted to zero.</p>
     *
     * @throws ValidationException with one message per invalid field
     */
    public ValidStudentData validate(StudentInput input, List<Subject> subjects) throws ValidationException {
        Map<String, String> errors = new LinkedHashMap<>();

        String name = TextUtils.collapseWhitespace(input.getName()).replace('\n', ' ');
        checkName(name).ifPresent(message -> errors.put(FIELD_NAME, message));

        LocalDate dateOfBirth = null;
        try {
            dateOfBirth = parseDateOfBirth(input.getDateOfBirth());
        } catch (IllegalArgumentException e) {
            errors.put(FIELD_DATE_OF_BIRTH, e.getMessage());
        }

        String remarks = input.getRemarks().strip();
        if (remarks.length() > MAX_REMARKS_LENGTH) {
            errors.put(FIELD_REMARKS, "Remarks can be at most " + MAX_REMARKS_LENGTH + " characters (currently "
                    + remarks.length() + ").");
        }

        Map<String, Integer> marks = new LinkedHashMap<>();
        for (Subject subject : subjects) {
            String raw = input.getMarks().get(subject.getId());
            if (raw == null || raw.isBlank()) {
                continue; // not entered yet: the subject stays pending, it is never recorded as zero
            }
            MarkCheck check = checkMark(raw, subject);
            if (check.isValid()) {
                marks.put(subject.getId(), check.getValue());
            } else {
                errors.put(markField(subject.getId()), check.getError());
            }
        }

        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
        return new ValidStudentData(name, dateOfBirth, remarks, marks);
    }

    /** Field key used for a subject's marks, e.g. "marks.data-structures". */
    public static String markField(String subjectId) {
        return "marks." + subjectId;
    }

    /** Checks a (whitespace-collapsed) name; returns an error message if it is unacceptable. */
    public Optional<String> checkName(String rawName) {
        String name = TextUtils.collapseWhitespace(rawName);
        if (name.isEmpty()) {
            return Optional.of("Enter the student's full name.");
        }
        if (name.length() < MIN_NAME_LENGTH) {
            return Optional.of("Name must be at least " + MIN_NAME_LENGTH + " characters.");
        }
        if (name.length() > MAX_NAME_LENGTH) {
            return Optional.of("Name can be at most " + MAX_NAME_LENGTH + " characters.");
        }
        if (!NAME_PATTERN.matcher(name).matches()) {
            return Optional.of("Name can contain only letters, spaces, apostrophes, hyphens and full stops.");
        }
        return Optional.empty();
    }

    /**
     * Parses a date of birth typed as DD/MM/YYYY (also accepts "-" or "." as
     * separators, and ISO YYYY-MM-DD). Rejects impossible and future dates.
     *
     * @throws IllegalArgumentException with a user-facing message
     */
    public LocalDate parseDateOfBirth(String raw) {
        String text = raw == null ? "" : raw.trim();
        if (text.isEmpty()) {
            throw new IllegalArgumentException("Enter the date of birth as " + DATE_FORMAT_HINT + ".");
        }
        LocalDate date;
        try {
            if (ISO_DATE.matcher(text).matches()) {
                date = LocalDate.parse(text);
            } else if (DAY_MONTH_YEAR.matcher(text).matches()) {
                date = LocalDate.parse(text.replace('-', '/').replace('.', '/'), DAY_MONTH_YEAR_FORMAT);
            } else {
                throw new IllegalArgumentException("Use the format " + DATE_FORMAT_HINT + ", for example 14/08/2008.");
            }
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException(text + " is not a real calendar date.");
        }
        LocalDate today = LocalDate.now(clock);
        if (date.isAfter(today)) {
            throw new IllegalArgumentException("Date of birth cannot be in the future.");
        }
        if (date.isBefore(EARLIEST_DATE_OF_BIRTH)) {
            throw new IllegalArgumentException("Enter a date of birth from the year 1900 onwards.");
        }
        return date;
    }

    /** Result of checking the text typed for one subject's marks. */
    public static final class MarkCheck {
        private final Integer value;
        private final String error;

        private MarkCheck(Integer value, String error) {
            this.value = value;
            this.error = error;
        }

        public boolean isValid() {
            return error == null;
        }

        /** Parsed marks; only meaningful when {@link #isValid()}. */
        public Integer getValue() {
            return value;
        }

        public String getError() {
            return error;
        }
    }

    /** Checks marks for one subject: a whole number from 0 to the subject's maximum. Blank is reported as "not entered". */
    public static MarkCheck checkMark(String raw, Subject subject) {
        String text = raw == null ? "" : raw.trim();
        String range = "between 0 and " + subject.getMaxMarks();
        if (text.isEmpty()) {
            return new MarkCheck(null, "Enter marks for " + subject.getName() + ".");
        }
        if (NEGATIVE_NUMBER.matcher(text).matches()) {
            return new MarkCheck(null, "Marks cannot be negative. Enter a value " + range + ".");
        }
        if (DECIMAL_NUMBER.matcher(text).matches()) {
            return new MarkCheck(null, "Marks must be a whole number " + range + ".");
        }
        if (!WHOLE_NUMBER.matcher(text).matches()) {
            return new MarkCheck(null, "Enter a whole number " + range + ".");
        }
        int value = Integer.parseInt(text);
        if (!subject.isValidScore(value)) {
            return new MarkCheck(null, subject.getName() + " marks must be " + range + ".");
        }
        return new MarkCheck(value, null);
    }
}
