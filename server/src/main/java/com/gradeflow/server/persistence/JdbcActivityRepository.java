package com.gradeflow.server.persistence;

import com.gradeflow.exception.DataAccessException;
import com.gradeflow.exception.DataLoadException;
import com.gradeflow.model.ActivityEntry;
import com.gradeflow.model.ActivityType;
import com.gradeflow.repository.ActivityRepository;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/** Stores one teacher's recent-activity log in the {@code activity} table. */
public class JdbcActivityRepository implements ActivityRepository {

    private final JdbcTemplate jdbc;
    private final String ownerId;

    public JdbcActivityRepository(JdbcTemplate jdbc, String ownerId) {
        this.jdbc = Objects.requireNonNull(jdbc, "jdbc");
        this.ownerId = Objects.requireNonNull(ownerId, "ownerId");
    }

    @Override
    public List<ActivityEntry> load() throws DataLoadException {
        try {
            List<ActivityEntry> entries = new ArrayList<>();
            jdbc.query("SELECT occurred_at, type, message FROM activity WHERE owner_id = ? ORDER BY id DESC",
                    rs -> {
                        ActivityType type;
                        try {
                            type = ActivityType.valueOf(rs.getString("type"));
                        } catch (IllegalArgumentException unknown) {
                            return;
                        }
                        OffsetDateTime at = rs.getObject("occurred_at", OffsetDateTime.class);
                        entries.add(new ActivityEntry(at.toInstant(), type, rs.getString("message")));
                    }, ownerId);
            return entries;
        } catch (org.springframework.dao.DataAccessException e) {
            throw new DataLoadException("The activity log could not be loaded.", e);
        }
    }

    /** Replaces the stored log with {@code entries} (newest first). */
    @Override
    public void save(List<ActivityEntry> entries) throws DataAccessException {
        try {
            jdbc.update("DELETE FROM activity WHERE owner_id = ?", ownerId);
            List<Object[]> rows = new ArrayList<>();
            // Insert oldest first so that a higher id always means a newer entry.
            for (int i = entries.size() - 1; i >= 0; i--) {
                ActivityEntry entry = entries.get(i);
                rows.add(new Object[]{ownerId, OffsetDateTime.ofInstant(entry.getTimestamp(), ZoneOffset.UTC),
                        entry.getType().name(), entry.getMessage()});
            }
            if (!rows.isEmpty()) {
                jdbc.batchUpdate("INSERT INTO activity (owner_id, occurred_at, type, message) VALUES (?, ?, ?, ?)",
                        rows);
            }
        } catch (org.springframework.dao.DataAccessException e) {
            throw new DataAccessException("The activity log could not be saved.", e);
        }
    }
}
