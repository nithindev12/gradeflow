package com.gradeflow.server.api;

import com.gradeflow.config.AppSettings;
import com.gradeflow.config.GradeBand;
import com.gradeflow.model.AcademicResult;
import com.gradeflow.model.ActivityEntry;
import com.gradeflow.model.Marksheet;
import com.gradeflow.model.ResultStatus;
import com.gradeflow.model.Sgpa;
import com.gradeflow.model.Student;
import com.gradeflow.model.StudentResult;
import com.gradeflow.model.Subject;
import com.gradeflow.model.SubjectResult;
import com.gradeflow.server.api.ApiModels.ActivityDto;
import com.gradeflow.server.api.ApiModels.CountDto;
import com.gradeflow.server.api.ApiModels.GradeBandDto;
import com.gradeflow.server.api.ApiModels.MarksheetDto;
import com.gradeflow.server.api.ApiModels.PendingDto;
import com.gradeflow.server.api.ApiModels.RankedDto;
import com.gradeflow.server.api.ApiModels.ResultDto;
import com.gradeflow.server.api.ApiModels.SettingsDto;
import com.gradeflow.server.api.ApiModels.SettingsInputDto;
import com.gradeflow.server.api.ApiModels.SgpaHighlightDto;
import com.gradeflow.server.api.ApiModels.StudentDetailDto;
import com.gradeflow.server.api.ApiModels.StudentInputDto;
import com.gradeflow.server.api.ApiModels.StudentSummaryDto;
import com.gradeflow.server.api.ApiModels.SubjectAverageDto;
import com.gradeflow.server.api.ApiModels.SubjectDto;
import com.gradeflow.server.api.ApiModels.SubjectResultDto;
import com.gradeflow.server.api.ApiModels.SubjectStatisticDto;
import com.gradeflow.service.ClassStatistics;
import com.gradeflow.service.RankedResult;
import com.gradeflow.service.SettingsInput;
import com.gradeflow.service.SgpaBand;
import com.gradeflow.service.StudentInput;
import com.gradeflow.service.SubjectStatistic;

import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.OptionalInt;

/** Converts GradeFlow's model objects to and from the API's JSON shapes. */
final class ApiMapper {

    private static final DateTimeFormatter FORM_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private ApiMapper() {
    }

    // ------------------------------------------------------------------ settings

    static SubjectDto subject(Subject subject) {
        return new SubjectDto(subject.getId(), subject.getName(), subject.getShortName(), subject.getCredits(),
                subject.getMaxMarks());
    }

    static SettingsDto settings(AppSettings settings) {
        List<GradeBandDto> bands = new ArrayList<>();
        for (GradeBand band : settings.getGradingPolicy().getBands()) {
            bands.add(new GradeBandDto(band.getLabel(), band.getMinPercentage(), band.getGradePoint()));
        }
        return new SettingsDto(settings.getInstitutionName(), settings.getClassName(), settings.getAcademicYear(),
                settings.getSubjects().stream().map(ApiMapper::subject).toList(), bands,
                settings.getGradingPolicy().getFailLabel(), settings.getTotalCredits(), settings.getMaxTotalMarks(),
                settings.getGradingPolicy().describeScale());
    }

    static SettingsInput settingsInput(SettingsInputDto dto) {
        List<SettingsInput.SubjectInput> subjects = new ArrayList<>();
        if (dto.subjects() != null) {
            dto.subjects().forEach(s -> subjects.add(new SettingsInput.SubjectInput(
                    s.id(), s.name(), s.credits(), s.maxMarks())));
        }
        List<SettingsInput.GradeBandInput> bands = new ArrayList<>();
        if (dto.gradeBands() != null) {
            dto.gradeBands().forEach(b -> bands.add(new SettingsInput.GradeBandInput(
                    b.label(), b.minPercentage(), b.gradePoint())));
        }
        return new SettingsInput(dto.institutionName(), dto.className(), dto.academicYear(), subjects, bands,
                dto.failLabel());
    }

    // ------------------------------------------------------------------ students

    /**
     * The validator expects day/month/year as typed in the desktop form. Browsers'
     * date pickers send ISO dates (2005-08-14), which are converted here.
     */
    static StudentInput studentInput(StudentInputDto dto) {
        String date = dto.dateOfBirth() == null ? "" : dto.dateOfBirth().trim();
        if (date.matches("\\d{4}-\\d{2}-\\d{2}")) {
            try {
                date = LocalDate.parse(date).format(FORM_DATE);
            } catch (DateTimeParseException ignored) {
                // leave as typed; the validator explains what is wrong
            }
        }
        Map<String, String> marks = dto.marks() == null ? Map.of() : new LinkedHashMap<>(dto.marks());
        return new StudentInput(dto.name(), date, dto.remarks(), marks);
    }

    static StudentSummaryDto summary(StudentResult result) {
        Student student = result.getStudent();
        AcademicResult r = result.getResult();
        Optional<Sgpa> sgpa = r.getSgpa();
        return new StudentSummaryDto(student.getRollNumber(), student.getName(), student.getDateOfBirth().toString(),
                student.getRemarks(), r.getTotalMarks(), r.getMaxTotalMarks(), value(r.getPercentage()),
                sgpa.map(Sgpa::format).orElse(null), sgpa.map(ApiMapper::sgpaValue).orElse(null),
                r.getStatus().name(), r.getStatus().getDisplayName(), r.isComplete(),
                r.getCompletedSubjectCount(), r.getSubjectCount());
    }

