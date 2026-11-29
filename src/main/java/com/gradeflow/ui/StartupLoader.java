package com.gradeflow.ui;

import com.gradeflow.AppContext;
import com.gradeflow.config.AppPaths;
import com.gradeflow.config.AppSettings;
import com.gradeflow.exception.DataAccessException;
import com.gradeflow.exception.DataLoadException;
import com.gradeflow.model.ActivityEntry;
import com.gradeflow.repository.JsonActivityRepository;
import com.gradeflow.repository.JsonSettingsRepository;
import com.gradeflow.repository.JsonSettingsRepository.LoadOutcome;
import com.gradeflow.repository.JsonStudentRepository;
import com.gradeflow.ui.dialogs.Dialogs;

import javax.swing.JOptionPane;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Loads saved data at start-up and explains to the user anything that needed
 * attention: a damaged file, settings from an earlier version, or student records
 * created with a different subject list. All file handling is done by the
 * repositories; this class only handles the conversation with the user.
 */
public final class StartupLoader {

    private static final Logger LOG = Logger.getLogger(StartupLoader.class.getName());

    private StartupLoader() {
    }

    /** @return the application context, or empty if the user chose to exit */
    public static Optional<AppContext> load(AppPaths paths) {
        Clock clock = Clock.systemDefaultZone();

        JsonSettingsRepository settingsRepository =
                new JsonSettingsRepository(paths.getSettingsFile(), paths.getBackupDirectory());
        JsonSettingsRepository.LoadResult loaded = settingsRepository.loadOrRecover();
        AppSettings settings = loaded.settings();
        String backupNote = loaded.backup() == null ? "" : "\n\nThe previous settings file was kept as:\n" + loaded.backup();
        if (loaded.outcome() == LoadOutcome.DAMAGED) {
            Dialogs.warning(null, "Settings reset to defaults",
                    "GradeFlow could not read its settings file, so the default settings are being used for now. "
                            + "Your student records are not affected." + backupNote);
        } else if (loaded.outcome() == LoadOutcome.UPGRADED) {
            Dialogs.info(null, "Upgraded to semester grading",
                    "GradeFlow now grades each subject with credits and grade points and calculates an SGPA. "
                            + "Your previous settings were saved by an earlier version without credits, so the new "
                            + "defaults are in use: " + describe(settings) + ". You can change them in Settings."
                            + backupNote);
        }

        JsonStudentRepository studentRepository =
                new JsonStudentRepository(paths.getStudentsFile(), paths.getBackupDirectory());
        try {
            studentRepository.load();
        } catch (DataLoadException e) {
            LOG.log(Level.SEVERE, "Student records could not be loaded", e);
            int choice = Dialogs.choose(null, "Student records could not be opened",
                    e.getMessage() + "\n\nFile: " + paths.getStudentsFile()
                            + "\n\nThe file has NOT been changed. You can exit now and restore it from a backup, "
                            + "or keep a copy of the damaged file and start with an empty student list.",
                    JOptionPane.ERROR_MESSAGE, "Exit GradeFlow", "Back up file and start empty");
            if (choice != 1) {
                return Optional.empty();
            }
            try {
                Path backup = studentRepository.recoverFromDamagedFile();
                Dialogs.info(null, "Started with an empty student list",
                        (backup != null ? "The damaged file was copied to:\n" + backup + "\n\n" : "")
                                + "New roll numbers will start from " + studentRepository.peekNextRollNumber() + ".");
            } catch (DataAccessException ex) {
                LOG.log(Level.SEVERE, "Recovery failed", ex);
                Dialogs.error(null, "Recovery failed", ex.getMessage());
                return Optional.empty();
            }
        }

        JsonActivityRepository activityRepository = new JsonActivityRepository(paths.getActivityFile());
        List<ActivityEntry> activity;
        try {
            activity = activityRepository.load();
        } catch (DataLoadException e) {
            LOG.log(Level.WARNING, "Activity log could not be read; starting a new one", e);
            activity = List.of();
        }

        AppContext context = new AppContext(paths, clock, studentRepository, settingsRepository, settings,
                activityRepository, activity);
        explainRecordsFromEarlierVersion(context, settingsRepository, loaded.outcome());
        return Optional.of(context);
    }

    /**
     * Records created with a different subject list (e.g. by the earlier school version)
     * are kept unchanged; they simply show as incomplete. Explain this once.
     */
    private static void explainRecordsFromEarlierVersion(AppContext context, JsonSettingsRepository settingsRepository,
                                                         LoadOutcome outcome) {
        if (outcome != LoadOutcome.FIRST_RUN && outcome != LoadOutcome.UPGRADED) {
            return;
        }
        int legacy = context.getStudentService().countRecordsFromEarlierSubjectList();
        if (legacy == 0) {
            return;
        }
        Dialogs.info(null, "Records from an earlier subject list",
                legacy + (legacy == 1 ? " student record was" : " student records were")
                        + " created with a different subject list. They have been kept exactly as they were, "
                        + "but their marks do not match the current subjects, so they show as Incomplete with "
                        + "SGPA Pending.\n\nEdit a student to enter marks for the current subjects, or use "
                        + "Settings \u203A Sample Data or Delete All to start fresh (a backup is saved first).");
        if (outcome == LoadOutcome.FIRST_RUN) {
            try {
                // Saving the current settings records that this explanation has been shown.
                settingsRepository.save(context.getSettingsService().getSettings());
            } catch (DataAccessException e) {
                LOG.log(Level.WARNING, "Settings could not be saved after the upgrade notice", e);
            }
        }
    }

    private static String describe(AppSettings settings) {
        return settings.getInstitutionName() + ", " + settings.getClassName() + ", " + settings.getAcademicYear()
                + ", " + settings.getSubjects().size() + " subjects (" + settings.getTotalCredits() + " credits)";
    }
}
