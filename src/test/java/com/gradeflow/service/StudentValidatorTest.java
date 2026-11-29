package com.gradeflow.service;

import com.gradeflow.TestFixtures;
import com.gradeflow.config.AppSettings;
import com.gradeflow.exception.ValidationException;
import com.gradeflow.model.Subject;
import com.gradeflow.service.StudentValidator.MarkCheck;
import com.gradeflow.service.StudentValidator.ValidStudentData;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static com.gradeflow.TestFixtures.input;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StudentValidatorTest {

    private final StudentValidator validator = new StudentValidator(TestFixtures.CLOCK);
    private final List<Subject> subjects = AppSettings.defaults().getSubjects();
    private final Subject laplace = subjects.get(0);

    @Test
    void validInputIsParsedAndCleanedUp() throws ValidationException {
        ValidStudentData data = validator.validate(
                input("  Aarav   Sharma ", "14/03/2006", " 95", "92 ", "98", "091", "70", "88", "100"), subjects);
        assertEquals("Aarav Sharma", data.getName());
        assertEquals(LocalDate.of(2006, 3, 14), data.getDateOfBirth());
        assertEquals(TestFixtures.marks(95, 92, 98, 91, 70, 88, 100), data.getMarks());
    }

    @Test
    void everyProblemIsReportedAtOnceWithFieldSpecificMessages() {
        ValidationException error = assertThrows(ValidationException.class,
                () -> validator.validate(input("   ", "31/02/2008", "101", "abc", "", "12.5", "-3", "50", "50"),
                        subjects));
        Map<String, String> errors = error.getFieldErrors();
        assertEquals(6, errors.size(), errors.toString());
        assertTrue(errors.get(StudentValidator.FIELD_NAME).contains("full name"));
        assertTrue(errors.get(StudentValidator.FIELD_DATE_OF_BIRTH).contains("not a real calendar date"));
        assertTrue(errors.get(StudentValidator.markField(TestFixtures.LAPLACE)).contains("between 0 and 100"));
        assertTrue(errors.get(StudentValidator.markField(TestFixtures.DISCRETE)).contains("whole number"));
        assertTrue(errors.get(StudentValidator.markField(TestFixtures.DATA_STRUCTURES)).contains("whole number"));
        assertTrue(errors.containsKey(StudentValidator.markField(TestFixtures.OOP)));
        assertFalse(errors.containsKey(StudentValidator.markField(TestFixtures.DDCO)),
                "a blank mark is allowed: it means not entered yet");
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "A", "R2D2", "Aarav@Sharma", "-Aarav"})
    void rejectsInvalidNames(String name) {
        assertTrue(validator.checkName(name).isPresent(), name);
    }

    @ParameterizedTest
    @ValueSource(strings = {"Aarav Sharma", "O'Brien-Smith", "Zo\u00EB Fernandes", "Dr. Meera K", "\u015Ar\u012Bniv\u0101s Iyer", "\u674E\u660E"})
    void acceptsRealisticNames(String name) {
        assertFalse(validator.checkName(name).isPresent(), name);
    }

    @Test
    void acceptsCommonDateFormats() {
        assertEquals(LocalDate.of(2008, 3, 14), validator.parseDateOfBirth("14/03/2008"));
        assertEquals(LocalDate.of(2008, 3, 4), validator.parseDateOfBirth("4/3/2008"));
        assertEquals(LocalDate.of(2008, 3, 14), validator.parseDateOfBirth("14-03-2008"));
        assertEquals(LocalDate.of(2008, 3, 14), validator.parseDateOfBirth("14.03.2008"));
        assertEquals(LocalDate.of(2008, 3, 14), validator.parseDateOfBirth("2008-03-14"));
        assertEquals(LocalDate.of(2008, 2, 29), validator.parseDateOfBirth("29/02/2008"), "leap year");
    }

    @ParameterizedTest
    @ValueSource(strings = {"31/02/2008", "29/02/2007", "31/04/2008", "00/01/2008", "15/13/2008"})
    void rejectsImpossibleDates(String date) {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class, () -> validator.parseDateOfBirth(date));
        assertTrue(error.getMessage().contains("not a real calendar date"), error.getMessage());
    }

    @Test
    void rejectsFutureAndImplausibleDates() {
        // the test clock says today is 15 June 2026
        assertEquals(LocalDate.of(2026, 6, 15), validator.parseDateOfBirth("15/06/2026"));
        assertThrows(IllegalArgumentException.class, () -> validator.parseDateOfBirth("16/06/2026"));
        assertThrows(IllegalArgumentException.class, () -> validator.parseDateOfBirth("01/01/1899"));
        assertThrows(IllegalArgumentException.class, () -> validator.parseDateOfBirth("March 14 2008"));
        assertThrows(IllegalArgumentException.class, () -> validator.parseDateOfBirth(""));
    }

    @ParameterizedTest
    @ValueSource(strings = {"-1", "101", "12.5", "12,5", "abc", "1e2", "50%", "+5"})
    void rejectsInvalidMarks(String text) {
        MarkCheck check = StudentValidator.checkMark(text, laplace);
        assertFalse(check.isValid(), text);
        assertFalse(check.getError().isBlank());
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "35", "100", " 85 ", "007"})
    void acceptsWholeMarksInRange(String text) {
        assertTrue(StudentValidator.checkMark(text, laplace).isValid(), text);
    }

    @Test
    void markRangeFollowsTheSubjectsMaximum() {
        Subject practical = new Subject("practical", "Practical", 1, 50);
        assertTrue(StudentValidator.checkMark("50", practical).isValid());
        MarkCheck tooHigh = StudentValidator.checkMark("51", practical);
        assertFalse(tooHigh.isValid());
        assertTrue(tooHigh.getError().contains("between 0 and 50"));
    }

    @Test
    void blankMarksAreLeftOutNotStoredAsZero() throws ValidationException {
        ValidStudentData data = validator.validate(input("Demis Hassabis", "19/07/2005",
                "94", "96", "91", "", "93", "  ", "95"), subjects);
        assertEquals(5, data.getMarks().size());
        assertFalse(data.getMarks().containsKey(TestFixtures.DATA_STRUCTURES));
        assertFalse(data.getMarks().containsValue(0));
    }

    @Test
    void aFormWithNoMarksAtAllIsAllowed() throws ValidationException {
        assertTrue(validator.validate(input("Radia Perlman", "18/12/2005"), subjects).getMarks().isEmpty());
    }

    @Test
    void remarksAreOptionalButLimitedInLength() throws ValidationException {
        StudentInput noRemarks = input("Diya Nair", 90, 89, 90, 90, 90, 90, 90);
        assertEquals("", validator.validate(noRemarks, subjects).getRemarks());

        StudentInput longRemarks = new StudentInput("Diya Nair", "02/07/2008", "x".repeat(301), noRemarks.getMarks());
        ValidationException error = assertThrows(ValidationException.class, () -> validator.validate(longRemarks, subjects));
        assertTrue(error.errorFor(StudentValidator.FIELD_REMARKS).isPresent());
    }
}
