package com.gradeflow.server.api;

import com.gradeflow.exception.ExportException;
import com.gradeflow.exception.GradeFlowException;
import com.gradeflow.model.ActivityType;
import com.gradeflow.model.Marksheet;
import com.gradeflow.model.ResultsReport;
import com.gradeflow.server.api.ApiModels.MarksheetDto;
import com.gradeflow.server.workspace.WorkspaceService;
import com.gradeflow.export.CsvExportService;
import com.gradeflow.export.PdfExportService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/**
 * Marksheet preview data, PDF marksheets (drawn by the desktop app's
 * {@code MarksheetLayout}, so they look identical) and the CSV results report.
 */
@RestController
@RequestMapping("/api")
public class MarksheetController {

    private static final MediaType PDF = MediaType.APPLICATION_PDF;
    private static final MediaType CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final WorkspaceService workspaces;
    private final CurrentUser user;

    public MarksheetController(WorkspaceService workspaces, CurrentUser user) {
        this.workspaces = workspaces;
        this.user = user;
    }

    @GetMapping("/marksheets/{rollNumber}")
    public MarksheetDto marksheet(@PathVariable int rollNumber) throws GradeFlowException {
        return workspaces.read(user.id(), ws -> ApiMapper.marksheet(ws.marksheets().createMarksheet(rollNumber)));
    }

    @GetMapping("/marksheets/{rollNumber}/pdf")
    public ResponseEntity<byte[]> marksheetPdf(@PathVariable int rollNumber) throws GradeFlowException {
        return workspaces.write(user.id(), ws -> {
            Marksheet marksheet = ws.marksheets().createMarksheet(rollNumber);
            byte[] pdf = renderPdf(List.of(marksheet));
            ws.activityLog().record(ActivityType.EXPORTED, "Exported the marksheet of "
                    + marksheet.getStudent().getName() + " (Roll " + rollNumber + ") as PDF");
            return download(pdf, PDF, "marksheet-roll-" + rollNumber + "-" + slug(marksheet.getStudent().getName())
                    + ".pdf");
        });
    }

    @GetMapping("/marksheets/pdf")
    public ResponseEntity<byte[]> allMarksheetsPdf() throws GradeFlowException {
        return workspaces.write(user.id(), ws -> {
            List<Marksheet> marksheets = ws.marksheets().createAllMarksheets();
            byte[] pdf = renderPdf(marksheets);
            ws.activityLog().record(ActivityType.EXPORTED, "Exported " + marksheets.size() + " marksheets as PDF");
            return download(pdf, PDF, "marksheets-" + slug(ws.settings().getSettings().getClassName()) + ".pdf");
        });
    }

    @GetMapping("/export/results.csv")
    public ResponseEntity<byte[]> resultsCsv() throws GradeFlowException {
        return workspaces.write(user.id(), ws -> {
            ResultsReport report = ws.marksheets().createResultsReport();
            if (report.getResults().isEmpty()) {
                throw new ExportException("There are no students to export.");
            }
            String csv = new CsvExportService().toCsv(report);
            ws.activityLog().record(ActivityType.EXPORTED, "Exported results of " + report.getResults().size()
                    + " students as CSV");
            // A byte-order mark lets Excel open the file with the right character set.
            byte[] bytes = ("﻿" + csv).getBytes(StandardCharsets.UTF_8);
            return download(bytes, CSV, "results-" + slug(report.getClassName()) + ".csv");
        });
    }

    private static byte[] renderPdf(List<Marksheet> marksheets) throws ExportException {
        Path folder = null;
        try {
            folder = Files.createTempDirectory("gradeflow-pdf");
            Path file = folder.resolve("marksheets.pdf");
            new PdfExportService().export(marksheets, file);
            return Files.readAllBytes(file);
        } catch (IOException e) {
            throw new ExportException("The PDF could not be created.", e);
        } finally {
            deleteQuietly(folder);
        }
    }

    static ResponseEntity<byte[]> download(byte[] body, MediaType type, String fileName) {
        return ResponseEntity.ok()
                .contentType(type)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(fileName, StandardCharsets.UTF_8).build().toString())
                .body(body);
    }

    static String slug(String text) {
        String slug = text == null ? "" : text.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-")
                .replaceAll("(^-|-$)", "");
        return slug.isEmpty() ? "gradeflow" : slug;
    }

    private static void deleteQuietly(Path folder) {
        if (folder == null) {
            return;
        }
        try (var files = Files.walk(folder)) {
            files.sorted((a, b) -> b.getNameCount() - a.getNameCount()).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (IOException ignored) {
                    // temporary file; the OS cleans it up eventually
                }
            });
        } catch (IOException ignored) {
            // nothing else to do
        }
    }
}
