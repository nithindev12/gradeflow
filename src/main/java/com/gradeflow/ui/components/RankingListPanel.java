package com.gradeflow.ui.components;

import com.gradeflow.model.StudentResult;
import com.gradeflow.service.RankedResult;
import com.gradeflow.ui.theme.Theme;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.util.List;

/**
 * Ranked list of students by SGPA (rank, name, roll number, percentage, SGPA, result).
 * Ties on the exact SGPA share a rank (standard competition ranking: 1, 2, 2, 4).
 */
public class RankingListPanel extends JPanel {

    private static final long serialVersionUID = 1L;

    private final String emptyText;

    public RankingListPanel(String emptyText) {
        this.emptyText = emptyText;
        setOpaque(false);
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setEntries(List.of());
    }

    public void setEntries(List<RankedResult> entries) {
        removeAll();
        if (entries.isEmpty()) {
            JLabel empty = UiFactory.muted(emptyText);
            empty.setBorder(BorderFactory.createEmptyBorder(18, 0, 18, 0));
            add(empty);
        }
        for (int i = 0; i < entries.size(); i++) {
            RankedResult entry = entries.get(i);
            boolean tied = entries.stream().filter(e -> e.rank() == entry.rank()).count() > 1;
            add(row(entry, tied, i < entries.size() - 1));
        }
        revalidate();
        repaint();
    }

    private JComponent row(RankedResult entry, boolean tied, boolean divider) {
        StudentResult result = entry.result();
        JPanel row = new JPanel(new BorderLayout(12, 0));
        row.setOpaque(false);
        row.setBorder(BorderFactory.createCompoundBorder(
                divider ? BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER) : BorderFactory.createEmptyBorder(),
                BorderFactory.createEmptyBorder(9, 0, 9, 0)));
        row.setAlignmentX(LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 58));

        row.add(new RankCircle(entry.rank()), BorderLayout.WEST);

        JLabel name = UiFactory.label(result.getName(), Theme.font(13.5f, Font.BOLD), Theme.TEXT);
        String detail = "Roll " + result.getRollNumber() + "  \u00B7  " + result.getResult().getPercentageDisplay()
                + (tied ? "  \u00B7  tied" : "");
        row.add(UiFactory.stack(name, UiFactory.caption(detail)), BorderLayout.CENTER);

        String sgpaText = result.getResult().getSgpaDisplay();
        JLabel sgpa = UiFactory.label(sgpaText, Theme.font(14f, Font.BOLD), Theme.TEXT);
        sgpa.setToolTipText("SGPA");
        JLabel sgpaCaption = UiFactory.caption("SGPA");
        row.add(UiFactory.row(java.awt.FlowLayout.RIGHT, sgpaCaption, sgpa, ResultBadgeRenderer.badge(result.getStatus())),
                BorderLayout.EAST);
        row.getAccessibleContext().setAccessibleName("Rank " + entry.rank() + ", " + result.getName()
                + ", SGPA " + sgpaText + ", result " + result.getStatus().name() + (tied ? ", tied" : ""));
        return row;
    }

    /** Small circle with the rank number; rank 1 is filled with the accent colour. */
    private static final class RankCircle extends PaintedComponent {
        private static final long serialVersionUID = 1L;
        private final int rank;

        RankCircle(int rank) {
            this.rank = rank;
            setPreferredSize(new Dimension(30, 30));
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int size = 28;
            int y = (getHeight() - size) / 2;
            g.setColor(rank == 1 ? Theme.PRIMARY : Theme.PRIMARY_SOFT);
            g.fill(new Ellipse2D.Float(0, y, size, size));
            g.setFont(Theme.font(12.5f, Font.BOLD));
            g.setColor(rank == 1 ? Color.WHITE : Theme.PRIMARY);
            FontMetrics metrics = g.getFontMetrics();
            String text = String.valueOf(rank);
            g.drawString(text, (size - metrics.stringWidth(text)) / 2f, y + (size + metrics.getAscent() - metrics.getDescent()) / 2f);
            g.dispose();
        }
    }
}
