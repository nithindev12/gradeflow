package com.gradeflow.export;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Chooses the fonts used in exported PDFs.
 *
 * <p>If a common Unicode TrueType font is installed (Arial on Windows/macOS,
 * DejaVu Sans or Liberation Sans on Linux) it is embedded, so names written in
 * any script print correctly. Otherwise the built-in PDF Helvetica fonts are
 * used; characters they cannot represent are replaced by {@code ?} rather than
 * making the export fail.</p>
 */
final class PdfFonts {

    private static final Logger LOG = Logger.getLogger(PdfFonts.class.getName());

    private final PDFont regular;
    private final PDFont bold;
    private final boolean embedded;

    private PdfFonts(PDFont regular, PDFont bold, boolean embedded) {
        this.regular = regular;
        this.bold = bold;
        this.embedded = embedded;
    }

    PDFont regular() {
        return regular;
    }

    PDFont bold() {
        return bold;
    }

    boolean isEmbedded() {
        return embedded;
    }

    /** Built-in Helvetica / Helvetica-Bold; always available, Latin-1 characters only. */
    static PdfFonts standard() {
        return new PdfFonts(new PDType1Font(Standard14Fonts.FontName.HELVETICA),
                new PDType1Font(Standard14Fonts.FontName.HELVETICA_BOLD), false);
    }

    /** The first installed Unicode font pair, falling back to {@link #standard()}. */
    static PdfFonts loadPreferred(PDDocument document) {
        for (Path[] pair : candidatePairs()) {
            if (Files.isReadable(pair[0]) && Files.isReadable(pair[1])) {
                try {
                    return new PdfFonts(PDType0Font.load(document, pair[0].toFile()),
                            PDType0Font.load(document, pair[1].toFile()), true);
                } catch (IOException | RuntimeException e) {
                    LOG.log(Level.WARNING, "Could not load font " + pair[0] + "; trying the next one", e);
                }
            }
        }
        return standard();
    }

    private static List<Path[]> candidatePairs() {
        List<Path[]> pairs = new ArrayList<>();
        String windows = System.getenv("WINDIR") != null ? System.getenv("WINDIR") : "C:\\Windows";
        pairs.add(pair(Paths.get(windows, "Fonts", "arial.ttf"), Paths.get(windows, "Fonts", "arialbd.ttf")));
        pairs.add(pair(Paths.get(windows, "Fonts", "segoeui.ttf"), Paths.get(windows, "Fonts", "segoeuib.ttf")));
        pairs.add(pair(Paths.get("/System/Library/Fonts/Supplemental/Arial.ttf"),
                Paths.get("/System/Library/Fonts/Supplemental/Arial Bold.ttf")));
        pairs.add(pair(Paths.get("/Library/Fonts/Arial.ttf"), Paths.get("/Library/Fonts/Arial Bold.ttf")));
        for (String folder : new String[]{"/usr/share/fonts/truetype/dejavu", "/usr/share/fonts/TTF",
                "/usr/share/fonts/dejavu", "/usr/share/fonts/dejavu-sans-fonts"}) {
            pairs.add(pair(Paths.get(folder, "DejaVuSans.ttf"), Paths.get(folder, "DejaVuSans-Bold.ttf")));
        }
        pairs.add(pair(Paths.get("/usr/share/fonts/truetype/liberation/LiberationSans-Regular.ttf"),
                Paths.get("/usr/share/fonts/truetype/liberation/LiberationSans-Bold.ttf")));
        return pairs;
    }

    private static Path[] pair(Path regular, Path bold) {
        return new Path[]{regular, bold};
    }
}
