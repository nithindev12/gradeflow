package com.gradeflow.service;

import com.gradeflow.exception.DataAccessException;
import com.gradeflow.model.ActivityEntry;
import com.gradeflow.model.ActivityType;
import com.gradeflow.repository.ActivityRepository;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Keeps the most recent {@value #MAX_ENTRIES} events for the dashboard.
 *
 * <p>The activity log is a convenience feature, so a failure to save it is
 * logged but never interrupts the user's real work.</p>
 */
public class ActivityLog {

    public static final int MAX_ENTRIES = 50;

    private static final Logger LOG = Logger.getLogger(ActivityLog.class.getName());

    private final ActivityRepository repository;
    private final Clock clock;
    private final List<ActivityEntry> entries;
    private final List<Runnable> listeners = new CopyOnWriteArrayList<>();

    public ActivityLog(ActivityRepository repository, List<ActivityEntry> initialEntries, Clock clock) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.entries = new ArrayList<>(initialEntries.subList(0, Math.min(initialEntries.size(), MAX_ENTRIES)));
    }

    public void record(ActivityType type, String message) {
        List<ActivityEntry> snapshot;
        synchronized (this) {
            entries.add(0, new ActivityEntry(clock.instant(), type, message));
            while (entries.size() > MAX_ENTRIES) {
                entries.remove(entries.size() - 1);
            }
            snapshot = List.copyOf(entries);
        }
        try {
            repository.save(snapshot);
        } catch (DataAccessException e) {
            LOG.log(Level.WARNING, "Activity log could not be saved", e);
        }
        listeners.forEach(Runnable::run);
    }

    /** Newest first, at most {@code limit} entries. */
    public synchronized List<ActivityEntry> recent(int limit) {
        return List.copyOf(entries.subList(0, Math.min(limit, entries.size())));
    }

    public void addChangeListener(Runnable listener) {
        listeners.add(Objects.requireNonNull(listener, "listener"));
    }
}
