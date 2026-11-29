package com.gradeflow.export;

import com.gradeflow.exception.ExportException;
import com.gradeflow.model.Marksheet;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Calendar;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Writes marksheets to a PDF with Apache PDFBox: one A4 page per student.
 *
 * <p>Pages are drawn by the shared {@link MarksheetLayout}, from the same
 * {@link Marksheet} objects the preview shows, so the PDF can never disagree
 * with the screen. The file is written to a temporary file first and then
 * moved into place, so a failed export never leaves a half-written PDF.</p>
 */
public class PdfExportService implements Exporter<List<Marksheet>> {

    private static final Logger LOG = Logger.getLogger(PdfExportService.class.getName());

    private final MarksheetLayout layout = new MarksheetLayout();
    private final boolean embedSystemFonts;

    /** Embeds an installed Unicode font when one is available. */
    public PdfExportService() {
        this(true);
    }

    /**
     * @param embedSystemFonts false forces the built-in Helvetica fonts (used in tests)
     */
    public PdfExportService(boolean embedSystemFonts) {
        this.embedSystemFonts = embedSystemFonts;
    }

    @Override
    public String getFormatDescription() {
        return "PDF document";
    }

    @Override
    public String getFileExtension() {
        return "pdf";
    }

    @Override
    public void export(List<Marksheet> marksheets, Path destination) throws ExportException {
        if (marksheets == null || marksheets.isEmpty()) {
            throw new ExportException("There are no marksheets to export.");
        }
        Path folder = destination.toAbsolutePath().getParent();
        Path temp = null;
        try (PDDocument document = new PDDocument()) {
            PdfFonts fonts = embedSystemFonts ? PdfFonts.loadPreferred(document) : PdfFonts.standard();
            for (Marksheet marksheet : marksheets) {
                PDPage page = new PDPage(PDRectangle.A4);
                document.addPage(page);
                try (PDPageContentStream stream = new PDPageContentStream(document, page)) {
                    layout.render(marksheet, new PdfCanvas(stream, fonts, page.getMediaBox().getHeight()));
                }
            }
            describe(document, marksheets);
            Files.createDirectories(folder);
            temp = Files.createTempFile(folder, ".gradeflow-", ".pdf.tmp");
            document.save(temp.toFile());
            Files.move(temp, destination, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException | UncheckedIOException e) {
            LOG.log(Level.SEVERE, "PDF export failed for " + destination, e);
            throw new ExportException("The PDF could not be saved to:\n" + destination
                    + "\nIf the file is open in a PDF viewer, close it and try again.", e);
        } finally {
            if (temp != null) {
                try {
                    Files.deleteIfExists(temp);
                } catch (IOException ignored) {
                    // leftover temporary file is harmless
                }
            }
        }
    }

    private static void describe(PDDocument document, List<Marksheet> marksheets) {
        Marksheet first = marksheets.get(0);
        PDDocumentInformation info = document.getDocumentInformation();
        info.setTitle(marksheets.size() == 1
                ? "Semester Grade Report - " + first.getStudent().getName()
                : "Semester Grade Reports - " + first.getClassName() + " " + first.getAcademicYear());
        info.setAuthor(first.getInstitutionName());
        info.setSubject("Student marksheet");
        info.setCreator("GradeFlow");
        info.setCreationDate(Calendar.getInstance());
    }
}
