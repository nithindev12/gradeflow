package com.gradeflow.server.api;

import com.gradeflow.config.AppSettings;
import com.gradeflow.exception.GradeFlowException;
import com.gradeflow.exception.ValidationException;
import com.gradeflow.model.ActivityType;
import com.gradeflow.model.Student;
import com.gradeflow.repository.JsonSettingsRepository;
import com.gradeflow.server.api.ApiModels.ImportResultDto;
import com.gradeflow.server.api.ApiModels.MessageDto;
import com.gradeflow.server.persistence.StudentsJson;
import com.gradeflow.server.workspace.WorkspaceService;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Whole-dataset operations: sample data, delete all, and moving data between the
 * desktop app and the web app (import / download in the desktop file format).
 */
@RestController
@RequestMapping("/api/data")
public class DataController {

    private final WorkspaceService workspaces;
    private final CurrentUser user;

    public DataController(WorkspaceService workspaces, CurrentUser user) {
        this.workspaces = workspaces;
        this.user = user;
    }

    /** Loads the demonstration class. Existing records are backed up first when {@code replace} is true. */
    @PostMapping("/sample")
    public MessageDto loadSample(@RequestParam(name = "replace", defaultValue = "false") boolean replace)
            throws GradeFlowException {
        return workspaces.write(user.id(), ws -> {
            List<Student> loaded = ws.sampleData().loadSampleData(replace);
            return new MessageDto("Loaded " + loaded.size() + " sample students.");
        });
    }

    @DeleteMapping("/students")
    public MessageDto deleteAll() throws GradeFlowException {
        return workspaces.write(user.id(), ws -> {
            int removed = ws.students().deleteAllStudents();
            return new MessageDto(removed == 0 ? "There were no records to delete."
                    : "Deleted " + removed + " student records. An online backup was saved first.");
        });
    }

    /**
     * Imports the desktop app's files. Either file may be sent on its own. Current
     * records are backed up first and then replaced; roll numbers are kept.
     */
    @PostMapping(path = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ImportResultDto importDesktop(@RequestParam(name = "students", required = false) MultipartFile studentsFile,
                                         @RequestParam(name = "settings", required = false) MultipartFile settingsFile)
            throws GradeFlowException {
        boolean hasStudents = studentsFile != null && !studentsFile.isEmpty();
        boolean hasSettings = settingsFile != null && !settingsFile.isEmpty();
        if (!hasStudents && !hasSettings) {
            throw new ValidationException("files", "Choose students.json, settings.json, or both.");
        }
        DesktopImporter.ImportedStudents imported = hasStudents
                ? DesktopImporter.readStudents(bytes(studentsFile)) : null;
        AppSettings settings = hasSettings ? DesktopImporter.readSettings(bytes(settingsFile)) : null;

        return workspaces.write(user.id(), ws -> {
            if (imported != null) {
                ws.studentRepository().createBackup("before-import");
                ws.studentRepository().replaceAllKeepingRollNumbers(imported.students(), imported.nextRollNumber());
            }
            if (settings != null) {
                ws.settings().updateSettings(settings); // also checks the marks fit the imported subjects
            } else {
                ws.settings().checkCompatibleWithRecords(ws.settings().getSettings());
            }
            String message = describeImport(imported, settings != null);
            ws.activityLog().record(ActivityType.DATA_RESET, message);
            return new ImportResultDto(message, imported == null ? 0 : imported.students().size(), settings != null,
                    ws.students().peekNextRollNumber());
        });
    }

    /** All students in the desktop app's students.json format (open it in the desktop app's data folder). */
    @GetMapping("/export/students.json")
    public ResponseEntity<byte[]> exportStudents() throws GradeFlowException {
        return workspaces.read(user.id(), ws -> MarksheetController.download(
                StudentsJson.write(ws.students().getAllStudents(), ws.students().peekNextRollNumber())
                        .getBytes(StandardCharsets.UTF_8),
                MediaType.APPLICATION_JSON, "students.json"));
    }

    @GetMapping("/export/settings.json")
    public ResponseEntity<byte[]> exportSettings() throws GradeFlowException {
        return workspaces.read(user.id(), ws -> MarksheetController.download(
                JsonSettingsRepository.toJson(ws.settings().getSettings()).getBytes(StandardCharsets.UTF_8),
                MediaType.APPLICATION_JSON, "settings.json"));
    }

    private static String describeImport(DesktopImporter.ImportedStudents imported, boolean settings) {
        if (imported == null) {
            return "Imported settings from the desktop app";
        }
        return "Imported " + imported.students().size() + (imported.students().size() == 1 ? " student" : " students")
                + (settings ? " and settings" : "") + " from the desktop app (previous records backed up)";
    }

    private static byte[] bytes(MultipartFile file) throws ValidationException {
        try {
            return file.getBytes();
        } catch (IOException e) {
            throw new ValidationException("files", "The uploaded file could not be read.");
        }
    }
}
