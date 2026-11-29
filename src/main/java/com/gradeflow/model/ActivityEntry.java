package com.gradeflow.model;

import java.time.Instant;
import java.util.Objects;

/** One line in the recent-activity log, e.g. "Added Aarav Sharma (Roll 3)". */
public final class ActivityEntry {

    private final Instant timestamp;
    private final ActivityType type;
    private final String message;

    public ActivityEntry(Instant timestamp, ActivityType type, String message) {
        this.timestamp = Objects.requireNonNull(timestamp, "timestamp");
        this.type = Objects.requireNonNull(type, "type");
        this.message = Objects.requireNonNull(message, "message");
    }

    public Instant getTimestamp() {
        return timestamp;
    }

    public ActivityType getType() {
        return type;
    }

    public String getMessage() {
        return message;
    }
}
