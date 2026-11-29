package com.gradeflow.config;

import com.gradeflow.model.Subject;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The configured MSRIT SEM 3 defaults. */
class AppSettingsTest {

    private final AppSettings defaults = AppSettings.defaults();

    @Test
    void institutionClassAndYearDefaults() {
        assertEquals("M S Ramaiah Institute of Technology", defaults.getInstitutionName());
        assertEquals("SEM 3 A", defaults.getClassName());
        assertEquals("2026-2027", defaults.getAcademicYear());
    }

    @Test
    void sevenSubjectsInOrderWithTheirCredits() {
        List<Subject> subjects = defaults.getSubjects();
        assertEquals(List.of(
                "Laplace Transforms",
                "Discrete Mathematical Structures",
                "Digital Design and Computer Organization",
                "Data Structures + Data Structures Lab",
                "Object Oriented Programming + Object Oriented Programming Lab",
                "Universal Human Values",
                "Unix Shell Programming"), subjects.stream().map(Subject::getName).toList());
        assertEquals(List.of(3, 3, 4, 4, 4, 2, 1), subjects.stream().map(Subject::getCredits).toList());
        assertTrue(subjects.stream().allMatch(s -> s.getMaxMarks() == 100));
    }

    @Test
    void totalsAre21CreditsAnd700Marks() {
        assertEquals(7, defaults.getSubjects().size());
        assertEquals(21, defaults.getTotalCredits());
        assertEquals(700, defaults.getMaxTotalMarks());
        assertTrue(defaults.hasUniformMaxMarks());
    }

    @Test
    void labCombinationsAreSingleSubjects() {
        // A combined theory + lab course is one subject with one set of marks and one credit value.
        assertEquals(1, defaults.getSubjects().stream().filter(s -> s.getName().startsWith("Data Structures")).count());
        assertEquals(1, defaults.getSubjects().stream()
                .filter(s -> s.getName().startsWith("Object Oriented Programming")).count());
    }

    @Test
    void defaultGradingScaleIsUsed() {
        assertEquals(GradingPolicy.defaults(), defaults.getGradingPolicy());
    }

    @Test
    void aSemesterWithoutCreditsIsRejected() {
        List<Subject> noCredits = List.of(new Subject("seminar", "Seminar", 0, 100));
        assertThrows(IllegalArgumentException.class, () -> new AppSettings("Institute", "SEM 3 A", "2026-2027",
                noCredits, GradingPolicy.defaults()));
    }

    @Test
    void shortChartLabelsAbbreviateLongNames() {
        List<Subject> subjects = defaults.getSubjects();
        assertEquals(List.of("LT", "DMS", "DDCO", "DS + Lab", "OOP + Lab", "UHV", "USP"),
                subjects.stream().map(Subject::getShortName).toList());
        assertEquals("Physics", new Subject("physics", "Physics", 3, 100).getShortName());
        assertEquals("CN + NL", new Subject("cn", "Computer Networks + Network Lab",
                4, 100).getShortName());
    }
}
