package com.gradeflow.server.workspace;

import com.gradeflow.config.AppSettings;
import com.gradeflow.exception.DataAccessException;
import com.gradeflow.model.ActivityEntry;
import com.gradeflow.server.persistence.JdbcActivityRepository;
import com.gradeflow.server.persistence.JdbcSettingsRepository;
import com.gradeflow.server.persistence.JdbcStudentRepository;
import com.gradeflow.service.ActivityLog;
import com.gradeflow.service.MarksheetService;
import com.gradeflow.service.ResultCalculator;
import com.gradeflow.service.SampleDataService;
import com.gradeflow.service.SettingsService;
import com.gradeflow.service.SettingsValidator;
import com.gradeflow.service.StatisticsService;
import com.gradeflow.service.StudentService;
import com.gradeflow.service.StudentValidator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Clock;
import java.util.List;

/**
 * One teacher's GradeFlow, wired exactly like the desktop app's {@code AppContext}
 * but backed by the database. Created for a single request by {@link WorkspaceService}.
 */
public final class Workspace {

    private static final Logger LOG = LoggerFactory.getLogger(Workspace.class);

    private final String ownerId;
    private final Clock clock;
    private final JdbcStudentRepository studentRepository;
    private final JdbcSettingsRepository settingsRepository;
    private final ActivityLog activityLog;
    private final SettingsService settingsService;
    private final StudentValidator studentValidator;
    private final StudentService studentService;
    private final MarksheetService marksheetService;
    private final StatisticsService statisticsService;
    private final SampleDataService sampleDataService;
    private final SettingsValidator settingsValidator;

    Workspace(JdbcTemplate jdbc, String ownerId, Clock clock) throws DataAccessException {
        this.ownerId = ownerId;
        this.clock = clock;
        this.studentRepository = new JdbcStudentRepository(jdbc, ownerId, clock);
        this.settingsRepository = new JdbcSettingsRepository(jdbc, ownerId);
        AppSettings settings = settingsRepository.loadOrDefaults();
        JdbcActivityRepository activityRepository = new JdbcActivityRepository(jdbc, ownerId);
        List<ActivityEntry> activity;
        try {
            activity = activityRepository.load();
        } catch (DataAccessException e) {
            LOG.warn("Activity log could not be read; starting a new one", e);
            activity = List.of();
        }
        this.activityLog = new ActivityLog(activityRepository, activity, clock);
        this.settingsService = new SettingsService(settingsRepository, settings, studentRepository, activityLog);
        this.studentValidator = new StudentValidator(clock);
        this.studentService = new StudentService(studentRepository, settingsService, studentValidator, activityLog);
        this.marksheetService = new MarksheetService(studentService, settingsService, new ResultCalculator(), clock);
        this.statisticsService = new StatisticsService();
        this.sampleDataService = new SampleDataService(studentService, settingsService);
        this.settingsValidator = new SettingsValidator();
    }

    public String ownerId() {
        return ownerId;
    }

    public Clock clock() {
        return clock;
    }

    public JdbcStudentRepository studentRepository() {
        return studentRepository;
    }

    public JdbcSettingsRepository settingsRepository() {
        return settingsRepository;
    }

    public ActivityLog activityLog() {
        return activityLog;
    }

    public SettingsService settings() {
        return settingsService;
    }

    public StudentValidator studentValidator() {
        return studentValidator;
    }

    public StudentService students() {
        return studentService;
    }

    public MarksheetService marksheets() {
        return marksheetService;
    }

    public StatisticsService statistics() {
        return statisticsService;
    }

    public SampleDataService sampleData() {
        return sampleDataService;
    }

    public SettingsValidator settingsValidator() {
        return settingsValidator;
    }
}
