package com.gradeflow.export;

import com.gradeflow.model.Marksheet;

import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.print.PageFormat;
import java.awt.print.Paper;
import java.awt.print.Printable;
import java.util.List;

/**
 * Adapts marksheets to Java's printing API ({@link Printable}): one marksheet
 * per printed page, drawn by the same {@link MarksheetLayout} as the preview
 * and the PDF. The page is scaled to fit the printer's printable area.
 */
public final class MarksheetPrintable implements Printable {

    private final List<Marksheet> marksheets;
    private final MarksheetLayout layout = new MarksheetLayout();

    public MarksheetPrintable(List<Marksheet> marksheets) {
        this.marksheets = List.copyOf(marksheets);
    }

    public int getPageCount() {
        return marksheets.size();
    }

    /** An A4 portrait page format with small margins; the printer may still adjust it. */
    public static PageFormat a4PageFormat(PageFormat base) {
        PageFormat format = (PageFormat) base.clone();
        Paper paper = new Paper();
        double margin = 18;
        paper.setSize(MarksheetLayout.PAGE_WIDTH, MarksheetLayout.PAGE_HEIGHT);
        paper.setImageableArea(margin, margin,
                MarksheetLayout.PAGE_WIDTH - 2 * margin, MarksheetLayout.PAGE_HEIGHT - 2 * margin);
        format.setPaper(paper);
        format.setOrientation(PageFormat.PORTRAIT);
        return format;
    }

    @Override
    public int print(Graphics graphics, PageFormat format, int pageIndex) {
        if (pageIndex < 0 || pageIndex >= marksheets.size()) {
            return NO_SUCH_PAGE;
        }
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.translate(format.getImageableX(), format.getImageableY());
            double scale = Math.min(format.getImageableWidth() / MarksheetLayout.PAGE_WIDTH,
                    format.getImageableHeight() / MarksheetLayout.PAGE_HEIGHT);
            g.scale(scale, scale);
            layout.render(marksheets.get(pageIndex), new Graphics2DCanvas(g));
        } finally {
            g.dispose();
        }
        return PAGE_EXISTS;
    }
}
