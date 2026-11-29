package com.gradeflow.server.api;

import com.gradeflow.config.AppSettings;
import com.gradeflow.exception.GradeFlowException;
import com.gradeflow.server.api.ApiModels.SettingsDto;
import com.gradeflow.server.api.ApiModels.SettingsImpactDto;
import com.gradeflow.server.api.ApiModels.SettingsInputDto;
import com.gradeflow.server.workspace.WorkspaceService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Institution, subjects with credits, and the grading scale. Changing them never edits student records. */
@RestController
@RequestMapping("/api/settings")
public class SettingsController {

    private final WorkspaceService workspaces;
    private final CurrentUser user;

    public SettingsController(WorkspaceService workspaces, CurrentUser user) {
        this.workspaces = workspaces;
        this.user = user;
    }

    @GetMapping
    public SettingsDto get() throws GradeFlowException {
        return workspaces.read(user.id(), ws -> ApiMapper.settings(ws.settings().getSettings()));
    }

    /** Validates the form and explains what saving it would change for existing records. */
    @PostMapping("/impact")
    public SettingsImpactDto impact(@RequestBody SettingsInputDto input) throws GradeFlowException {
        return workspaces.read(user.id(), ws -> {
            AppSettings updated = ws.settingsValidator().validate(ApiMapper.settingsInput(input));
            ws.settings().checkCompatibleWithRecords(updated);
            return new SettingsImpactDto(ws.settings().describeImpact(updated));
        });
    }

    @PutMapping
    public SettingsDto save(@RequestBody SettingsInputDto input) throws GradeFlowException {
        return workspaces.write(user.id(), ws -> {
            AppSettings updated = ws.settingsValidator().validate(ApiMapper.settingsInput(input));
            ws.settings().updateSettings(updated);
            return ApiMapper.settings(updated);
        });
    }

    @PostMapping("/restore-defaults")
    public SettingsDto restoreDefaults() throws GradeFlowException {
        return workspaces.write(user.id(), ws -> {
            ws.settings().updateSettings(AppSettings.defaults());
            return ApiMapper.settings(ws.settings().getSettings());
        });
    }
}
