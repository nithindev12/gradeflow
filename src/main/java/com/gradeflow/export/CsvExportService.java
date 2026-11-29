package com.gradeflow.export;

import com.gradeflow.exception.ExportException;
import com.gradeflow.model.AcademicResult;
import com.gradeflow.model.ResultsReport;
import com.gradeflow.model.Student;
import com.gradeflow.model.StudentResult;
import com.gradeflow.model.Subject;
import com.gradeflow.model.SubjectResult;
import com.gradeflow.util.Formatters;

import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Exports every student and their calculated results as CSV (RFC 4180).
 *
 * <ul>
 *   <li>UTF-8 with a byte-order mark, so Excel shows names in any script correctly.</li>
 *   <li>Fields containing commas, quotes or line breaks are quoted, and quotes are doubled.</li>
 *   <li>Text that starts with {@code = + - @} is prefixed with an apostrophe so a
 *       spreadsheet will not run it as a formula ("CSV injection").</li>
 *   <li>Lines end with CRLF, as the CSV standard specifies.</li>
 * </ul>
 */
public class CsvExportService implements Exporter<ResultsReport> {

    private static final String BOM = "\uFEFF";
    private static final String LINE_END = "\r\n";

    @Override
    public String getFormatDescription() {
        return "CSV spreadsheet";
    }

    @Override
    public String getFileExtension() {
        return "csv";
    }

    @Override
    public void export(ResultsReport report, Path destination) throws ExportException {
        Path folder = destination.toAbsolutePath().getParent();
        Path temp = null;
        try {
            Files.createDirectories(folder);
            temp = Files.createTempFile(folder, ".gradeflow-", ".csv.tmp");
            try (Writer writer = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
                writer.write(toCsv(report));
            }
            Files.move(temp, destination, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new ExportException("The CSV file could not be saved to:\n" + destination
                    + "\nIf it is open in a spreadsheet program, close it and try again.", e);
        } finally {
            deleteQuietly(temp);
        }
    }

    /**
     * Builds the complete CSV text (including the byte-order mark). Values come from
     * the same calculated results the marksheet uses. A subject without marks is left
     * blank (never zero), and totals, percentage and SGPA read "Pending" until every
     * subject has marks.
     */
    public String toCsv(ResultsReport report) {
        StringBuilder csv = new StringBuilder(BOM);
        List<String> header = new ArrayList<>(List.of("Roll Number", "Name", "Date of Birth"));
        for (Subject subject : report.getSubjects()) {
            String name = protectText(subject.getName());
            header.add(name + " Marks (/" + subject.getMaxMarks() + ")");
            header.add(name + " Grade");
            header.add(name + " Grade Point (" + subject.getCredits() + " cr)");
        }
        header.addAll(List.of("Subjects Completed", "Total Marks", "Maximum Total", "Percentage", "Total Credits",
                "Weighted Grade Points", "SGPA", "Result", "Failed Subjects", "Pending Subjects", "Remarks"));
        appendRow(csv, header);

        for (StudentResult studentResult : report.getResults()) {
            Student student = studentResult.getStudent();
            AcademicResult result = studentResult.getResult();
            boolean complete = result.isComplete();
            List<String> row = new ArrayList<>();
            row.add(String.valueOf(student.getRollNumber()));
            row.add(protectText(student.getName()));
            row.add(student.getDateOfBirth().toString());
            for (Subject subject : report.getSubjects()) {
                Optional<SubjectResult> subjectResult = result.getSubjectResults().stream()
                        .filter(r -> r.getSubject().getId().equals(subject.getId()))
                        .findFirst()
                        .filter(SubjectResult::isEntered);
                row.add(subjectResult.map(r -> String.valueOf(r.getMarksOrZero())).orElse(""));
                row.add(protectText(subjectResult.flatMap(SubjectResult::getGrade).orElse("")));
                row.add(subjectResult.map(r -> String.valueOf(r.getGradePoint())).orElse(""));
            }
            row.add(result.getCompletedSubjectCount() + " of " + result.getSubjectCount());
            row.add(complete ? String.valueOf(result.getTotalMarks()) : AcademicResult.PENDING);
            row.add(String.valueOf(result.getMaxTotalMarks()));
            row.add(result.getPercentage().isPresent()
                    ? Formatters.twoDecimals(result.getPercentage().getAsDouble()) : AcademicResult.PENDING);
            row.add(String.valueOf(result.getTotalCredits()));
            row.add(complete ? String.valueOf(result.getWeightedGradePoints()) : AcademicResult.PENDING);
            row.add(result.getSgpaDisplay());
            row.add(result.getStatus().name());
            row.add(protectText(result.getFailedSubjects().stream().map(Subject::getName)
                    .collect(Collectors.joining("; "))));
            row.add(protectText(result.getPendingSubjects().stream().map(Subject::getName)
                    .collect(Collectors.joining("; "))));
            row.add(protectText(student.getRemarks()));
            appendRow(csv, row);
        }
        return csv.toString();
    }

    /** Quotes a field if it contains a comma, quote, CR or LF (or edge spaces); doubles inner quotes. */
    public static String escape(String field) {
        if (field == null) {
            return "";
        }
        boolean needsQuotes = field.contains(",") || field.contains("\"") || field.contains("\n")
                || field.contains("\r") || (!field.isEmpty()
                && (Character.isWhitespace(field.charAt(0)) || Character.isWhitespace(field.charAt(field.length() - 1))));
        if (!needsQuotes) {
            return field;
        }
        return "\"" + field.replace("\"", "\"\"") + "\"";
    }

    /** Stops spreadsheet programs from treating user text as a formula. */
    static String protectText(String text) {
        if (text != null && !text.isEmpty() && "=+-@".indexOf(text.charAt(0)) >= 0) {
            return "'" + text;
        }
        return text;
    }

    private static void appendRow(StringBuilder csv, List<String> fields) {
        csv.append(fields.stream().map(CsvExportService::escape).collect(Collectors.joining(","))).append(LINE_END);
    }

    private static void deleteQuietly(Path path) {
        if (path != null) {
            try {
                Files.deleteIfExists(path);
            } catch (IOException ignored) {
                // a leftover temp file is harmless
            }
        }
    }
}
