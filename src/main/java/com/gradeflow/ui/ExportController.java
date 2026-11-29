package com.gradeflow.ui;

import com.gradeflow.exception.ExportException;
import com.gradeflow.exception.GradeFlowException;
import com.gradeflow.export.Exporter;
import com.gradeflow.model.ActivityType;
import com.gradeflow.service.ActivityLog;
import com.gradeflow.ui.dialogs.Dialogs;
import com.gradeflow.util.TextUtils;

import javax.swing.JFileChooser;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.Component;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * The one export flow used for every format: choose a destination with
 * {@link JFileChooser}, confirm overwriting, export in the background, report
 * success or failure. It works with any {@link Exporter}, so PDF and CSV share it.
 */
public final class ExportController {

    private static final Logger LOG = Logger.getLogger(ExportController.class.getName());

    private final Navigator navigator;
    private final ActivityLog activityLog;
    private File lastDirectory;

    public ExportController(Navigator navigator, ActivityLog activityLog) {
        this.navigator = Objects.requireNonNull(navigator, "navigator");
        this.activityLog = Objects.requireNonNull(activityLog, "activityLog");
    }

    /**
     * @param data          a snapshot of the data, taken on the EDT before the background export starts
     * @param suggestedName file name without extension
     * @param description   what is being exported, for messages (e.g. "marksheet for Aarav Sharma")
     */
    public <T> void export(Component parent, Exporter<T> exporter, T data, String suggestedName, String description) {
        Optional<Path> destination = chooseDestination(parent, exporter, suggestedName);
        if (destination.isEmpty()) {
            return;
        }
        Path target = destination.get();
        BackgroundTask.run(parent, () -> {
            exporter.export(data, target);
            return target;
        }, path -> {
            activityLog.record(ActivityType.EXPORTED, "Exported " + description + " (" + path.getFileName() + ")");
            navigator.showSuccess("Saved " + path.getFileName() + " in " + path.getParent());
        }, error -> {
            LOG.log(Level.SEVERE, "Export failed", error);
            GradeFlowException friendly = error instanceof GradeFlowException g ? g
                    : new ExportException("An unexpected problem stopped the export. Details were written to the log file.", error);
            navigator.showError("Export failed", friendly);
        });
    }

    private Optional<Path> chooseDestination(Component parent, Exporter<?> exporter, String suggestedName) {
        String extension = exporter.getFileExtension();
        JFileChooser chooser = new JFileChooser(startDirectory());
        chooser.setDialogTitle("Export " + exporter.getFormatDescription());
        chooser.setAcceptAllFileFilterUsed(false);
        chooser.setFileFilter(new FileNameExtensionFilter(
                exporter.getFormatDescription() + " (*." + extension + ")", extension));
        chooser.setSelectedFile(new File(chooser.getCurrentDirectory(),
                TextUtils.toFileName(suggestedName) + "." + extension));
        while (true) {
            if (chooser.showSaveDialog(parent) != JFileChooser.APPROVE_OPTION) {
                return Optional.empty();
            }
            File chosen = chooser.getSelectedFile();
            if (!chosen.getName().toLowerCase(Locale.ROOT).endsWith("." + extension)) {
                chosen = new File(chosen.getParentFile(), chosen.getName() + "." + extension);
            }
            if (chosen.isDirectory()) {
                Dialogs.error(parent, "Choose a file", "Please choose a file name, not a folder.");
                continue;
            }
            if (chosen.exists() && !Dialogs.confirm(parent, "Replace file?",
                    chosen.getName() + " already exists. Do you want to replace it?", "Replace", true)) {
                continue;
            }
            lastDirectory = chosen.getParentFile();
            return Optional.of(chosen.toPath());
        }
    }

    private File startDirectory() {
        if (lastDirectory != null && lastDirectory.isDirectory()) {
            return lastDirectory;
        }
        Path documents = Path.of(System.getProperty("user.home"), "Documents");
        return Files.isDirectory(documents) ? documents.toFile() : new File(System.getProperty("user.home"));
    }
}
