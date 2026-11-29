package com.gradeflow.server.api;

import com.gradeflow.config.AppSettings;
import com.gradeflow.exception.GradeFlowException;
import com.gradeflow.model.StudentResult;
import com.gradeflow.server.api.ApiModels.AnalyticsDto;
import com.gradeflow.server.api.ApiModels.DashboardDto;
import com.gradeflow.server.workspace.WorkspaceService;
import com.gradeflow.service.ClassStatistics;
import com.gradeflow.service.StatisticsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.OptionalDouble;

/** Dashboard and analytics figures, computed by the shared {@link StatisticsService}. */
@RestController
@RequestMapping("/api")
public class InsightsController {

    private static final int RECENT_ACTIVITY = 8;

    private final WorkspaceService workspaces;
    private final CurrentUser user;

    public InsightsController(WorkspaceService workspaces, CurrentUser user) {
        this.workspaces = workspaces;
        this.user = user;
    }

    @GetMapping("/dashboard")
    public DashboardDto dashboard() throws GradeFlowException {
        return workspaces.read(user.id(), ws -> {
            AppSettings settings = ws.settings().getSettings();
            List<StudentResult> results = ws.marksheets().getAllResults();
            ClassStatistics stats = ws.statistics().compute(results, settings);
            return new DashboardDto(stats.getTotalStudents(), ws.students().peekNextRollNumber(),
                    settings.getSubjects().size(), settings.getTotalCredits(), stats.getCompleteCount(),
                    stats.getIncompleteCount(), stats.getPassedCount(), stats.getFailedCount(),
                    stats.getPassPercentageOfComplete(), ApiMapper.classAverage(stats),
                    value(stats.getClassAveragePercentage()),
                    ApiMapper.highlight(stats.getHighestSgpaValue(), stats.getHighestSgpa()),
                    ApiMapper.highlight(stats.getLowestSgpaValue(), stats.getLowestSgpa()),
                    ApiMapper.counts(stats.getGradeDistribution()),
                    stats.getSubjectStatistics().stream().map(ApiMapper::subjectAverage).toList(),
                    settings.hasUniformMaxMarks(),
                    ApiMapper.ranked(stats.getTopRanked(StatisticsService.TOP_PERFORMER_LIMIT)),
                    ws.activityLog().recent(RECENT_ACTIVITY).stream().map(ApiMapper::activity).toList(),
                    ws.sampleData().getSampleSize());
        });
    }

    @GetMapping("/analytics")
    public AnalyticsDto analytics() throws GradeFlowException {
        return workspaces.read(user.id(), ws -> {
            ClassStatistics stats = ws.statistics().compute(ws.marksheets().getAllResults(),
                    ws.settings().getSettings());
            return new AnalyticsDto(stats.getTotalStudents(), stats.getCompleteCount(), stats.getPassedCount(),
                    stats.getFailedCount(), stats.getPassPercentageOfComplete(), ApiMapper.classAverage(stats),
                    value(stats.getClassAveragePercentage()),
                    ApiMapper.resultCounts(stats.getResultDistribution()),
                    ApiMapper.sgpaBands(stats.getSgpaDistribution()),
                    ApiMapper.counts(stats.getGradeDistribution()),
                    stats.getSubjectStatistics().stream().map(ApiMapper::subjectStatistic).toList(),
                    ApiMapper.ranked(stats.getLeaderboard()),
                    stats.getPendingResults().stream().map(ApiMapper::pending).toList());
        });
    }

    private static Double value(OptionalDouble value) {
        return value.isPresent() ? value.getAsDouble() : null;
    }
}
