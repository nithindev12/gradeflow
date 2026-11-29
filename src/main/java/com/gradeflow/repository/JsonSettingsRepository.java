package com.gradeflow.repository;

import com.google.gson.JsonParseException;
import com.gradeflow.config.AppSettings;
import com.gradeflow.config.GradeBand;
import com.gradeflow.config.GradingPolicy;
import com.gradeflow.exception.DataAccessException;
import com.gradeflow.exception.DataLoadException;
import com.gradeflow.exception.OutdatedDataException;
import com.gradeflow.model.Subject;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Stores {@link AppSettings} in {@code settings.json}.
 *
 * <h2>Versions</h2>
 * <ul>
 *   <li><b>Schema 2</b> (current): subjects have {@code credits}; grade bands have {@code gradePoint}.</li>
 *   <li><b>Schema 1</b> (the earlier school-marksheet version): subjects had pass marks
 *       instead of credits, and grades had no grade points. Such a file cannot be
 *       converted meaningfully, so {@link #load()} reports it with an
 *       {@link OutdatedDataException}; the start-up code then backs the file up
 *       ({@link #backupFile(String)}) and continues with the current defaults.
 *       Student records are never touched by this.</li>
 * </ul>
 */
public class JsonSettingsRepository implements SettingsRepository {

    static final int SCHEMA_VERSION = 2;

    private static final Logger LOG = Logger.getLogger(JsonSettingsRepository.class.getName());

    private final JsonFileStore store;
    private final Path backupDirectory;

    public JsonSettingsRepository(Path file, Path backupDirectory) {
        this.store = new JsonFileStore(file);
        this.backupDirectory = Objects.requireNonNull(backupDirectory, "backupDirectory");
    }

    /** True if a settings file has been saved before. */
    public boolean exists() {
        return store.exists();
    }

    @Override
    public AppSettings load() throws DataLoadException {
        Optional<String> text;
        try {
            text = store.read();
        } catch (IOException e) {
            throw new DataLoadException("The settings file could not be opened.", e);
        }
        if (text.isEmpty()) {
            return AppSettings.defaults();
        }
        return fromJson(text.get());
    }

    /**
     * Converts settings to the {@code settings.json} format. Also used by the web
     * server, which stores the same JSON in its database.
     */
    public static String toJson(AppSettings settings) {
        return GsonFactory.create().toJson(toFile(Objects.requireNonNull(settings, "settings")));
    }

    /**
     * Parses text in the {@code settings.json} format.
     *
     * @throws OutdatedDataException if it was saved by the earlier school version
     * @throws DataLoadException     if it is damaged or invalid
     */
    public static AppSettings fromJson(String json) throws DataLoadException {
        SettingsFile data;
        try {
            data = GsonFactory.create().fromJson(json, SettingsFile.class);
        } catch (JsonParseException | IllegalStateException e) {
            throw new DataLoadException("The settings file is damaged and could not be read.", e);
        }
        if (data == null) {
            throw new DataLoadException("The settings file is empty or damaged.");
        }
        if (data.schemaVersion > SCHEMA_VERSION) {
            throw new DataLoadException("The settings file was created by a newer version of GradeFlow.");
        }
        if (isOutdated(data)) {
            throw new OutdatedDataException("The settings file was saved by an earlier version of GradeFlow, "
                    + "before subjects had credits and grades had grade points.");
        }
        try {
            return toSettings(data);
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new DataLoadException("The settings file contains invalid values (" + e.getMessage() + ").", e);
        }
    }

    /** How {@link #loadOrRecover()} obtained the settings. */
    public enum LoadOutcome {
        /** A current settings file was read. */
        LOADED,
        /** No settings file yet: the defaults are used. */
        FIRST_RUN,
        /** An earlier-version file was backed up and replaced by the current defaults. */
        UPGRADED,
        /** A damaged file was backed up; the defaults are used until settings are saved. */
        DAMAGED
    }

    /** Settings plus how they were obtained and, if a file was set aside, where its backup is. */
    public record LoadResult(AppSettings settings, LoadOutcome outcome, Path backup) {
    }

    /**
     * Loads settings, recovering safely from an older or damaged file. Never throws
     * and never discards a file without backing it up first.
     */
    public LoadResult loadOrRecover() {
        boolean existed = exists();
        try {
            return new LoadResult(load(), existed ? LoadOutcome.LOADED : LoadOutcome.FIRST_RUN, null);
        } catch (OutdatedDataException e) {
            LOG.info("Upgrading settings from an earlier GradeFlow version");
            Path backup = backupFile("before-upgrade").orElse(null);
            AppSettings defaults = AppSettings.defaults();
            if (backup != null) {
                try {
                    save(defaults); // the old file is safely backed up, so it can be replaced
                } catch (DataAccessException saveError) {
                    LOG.log(Level.WARNING, "Upgraded settings could not be saved yet", saveError);
                }
            }
            return new LoadResult(defaults, LoadOutcome.UPGRADED, backup);
        } catch (DataLoadException e) {
            LOG.log(Level.WARNING, "Settings file could not be read", e);
            return new LoadResult(AppSettings.defaults(), LoadOutcome.DAMAGED, backupDamagedFile().orElse(null));
        }
    }

    @Override
    public void save(AppSettings settings) throws DataAccessException {
        try {
            store.writeAtomically(toJson(settings));
        } catch (IOException e) {
            LOG.log(Level.SEVERE, "Failed to write " + store.getFile(), e);
            throw new DataAccessException("Settings could not be saved to:\n" + store.getFile()
                    + "\nCheck that the disk is not full and the folder is writable.", e);
        }
    }

    /**
     * Copies the current settings file into the backups folder,
     * e.g. {@code settings-damaged-20261129-101500.json}.
     */
    public Optional<Path> backupFile(String label) {
        try {
            return store.backupTo(backupDirectory, label);
        } catch (IOException e) {
            LOG.log(Level.WARNING, "Could not back up settings file", e);
            return Optional.empty();
        }
    }

    /** Copies a damaged settings file aside before defaults are used in its place. */
    public Optional<Path> backupDamagedFile() {
        return backupFile("damaged");
    }

    @Override
    public String describeLocation() {
        return store.getFile().toString();
    }

    private static boolean isOutdated(SettingsFile data) {
        if (data.schemaVersion < SCHEMA_VERSION) {
            return true;
        }
        if (data.subjects != null && data.subjects.stream().anyMatch(s -> s != null && s.credits == null)) {
            return true;
        }
        return data.grading != null && data.grading.bands != null
                && data.grading.bands.stream().anyMatch(b -> b != null && b.gradePoint == null);
    }

    private static AppSettings toSettings(SettingsFile data) {
        List<Subject> subjects = new ArrayList<>();
        for (SubjectRecord record : Objects.requireNonNull(data.subjects, "subjects are missing")) {
            Objects.requireNonNull(record, "empty subject");
            subjects.add(new Subject(record.id, record.name,
                    Objects.requireNonNull(record.credits, "credits are missing"),
                    Objects.requireNonNull(record.maxMarks, "maximum marks are missing")));
        }
        GradingRecord grading = Objects.requireNonNull(data.grading, "grading scale is missing");
        List<GradeBand> bands = new ArrayList<>();
        for (GradeBandRecord record : Objects.requireNonNull(grading.bands, "grade bands are missing")) {
            Objects.requireNonNull(record, "empty grade band");
            bands.add(new GradeBand(record.label, Objects.requireNonNull(record.minPercentage, "minimum is missing"),
                    Objects.requireNonNull(record.gradePoint, "grade point is missing")));
        }
        return new AppSettings(data.institutionName, data.className, data.academicYear,
                subjects, new GradingPolicy(bands, grading.failLabel));
    }

    private static SettingsFile toFile(AppSettings settings) {
        SettingsFile file = new SettingsFile();
        file.schemaVersion = SCHEMA_VERSION;
        file.institutionName = settings.getInstitutionName();
        file.className = settings.getClassName();
        file.academicYear = settings.getAcademicYear();
        file.subjects = new ArrayList<>();
        for (Subject subject : settings.getSubjects()) {
            SubjectRecord record = new SubjectRecord();
            record.id = subject.getId();
            record.name = subject.getName();
            record.credits = subject.getCredits();
            record.maxMarks = subject.getMaxMarks();
            file.subjects.add(record);
        }
        file.grading = new GradingRecord();
        file.grading.failLabel = settings.getGradingPolicy().getFailLabel();
        file.grading.bands = new ArrayList<>();
        for (GradeBand band : settings.getGradingPolicy().getBands()) {
            GradeBandRecord record = new GradeBandRecord();
            record.label = band.getLabel();
            record.minPercentage = band.getMinPercentage();
            record.gradePoint = band.getGradePoint();
            file.grading.bands.add(record);
        }
        return file;
    }

    static final class SettingsFile {
        int schemaVersion;
        String institutionName;
        String className;
        String academicYear;
        List<SubjectRecord> subjects;
        GradingRecord grading;
    }

    /** Boxed numbers distinguish "missing in an older file" (null) from a real value. */
    static final class SubjectRecord {
        String id;
        String name;
        Integer credits;
        Integer maxMarks;
    }

    static final class GradingRecord {
        List<GradeBandRecord> bands;
        String failLabel;
    }

    static final class GradeBandRecord {
        String label;
        Double minPercentage;
        Integer gradePoint;
    }
}
