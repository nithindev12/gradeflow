package com.gradeflow.repository;

import com.gradeflow.config.AppSettings;
import com.gradeflow.exception.DataAccessException;
import com.gradeflow.exception.DataLoadException;

/** Storage abstraction for application settings. */
public interface SettingsRepository {

    /**
     * Loads saved settings, or returns {@link AppSettings#defaults()} if none have been saved yet.
     *
     * @throws DataLoadException if a settings file exists but cannot be understood
     */
    AppSettings load() throws DataLoadException;

    void save(AppSettings settings) throws DataAccessException;

    String describeLocation();
}
