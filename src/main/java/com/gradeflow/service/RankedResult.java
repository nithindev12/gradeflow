package com.gradeflow.service;

import com.gradeflow.model.Sgpa;
import com.gradeflow.model.StudentResult;

/**
 * A student's position on the SGPA leaderboard. Students with exactly the same
 * SGPA share a rank ("standard competition ranking": 1, 2, 2, 4, ...).
 */
public record RankedResult(int rank, StudentResult result) {

    /** The ranked student's SGPA (always present: only complete results are ranked). */
    public Sgpa sgpa() {
        return result.getSgpa().orElseThrow();
    }
}
