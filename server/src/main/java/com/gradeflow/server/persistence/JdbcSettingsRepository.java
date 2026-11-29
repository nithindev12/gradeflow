package com.gradeflow.server.persistence;

import com.gradeflow.config.AppSettings;
import com.gradeflow.exception.DataAccessException;
import com.gradeflow.exception.DataLoadException;
import com.gradeflow.repository.JsonSettingsRepository;
import com.gradeflow.repository.SettingsRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Objects;

/**
 * Stores one teacher's settings in {@code workspaces.settings_json}, using the
 * desktop app's {@code settings.json} format. A workspace that has never saved
 * settings uses {@link AppSettings#defaults()}.
 */
public class JdbcSettingsRepository implements SettingsRepository {

    private static final Logger LOG = LoggerFactory.getLogger(JdbcSettingsRepository.class);

    private final JdbcTemplate jdbc;
    private final String ownerId;

    public JdbcSettingsRepository(JdbcTemplate jdbc, String ownerId) {
        this.jdbc = Objects.requireNonNull(jdbc, "jdbc");
        this.ownerId = Objects.requireNonNull(ownerId, "ownerId");
    }

    @Override
    public AppSettings load() throws DataLoadException {
        List<String> rows;
        try {
            rows = jdbc.queryForList("SELECT settings_json FROM workspaces WHERE owner_id = ?", String.class, ownerId);
        } catch (org.springframework.dao.DataAccessException e) {
            throw new DataLoadException("Settings could not be loaded from the database.", e);
        }
        String json = rows.isEmpty() ? null : rows.get(0);
        if (json == null || json.isBlank()) {
            return AppSettings.defaults();
        }
        return JsonSettingsRepository.fromJson(json);
    }

    /** Like {@link #load()}, but falls back to the defaults if the stored settings cannot be read. */
    public AppSettings loadOrDefaults() {
        try {
            return load();
        } catch (DataLoadException e) {
            LOG.warn("Stored settings for a workspace could not be read; using defaults", e);
            return AppSettings.defaults();
        }
    }

    @Override
    public void save(AppSettings settings) throws DataAccessException {
        try {
            jdbc.update("UPDATE workspaces SET settings_json = ? WHERE owner_id = ?",
                    JsonSettingsRepository.toJson(settings), ownerId);
        } catch (org.springframework.dao.DataAccessException e) {
            throw new DataAccessException("Settings could not be saved to the database. Nothing was changed.", e);
        }
    }

    @Override
    public String describeLocation() {
        return "Online database";
    }
}
