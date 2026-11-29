package com.gradeflow;

import com.gradeflow.config.AppPaths;
import com.gradeflow.config.AppSettings;
import com.gradeflow.export.CsvExportService;
import com.gradeflow.export.PdfExportService;
import com.gradeflow.model.ActivityEntry;
import com.gradeflow.repository.ActivityRepository;
import com.gradeflow.repository.SettingsRepository;
import com.gradeflow.repository.StudentRepository;
import com.gradeflow.service.ActivityLog;
import com.gradeflow.service.MarksheetService;
import com.gradeflow.service.ResultCalculator;
import com.gradeflow.service.SampleDataService;
import com.gradeflow.service.SettingsService;
import com.gradeflow.service.SettingsValidator;
import com.gradeflow.service.StatisticsService;
import com.gradeflow.service.StudentService;
import com.gradeflow.service.StudentValidator;

import java.time.Clock;
import java.util.List;
import java.util.Objects;

/**
 * Creates and wires every service once, at start-up ("composition root").
 *
 * <p>Screens receive this context and ask it for the services they need. No
 * class creates its own dependencies, which keeps the business logic easy to
 * test with temporary folders and fixed clocks.</p>
 */
public final class AppContext {

    private final AppPaths paths;
    private final Clock clock;
    private final ActivityLog activityLog;
    private final SettingsService settingsService;
    private final StudentService studentService;
    private final MarksheetService marksheetService;
    private final StatisticsService statisticsService;
    private final SampleDataService sampleDataService;
    private final SettingsValidator settingsValidator;
    private final StudentValidator studentValidator;
    private final PdfExportService pdfExportService;
    private final CsvExportService csvExportService;

    public AppContext(AppPaths paths, Clock clock, StudentRepository studentRepository,
                      SettingsRepository settingsRepository, AppSettings initialSettings,
                      ActivityRepository activityRepository, List<ActivityEntry> initialActivity) {
        this.paths = Objects.requireNonNull(paths, "paths");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.activityLog = new ActivityLog(activityRepository, initialActivity, clock);
        this.settingsService = new SettingsService(settingsRepository, initialSettings, studentRepository, activityLog);
        this.studentValidator = new StudentValidator(clock);
        this.studentService = new StudentService(studentRepository, settingsService, studentValidator, activityLog);
        this.marksheetService = new MarksheetService(studentService, settingsService, new ResultCalculator(), clock);
        this.statisticsService = new StatisticsService();
        this.sampleDataService = new SampleDataService(studentService, settingsService);
        this.settingsValidator = new SettingsValidator();
        this.pdfExportService = new PdfExportService();
        this.csvExportService = new CsvExportService();
    }

    public AppPaths getPaths() {
        return paths;
    }

    public Clock getClock() {
        return clock;
    }

    public ActivityLog getActivityLog() {
        return activityLog;
    }

    public SettingsService getSettingsService() {
        return settingsService;
    }

    public StudentService getStudentService() {
        return studentService;
    }

    public StudentValidator getStudentValidator() {
        return studentValidator;
    }

    public MarksheetService getMarksheetService() {
        return marksheetService;
    }

    public StatisticsService getStatisticsService() {
        return statisticsService;
    }

    public SampleDataService getSampleDataService() {
        return sampleDataService;
    }

    public SettingsValidator getSettingsValidator() {
        return settingsValidator;
    }

    public PdfExportService getPdfExportService() {
        return pdfExportService;
    }

    public CsvExportService getCsvExportService() {
        return csvExportService;
    }
}
