package com.gradeflow.repository;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.google.gson.reflect.TypeToken;
import com.gradeflow.exception.DataAccessException;
import com.gradeflow.exception.DataLoadException;
import com.gradeflow.model.ActivityEntry;
import com.gradeflow.model.ActivityType;

import java.io.IOException;
import java.lang.reflect.Type;
import java.nio.file.Path;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Stores the recent-activity log in {@code activity.json}. */
public class JsonActivityRepository implements ActivityRepository {

    private static final Type RECORD_LIST = new TypeToken<List<ActivityRecord>>() { }.getType();

    private final JsonFileStore store;
    private final Gson gson = GsonFactory.create();

    public JsonActivityRepository(Path file) {
        this.store = new JsonFileStore(file);
    }

    @Override
    public List<ActivityEntry> load() throws DataLoadException {
        Optional<String> text;
        try {
            text = store.read();
        } catch (IOException e) {
            throw new DataLoadException("The activity log could not be opened.", e);
        }
        if (text.isEmpty()) {
            return List.of();
        }
        try {
            List<ActivityRecord> records = gson.fromJson(text.get(), RECORD_LIST);
            List<ActivityEntry> entries = new ArrayList<>();
            if (records != null) {
                for (ActivityRecord record : records) {
                    if (record != null && record.timestamp != null && record.type != null && record.message != null) {
                        entries.add(new ActivityEntry(Instant.parse(record.timestamp),
                                ActivityType.valueOf(record.type), record.message));
                    }
                }
            }
            return entries;
        } catch (JsonParseException | IllegalStateException | IllegalArgumentException | DateTimeParseException e) {
            throw new DataLoadException("The activity log is damaged.", e);
        }
    }

    @Override
    public void save(List<ActivityEntry> entries) throws DataAccessException {
        List<ActivityRecord> records = new ArrayList<>();
        for (ActivityEntry entry : entries) {
            ActivityRecord record = new ActivityRecord();
            record.timestamp = entry.getTimestamp().toString();
            record.type = entry.getType().name();
            record.message = entry.getMessage();
            records.add(record);
        }
        try {
            store.writeAtomically(gson.toJson(records, RECORD_LIST));
        } catch (IOException e) {
            throw new DataAccessException("The activity log could not be saved.", e);
        }
    }

    static final class ActivityRecord {
        String timestamp;
        String type;
        String message;
    }
}