    static StudentDetailDto detail(StudentResult result) {
        Student student = result.getStudent();
        return new StudentDetailDto(student.getRollNumber(), student.getName(), student.getDateOfBirth().toString(),
                student.getRemarks(), student.getMarks(), result(result.getResult()));
    }

    static ResultDto result(AcademicResult r) {
        List<SubjectResultDto> subjects = new ArrayList<>();
        for (SubjectResult s : r.getSubjectResults()) {
            Subject subject = s.getSubject();
            OptionalInt marks = s.getMarks();
            subjects.add(new SubjectResultDto(subject.getId(), subject.getName(), subject.getShortName(),
                    subject.getCredits(), subject.getMaxMarks(),
                    marks.isPresent() ? marks.getAsInt() : null,
                    s.getGrade().orElse(null),
                    s.isEntered() ? s.getGradePoint() : null,
                    s.isEntered() ? s.getWeightedGradePoints() : null,
                    marks.isPresent() ? subject.percentageOf(marks.getAsInt()) : null,
                    s.getStatus().name()));
        }
        Optional<Sgpa> sgpa = r.getSgpa();
        return new ResultDto(subjects, r.getTotalMarks(), r.getMaxTotalMarks(), r.getTotalCredits(),
                r.getWeightedGradePoints(), sgpa.map(Sgpa::format).orElse(null),
                sgpa.map(ApiMapper::sgpaValue).orElse(null), value(r.getPercentage()), r.getPercentageDisplay(),
                r.getStatus().name(), r.getStatus().getDisplayName(), r.isComplete(), r.getCompletedSubjectCount(),
                r.getSubjectCount(), r.getFailedSubjects().stream().map(Subject::getName).toList(),
                r.getPendingSubjects().stream().map(Subject::getName).toList(), r.getReasons(), r.describeOutcome());
    }

    static MarksheetDto marksheet(Marksheet marksheet) {
        Student student = marksheet.getStudent();
        return new MarksheetDto(marksheet.getInstitutionName(), marksheet.getClassName(), marksheet.getAcademicYear(),
                marksheet.getIssueDate().toString(), student.getRollNumber(), student.getName(),
                student.getDateOfBirth().toString(), student.getRemarks(), result(marksheet.getResult()),
                marksheet.getGradingPolicy().describeScale());
    }

    // ------------------------------------------------------------------ statistics

    static List<RankedDto> ranked(List<RankedResult> ranked) {
        return ranked.stream().map(r -> new RankedDto(r.rank(), r.result().getRollNumber(), r.result().getName(),
                r.sgpa().format(), sgpaValue(r.sgpa()), value(r.result().getPercentage()))).toList();
    }

    static SgpaHighlightDto highlight(Optional<Sgpa> value, List<StudentResult> students) {
        return value.map(s -> new SgpaHighlightDto(s.format(),
                students.stream().map(StudentResult::getName).toList())).orElse(null);
    }

    static String classAverage(ClassStatistics stats) {
        return stats.getClassAverageSgpa().map(v -> v.setScale(Sgpa.DISPLAY_SCALE, RoundingMode.HALF_UP).toPlainString())
                .orElse(null);
    }

    static List<CountDto> counts(Map<String, Integer> map) {
        return map.entrySet().stream().map(e -> new CountDto(e.getKey(), e.getValue())).toList();
    }

    static List<CountDto> resultCounts(Map<ResultStatus, Integer> map) {
        List<CountDto> counts = new ArrayList<>();
        for (ResultStatus status : ResultStatus.values()) {
            counts.add(new CountDto(status.getDisplayName(), map.getOrDefault(status, 0)));
        }
        return counts;
    }

    static List<CountDto> sgpaBands(List<SgpaBand> bands) {
        return bands.stream().map(b -> new CountDto(b.label(), b.count())).toList();
    }

    static SubjectAverageDto subjectAverage(SubjectStatistic s) {
        return new SubjectAverageDto(s.subject().getId(), s.subject().getName(), s.subject().getShortName(),
                s.subject().getMaxMarks(), value(s.averageMarks()), value(s.averagePercentage()),
                s.studentsWithMarks());
    }

    static SubjectStatisticDto subjectStatistic(SubjectStatistic s) {
        Subject subject = s.subject();
        return new SubjectStatisticDto(subject.getId(), subject.getName(), subject.getShortName(), subject.getCredits(),
                subject.getMaxMarks(), s.studentsWithMarks(), value(s.averageMarks()), value(s.averagePercentage()),
                value(s.highestMarks()), value(s.lowestMarks()),
                s.topScorers().stream().map(Student::getName).toList(), s.passedCount(), s.failedCount(),
                s.pendingCount());
    }

    static PendingDto pending(StudentResult r) {
        return new PendingDto(r.getRollNumber(), r.getName(), r.getResult().getCompletedSubjectCount(),
                r.getResult().getSubjectCount(),
                r.getResult().getPendingSubjects().stream().map(Subject::getName).toList());
    }

    static ActivityDto activity(ActivityEntry entry) {
        return new ActivityDto(entry.getTimestamp().toString(), entry.getType().name(), entry.getMessage());
    }

    // ------------------------------------------------------------------ helpers

    private static Double sgpaValue(Sgpa sgpa) {
        return sgpa.rounded().doubleValue();
    }

    private static Double value(OptionalDouble value) {
        return value.isPresent() ? value.getAsDouble() : null;
    }

    private static Integer value(OptionalInt value) {
        return value.isPresent() ? value.getAsInt() : null;
    }
}
