package com.gradeflow.service;

import com.gradeflow.model.Student;
import com.gradeflow.model.Subject;

import java.util.List;
import java.util.OptionalDouble;
import java.util.OptionalInt;

/**
 * Class-level figures for one subject, over the students who have marks for it.
 *
 * @param studentsWithMarks students whose marks for this subject are entered
 * @param averageMarks      mean of the entered marks (empty if none)
 * @param highestMarks      best entered marks (empty if none)
 * @param lowestMarks       lowest entered marks (empty if none)
 * @param topScorers        every student who achieved the highest marks (ties are all listed)
 * @param passedCount       entered marks with a passing grade
 * @param failedCount       entered marks with the fail grade
 * @param pendingCount      students with no marks yet for this subject
 */
public record SubjectStatistic(Subject subject, int studentsWithMarks, OptionalDouble averageMarks,
                               OptionalInt highestMarks, OptionalInt lowestMarks, List<Student> topScorers,
                               int passedCount, int failedCount, int pendingCount) {

    public SubjectStatistic {
        topScorers = List.copyOf(topScorers);
    }

    /** Average as a percentage of the subject's maximum (empty if no marks). */
    public OptionalDouble averagePercentage() {
        return averageMarks.isPresent()
                ? OptionalDouble.of(averageMarks.getAsDouble() * 100.0 / subject.getMaxMarks())
                : OptionalDouble.empty();
    }
}
