package com.gradeflow.server.api;

import java.util.List;
import java.util.Map;

/**
 * The JSON shapes exchanged with the web app. Numbers that can be "not entered
 * yet" are {@code null} rather than 0, matching the desktop app's Pending rule.
 */
public final class ApiModels {

    private ApiModels() {
    }

    // ------------------------------------------------------------------ settings

    public record SubjectDto(String id, String name, String shortName, int credits, int maxMarks) {
    }

    public record GradeBandDto(String label, double minPercentage, int gradePoint) {
    }

    public record SettingsDto(String institutionName, String className, String academicYear,
                              List<SubjectDto> subjects, List<GradeBandDto> gradeBands, String failLabel,
                              int totalCredits, int maxTotalMarks, List<String> scale) {
    }

    /** Settings as typed in the form; numbers are text so the server can explain bad input. */
    public record SettingsInputDto(String institutionName, String className, String academicYear,
                                   List<SubjectInputDto> subjects, List<GradeBandInputDto> gradeBands,
                                   String failLabel) {
    }

    public record SubjectInputDto(String id, String name, String credits, String maxMarks) {
    }

    public record GradeBandInputDto(String label, String minPercentage, String gradePoint) {
    }

    public record SettingsImpactDto(List<String> impact) {
    }

    // ------------------------------------------------------------------ students and results

    public record StudentInputDto(String name, String dateOfBirth, String remarks, Map<String, String> marks) {
    }

    public record SubjectResultDto(String subjectId, String subjectName, String shortName, int credits, int maxMarks,
                                   Integer marks, String grade, Integer gradePoint, Integer weighted,
                                   Double percentage, String status) {
    }

    public record ResultDto(List<SubjectResultDto> subjects, int totalMarks, int maxTotalMarks, int totalCredits,
                            int weightedGradePoints, String sgpa, Double sgpaValue, Double percentage,
                            String percentageDisplay, String status, String statusLabel, boolean complete,
                            int completedSubjects, int subjectCount, List<String> failedSubjects,
                            List<String> pendingSubjects, List<String> reasons, String outcome) {
    }

    public record StudentSummaryDto(int rollNumber, String name, String dateOfBirth, String remarks,
                                    int totalMarks, int maxTotalMarks, Double percentage, String sgpa,
                                    Double sgpaValue, String status, String statusLabel, boolean complete,
                                    int completedSubjects, int subjectCount) {
    }

    public record StudentDetailDto(int rollNumber, String name, String dateOfBirth, String remarks,
                                   Map<String, Integer> marks, ResultDto result) {
    }

    public record StudentListDto(List<StudentSummaryDto> students, int nextRollNumber, int total) {
    }

    public record MarksPreviewDto(Map<String, String> marks) {
    }

    // ------------------------------------------------------------------ dashboard and analytics

    public record CountDto(String label, int count) {
    }

    public record RankedDto(int rank, int rollNumber, String name, String sgpa, Double sgpaValue, Double percentage) {
    }

    public record SgpaHighlightDto(String sgpa, List<String> names) {
    }

    public record SubjectAverageDto(String subjectId, String name, String shortName, int maxMarks,
                                    Double averageMarks, Double averagePercentage, int studentsWithMarks) {
    }

    public record ActivityDto(String timestamp, String type, String message) {
    }

    public record DashboardDto(int totalStudents, int nextRollNumber, int subjectCount, int totalCredits,
                               int completeCount, int incompleteCount, int passedCount, int failedCount,
                               double passPercentage, String classAverageSgpa, Double classAveragePercentage,
                               SgpaHighlightDto highestSgpa, SgpaHighlightDto lowestSgpa,
                               List<CountDto> gradeDistribution, List<SubjectAverageDto> subjectAverages,
                               boolean uniformMaxMarks, List<RankedDto> leaderboard, List<ActivityDto> activity,
                               int sampleSize) {
    }

    public record SubjectStatisticDto(String subjectId, String name, String shortName, int credits, int maxMarks,
                                      int studentsWithMarks, Double averageMarks, Double averagePercentage,
                                      Integer highestMarks, Integer lowestMarks, List<String> topScorers,
                                      int passedCount, int failedCount, int pendingCount) {
    }

    public record PendingDto(int rollNumber, String name, int completedSubjects, int subjectCount,
                             List<String> pendingSubjects) {
    }

    public record AnalyticsDto(int totalStudents, int completeCount, int passedCount, int failedCount,
                               double passPercentage, String classAverageSgpa, Double classAveragePercentage,
                               List<CountDto> resultDistribution, List<CountDto> sgpaDistribution,
                               List<CountDto> gradeDistribution, List<SubjectStatisticDto> subjects,
                               List<RankedDto> leaderboard, List<PendingDto> pending) {
    }

    // ------------------------------------------------------------------ marksheets

    public record MarksheetDto(String institutionName, String className, String academicYear, String issueDate,
                               int rollNumber, String name, String dateOfBirth, String remarks,
                               ResultDto result, List<String> scale) {
    }

    // ------------------------------------------------------------------ data

    public record MessageDto(String message) {
    }

    public record ImportResultDto(String message, int studentsImported, boolean settingsImported,
                                  int nextRollNumber) {
    }

    public record ErrorDto(String message, Map<String, String> fieldErrors) {
    }
}
