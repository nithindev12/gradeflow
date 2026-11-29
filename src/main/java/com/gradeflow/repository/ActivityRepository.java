package com.gradeflow.repository;

import com.gradeflow.exception.DataAccessException;
import com.gradeflow.exception.DataLoadException;
import com.gradeflow.model.ActivityEntry;

import java.util.List;

/** Storage abstraction for the recent-activity log. */
public interface ActivityRepository {

    /** Newest entry first. Returns an empty list if nothing has been saved yet. */
    List<ActivityEntry> load() throws DataLoadException;

    /** Saves the given entries (newest first), replacing what was stored. */
    void save(List<ActivityEntry> entries) throws DataAccessException;
}
