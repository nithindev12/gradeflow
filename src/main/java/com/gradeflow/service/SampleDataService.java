package com.gradeflow.service;

import com.gradeflow.exception.DataAccessException;
import com.gradeflow.exception.ValidationException;
import com.gradeflow.model.Student;
import com.gradeflow.model.Subject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Builds the demonstration class: 15 fictional records that borrow the names of
 * well-known technology leaders and computing pioneers.
 *
 * <p>These are sample identities only. The marks, dates of birth and results are
 * invented for demonstration; they do not suggest that any of these people attended
 * the institution or achieved these results. Every sample record carries a remark
 * saying so, which also appears on its marksheet.</p>
 *
 * <p>Demo data is only loaded when the user explicitly asks for it. It never mixes
 * into real records: it either fills an empty class, or (after a confirmation in
 * the UI) backs up and replaces the existing records.</p>
 *
 * <p>With the default seven subjects the set demonstrates:</p>
 * <ul>
 *   <li>SGPAs from 4.86 to 10.00, including exactly 9.00 (189 / 21);</li>
 *   <li>a tie at 9.48 (199 / 21) that shares a leaderboard rank;</li>
 *   <li>every letter grade from O to F;</li>
 *   <li>a FAIL despite an SGPA of 8.14 (one subject below 40);</li>
 *   <li>two incomplete records whose SGPA is Pending.</li>
 * </ul>
 */
public class SampleDataService {

    /** Remark stored on every sample record (and therefore printed on its marksheet). */
    public static final String SAMPLE_REMARK = "Sample record for demonstration only; not a real academic result.";

    private static final Integer PENDING = null;

    /**
     * Name, date of birth, and marks for the seven default subjects in order:
     * Laplace Transforms, Discrete Mathematical Structures, Digital Design and Computer
     * Organization, Data Structures + Lab, Object Oriented Programming + Lab,
     * Universal Human Values, Unix Shell Programming. {@code PENDING} = not entered yet.
     */
    private static final Object[][] SAMPLES = {
            {"Satya Nadella", "14/03/2006", new Integer[]{84, 76, 93, 72, 88, 95, 91}},
            {"Sundar Pichai", "02/07/2006", new Integer[]{92, 88, 95, 90, 94, 89, 96}},
            {"Jensen Huang", "21/11/2005", new Integer[]{95, 91, 97, 93, 90, 92, 98}},
            {"Lisa Su", "09/01/2006", new Integer[]{91, 85, 94, 88, 92, 90, 87}},
            {"Tim Cook", "30/05/2006", new Integer[]{72, 68, 75, 70, 78, 85, 80}},
            {"Linus Torvalds", "17/08/2006", new Integer[]{65, 74, 88, 93, 96, 35, 99}},
            {"Grace Hopper", "05/12/2005", new Integer[]{88, 92, 86, 91, 89, 94, 90}},
            {"Ada Lovelace", "26/02/2006", new Integer[]{97, 95, 84, 80, 82, 88, 86}},
            {"Steve Wozniak", "11/04/2006", new Integer[]{58, 62, 90, 77, 71, 66, 95}},
            {"Margaret Hamilton", "19/09/2006", new Integer[]{86, 91, 88, 93, 85, 96, 92}},
            {"Fei-Fei Li", "03/06/2006", new Integer[]{81, 79, PENDING, 85, 90, PENDING, 88}},
            {"Demis Hassabis", "28/10/2006", new Integer[]{94, 96, 91, PENDING, 93, 90, 95}},
            {"Mark Zuckerberg", "15/07/2006", new Integer[]{52, 47, 61, 68, 74, 57, 70}},
            {"Sam Altman", "07/03/2006", new Integer[]{44, 38, 55, 49, 62, 71, 58}},
            {"Radia Perlman", "22/01/2006", new Integer[]{78, 83, 88, 75, 80, 91, 77}},
    };

    private final StudentService students;
    private final SettingsService settings;

    public SampleDataService(StudentService students, SettingsService settings) {
        this.students = Objects.requireNonNull(students, "students");
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    public int getSampleSize() {
        return SAMPLES.length;
    }

    /**
     * Builds the sample students for the currently configured subjects. With the
     * default seven subjects the marks are exactly as listed above; other subject
     * lists reuse the columns in turn, scaled to each subject's maximum.
     */
    public List<StudentInput> buildSampleInputs() {
        List<Subject> subjects = settings.getSubjects();
        List<StudentInput> inputs = new ArrayList<>();
        for (Object[] sample : SAMPLES) {
            Integer[] marks = (Integer[]) sample[2];
            Map<String, String> rawMarks = new LinkedHashMap<>();
            for (int i = 0; i < subjects.size(); i++) {
                Subject subject = subjects.get(i);
                Integer base = marks[i % marks.length];
                if (base == null) {
                    rawMarks.put(subject.getId(), "");
                } else {
                    int scaled = (int) Math.round(base * subject.getMaxMarks() / 100.0);
                    rawMarks.put(subject.getId(), String.valueOf(Math.min(scaled, subject.getMaxMarks())));
                }
            }
            inputs.add(new StudentInput((String) sample[0], (String) sample[1], SAMPLE_REMARK, rawMarks));
        }
        return inputs;
    }

    /**
     * Loads the sample students.
     *
     * @param replaceExisting must be true if records already exist; they are backed up first
     * @throws IllegalStateException if records exist and {@code replaceExisting} is false
     */
    public List<Student> loadSampleData(boolean replaceExisting) throws ValidationException, DataAccessException {
        if (students.count() > 0 && !replaceExisting) {
            throw new IllegalStateException("Records already exist; sample data would be mixed into real data.");
        }
        return students.replaceAllStudents(buildSampleInputs(), "sample");
    }
}
