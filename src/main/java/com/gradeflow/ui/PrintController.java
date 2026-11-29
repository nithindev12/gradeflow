package com.gradeflow.ui;

import com.gradeflow.exception.ExportException;
import com.gradeflow.export.MarksheetPrintable;
import com.gradeflow.model.ActivityType;
import com.gradeflow.model.Marksheet;
import com.gradeflow.service.ActivityLog;
import com.gradeflow.ui.dialogs.Dialogs;

import java.awt.Component;
import java.awt.HeadlessException;
import java.awt.print.PageFormat;
import java.awt.print.PrinterException;
import java.awt.print.PrinterJob;
import java.util.List;
import java.util.Objects;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Prints marksheets with the standard Java print dialog ({@link PrinterJob}). */
public final class PrintController {

    private static final Logger LOG = Logger.getLogger(PrintController.class.getName());

    private final Navigator navigator;
    private final ActivityLog activityLog;

    public PrintController(Navigator navigator, ActivityLog activityLog) {
        this.navigator = Objects.requireNonNull(navigator, "navigator");
        this.activityLog = Objects.requireNonNull(activityLog, "activityLog");
    }

    public void print(Component parent, List<Marksheet> marksheets, String jobName) {
        if (marksheets.isEmpty()) {
            Dialogs.info(parent, "Nothing to print", "Select a student to print their marksheet.");
            return;
        }
        if (PrinterJob.lookupPrintServices().length == 0) {
            Dialogs.info(parent, "No printer available",
                    "No printer is set up on this computer. Use Export PDF to save the marksheet and print it later.");
            return;
        }
        PrinterJob job = PrinterJob.getPrinterJob();
        job.setJobName(jobName);
        PageFormat format = job.validatePage(MarksheetPrintable.a4PageFormat(job.defaultPage()));
        job.setPrintable(new MarksheetPrintable(marksheets), format);
        boolean confirmed;
        try {
            confirmed = job.printDialog();
        } catch (HeadlessException e) {
            Dialogs.error(parent, "Printing unavailable", "Printing needs a graphical desktop session.");
            return;
        }
        if (!confirmed) {
            navigator.showInfo("Printing cancelled.");
            return;
        }
        BackgroundTask.run(parent, () -> {
            job.print();
            return marksheets.size();
        }, count -> {
            activityLog.record(ActivityType.PRINTED, "Printed " + (count == 1
                    ? "the marksheet for " + marksheets.get(0).getStudent().getName()
                    : count + " marksheets"));
            navigator.showSuccess("Sent " + (count == 1 ? "1 marksheet" : count + " marksheets") + " to the printer.");
        }, error -> {
            LOG.log(Level.SEVERE, "Printing failed", error);
            String message = error instanceof PrinterException
                    ? "The printer reported a problem. Check that it is switched on and connected, then try again."
                    : "An unexpected problem stopped printing. Details were written to the log file.";
            navigator.showError("Printing failed", new ExportException(message, error));
        });
    }
}
