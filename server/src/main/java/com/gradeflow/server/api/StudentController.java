package com.gradeflow.server.api;

import com.gradeflow.exception.GradeFlowException;
import com.gradeflow.exception.StudentNotFoundException;
import com.gradeflow.model.Student;
import com.gradeflow.model.StudentResult;
import com.gradeflow.server.api.ApiModels.MarksPreviewDto;
import com.gradeflow.server.api.ApiModels.MessageDto;
import com.gradeflow.server.api.ApiModels.ResultDto;
import com.gradeflow.server.api.ApiModels.StudentDetailDto;
import com.gradeflow.server.api.ApiModels.StudentInputDto;
import com.gradeflow.server.api.ApiModels.StudentListDto;
import com.gradeflow.server.api.ApiModels.StudentSummaryDto;
import com.gradeflow.server.workspace.WorkspaceService;
import com.gradeflow.service.StudentService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** Add, edit, delete and search students; results are calculated by the shared GradeFlow services. */
@RestController
@RequestMapping("/api/students")
public class StudentController {

    private final WorkspaceService workspaces;
    private final CurrentUser user;

    public StudentController(WorkspaceService workspaces, CurrentUser user) {
        this.workspaces = workspaces;
        this.user = user;
    }

    @GetMapping
    public StudentListDto list(@RequestParam(name = "q", required = false) String query) throws GradeFlowException {
        return workspaces.read(user.id(), ws -> {
            List<StudentResult> all = ws.marksheets().getAllResults();
            List<StudentSummaryDto> matches = all.stream()
                    .filter(r -> StudentService.matchesQuery(r.getStudent(), query))
                    .map(ApiMapper::summary)
                    .toList();
            return new StudentListDto(matches, ws.students().peekNextRollNumber(), all.size());
        });
    }

    @GetMapping("/{rollNumber}")
    public StudentDetailDto get(@PathVariable int rollNumber) throws GradeFlowException {
        return workspaces.read(user.id(), ws -> ApiMapper.detail(ws.marksheets().findResult(rollNumber)
                .orElseThrow(() -> new StudentNotFoundException(rollNumber))));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public StudentDetailDto create(@RequestBody StudentInputDto input) throws GradeFlowException {
        return workspaces.write(user.id(), ws -> {
            Student created = ws.students().addStudent(ApiMapper.studentInput(input));
            return ApiMapper.detail(ws.marksheets().resultFor(created));
        });
    }

    @PutMapping("/{rollNumber}")
    public StudentDetailDto update(@PathVariable int rollNumber, @RequestBody StudentInputDto input)
            throws GradeFlowException {
        return workspaces.write(user.id(), ws -> {
            Student updated = ws.students().updateStudent(rollNumber, ApiMapper.studentInput(input));
            return ApiMapper.detail(ws.marksheets().resultFor(updated));
        });
    }

    @DeleteMapping("/{rollNumber}")
    public MessageDto delete(@PathVariable int rollNumber) throws GradeFlowException {
        return workspaces.write(user.id(), ws -> {
            Student removed = ws.students().deleteStudent(rollNumber);
            return new MessageDto("Deleted " + removed.getName() + " (Roll " + removed.getRollNumber()
                    + "). Roll number " + removed.getRollNumber() + " will not be reused.");
        });
    }

    /** Live result while marks are being typed; invalid marks are ignored (shown as pending). */
    @PostMapping("/preview")
    public ResultDto preview(@RequestBody MarksPreviewDto input) throws GradeFlowException {
        return workspaces.read(user.id(), ws -> {
            Map<String, String> raw = input.marks() == null ? Map.of() : input.marks();
            Map<String, Integer> marks = StudentService.parseValidMarks(raw, ws.settings().getSubjects());
            return ApiMapper.result(ws.marksheets().previewMarks(marks));
        });
    }
}
