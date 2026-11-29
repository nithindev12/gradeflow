package com.gradeflow.ui.panels;

import com.gradeflow.config.GradingPolicy;
import com.gradeflow.model.AcademicResult;
import com.gradeflow.model.Student;
import com.gradeflow.model.StudentResult;
import com.gradeflow.model.SubjectResult;
import com.gradeflow.ui.components.AppButton;
import com.gradeflow.ui.components.BadgeLabel;
import com.gradeflow.ui.components.Card;
import com.gradeflow.ui.components.EmptyStatePanel;
import com.gradeflow.ui.components.IconType;
import com.gradeflow.ui.components.ResultBadgeRenderer;
import com.gradeflow.ui.components.ScrollablePanel;
import com.gradeflow.ui.components.UiFactory;
import com.gradeflow.ui.theme.Theme;
import com.gradeflow.util.Formatters;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSeparator;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.util.function.IntConsumer;

/**
 * Side panel of the student directory showing the selected student's grades,
 * SGPA, result and actions. Subjects without marks are shown as Pending.
 */
class StudentDetailsPanel extends Card {

    private static final long serialVersionUID = 1L;
    static final int WIDTH = 310;

    private final CardLayout cards = new CardLayout();
    private final JPanel deck = new JPanel(cards);
    private final JPanel details = new ScrollablePanel(new GridBagLayout());
    private final transient IntConsumer onView;
    private final transient IntConsumer onEdit;
    private final transient IntConsumer onDelete;
    private int rollNumber = -1;

    StudentDetailsPanel(IntConsumer onView, IntConsumer onEdit, IntConsumer onDelete) {
        super(new BorderLayout());
        this.onView = onView;
        this.onEdit = onEdit;
        this.onDelete = onDelete;
        setPreferredSize(new Dimension(WIDTH, 400));
        setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));
        deck.setOpaque(false);
        details.setOpaque(false);
        deck.add(new EmptyStatePanel(IconType.USER, "No student selected",
                "Select a student in the table to see their marks, result and actions."), "none");
        JScrollPane scroll = new JScrollPane(details);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getVerticalScrollBar().setUnitIncrement(16);
        deck.add(scroll, "details");
        add(deck, BorderLayout.CENTER);
        clear();
    }

    int getRollNumber() {
        return rollNumber;
    }

    void clear() {
        rollNumber = -1;
        cards.show(deck, "none");
    }

    void show(StudentResult studentResult, GradingPolicy policy) {
        Student student = studentResult.getStudent();
        AcademicResult result = studentResult.getResult();
        rollNumber = student.getRollNumber();
        details.removeAll();
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = 0;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.anchor = GridBagConstraints.NORTHWEST;

        JLabel name = UiFactory.label(student.getName(), Theme.font(17f, Font.BOLD), Theme.TEXT);
        name.setToolTipText(student.getName());
        add(details, name, c, 2);
        add(details, UiFactory.muted("Roll " + student.getRollNumber() + "  \u00B7  Born "
                + Formatters.displayDate(student.getDateOfBirth())), c, 12);
        if (student.hasRemarks()) {
            JLabel remarks = UiFactory.label(html(student.getRemarks()), Theme.small(), Theme.TEXT_MUTED);
            remarks.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 3, 0, 0, Theme.BORDER),
                    BorderFactory.createEmptyBorder(2, 10, 2, 0)));
            add(details, remarks, c, 14);
        }

        add(details, UiFactory.fieldLabel("SUBJECT GRADES  (" + result.getCompletionDisplay() + " COMPLETED)"), c, 4);
        for (SubjectResult row : result.getSubjectResults()) {
            JPanel line = new JPanel(new BorderLayout(8, 0));
            line.setOpaque(false);
            line.setBorder(BorderFactory.createEmptyBorder(4, 0, 4, 0));
            JLabel subjectName = UiFactory.label(UiFactory.wrapHtml(row.getSubject().getName(), WIDTH - 190),
                    Theme.small(), Theme.TEXT);
            line.add(UiFactory.stack(subjectName,
                    UiFactory.caption(Formatters.plural(row.getCredits(), "credit", "credits"))), BorderLayout.CENTER);
            JLabel marks = UiFactory.label(row.isEntered()
                            ? row.getMarksDisplay() + " / " + row.getSubject().getMaxMarks() : AcademicResult.PENDING,
                    Theme.font(12.5f, Font.BOLD), !row.isEntered() ? Theme.WARNING : row.isFailed() ? Theme.DANGER : Theme.TEXT);
            BadgeLabel grade = row.getGrade()
                    .map(label -> new BadgeLabel(label + " \u00B7 " + row.getGradePoint(), Theme.gradeColor(label, policy),
                            Theme.gradeSoftColor(label, policy)))
                    .orElseGet(() -> new BadgeLabel(SubjectResult.PENDING_LABEL, Theme.WARNING, Theme.WARNING_SOFT));
            grade.setToolTipText(row.isEntered() ? "Grade " + row.getGradeDisplay() + ", " + row.getGradePoint()
                    + " grade points" : "Marks not entered yet");
            JPanel right = UiFactory.row(java.awt.FlowLayout.RIGHT, marks, grade);
            JPanel rightHolder = new JPanel(new BorderLayout());
            rightHolder.setOpaque(false);
            rightHolder.add(right, BorderLayout.NORTH);
            line.add(rightHolder, BorderLayout.EAST);
            line.setToolTipText(row.getSubject().getName() + ": " + row.getCredits() + " credits, maximum "
                    + row.getSubject().getMaxMarks() + " marks");
            add(details, line, c, 0);
        }
        add(details, new JSeparator(), c, 12);
        c.insets = new Insets(0, 0, 0, 0);

        JPanel summary = new JPanel(new GridLayout(3, 2, 10, 10));
        summary.setOpaque(false);
        boolean complete = result.isComplete();
        summary.add(figure("TOTAL MARKS", complete ? result.getTotalMarks() + " / " + result.getMaxTotalMarks()
                : AcademicResult.PENDING));
        summary.add(figure("PERCENTAGE", result.getPercentageDisplay()));
        summary.add(figure("TOTAL CREDITS", String.valueOf(result.getTotalCredits())));
        summary.add(figure("WEIGHTED GP", complete ? String.valueOf(result.getWeightedGradePoints())
                : AcademicResult.PENDING));
        summary.add(figure("SGPA", result.getSgpaDisplay()));
        summary.add(figure("COMPLETED", result.getCompletionDisplay()));
        add(details, summary, c, 14);

        add(details, UiFactory.fieldLabel("OVERALL RESULT"), c, 0);
        BadgeLabel status = new BadgeLabel();
        ResultBadgeRenderer.apply(status, result.getStatus());
        add(details, status, c, 4);
        add(details, UiFactory.label(html(result.describeOutcome()), Theme.caption(),
                switch (result.getStatus()) {
                    case PASS -> Theme.SUCCESS;
                    case FAIL -> Theme.DANGER;
                    case INCOMPLETE -> Theme.WARNING;
                }), c, 18);

        AppButton view = AppButton.primary("View Marksheet", IconType.MARKSHEET);
        view.addActionListener(e -> onView.accept(rollNumber));
        AppButton edit = AppButton.secondary("Edit", IconType.EDIT);
        edit.addActionListener(e -> onEdit.accept(rollNumber));
        AppButton delete = AppButton.danger("Delete", IconType.DELETE);
        delete.addActionListener(e -> onDelete.accept(rollNumber));
        add(details, view, c, 8);
        JPanel pair = new JPanel(new GridLayout(1, 2, 8, 0));
        pair.setOpaque(false);
        pair.add(edit);
        pair.add(delete);
        add(details, pair, c, 0);

        c.weighty = 1;
        JPanel filler = new JPanel();
        filler.setOpaque(false);
        details.add(filler, c);

        cards.show(deck, "details");
        details.revalidate();
        details.repaint();
    }

    private static void add(JPanel panel, JComponent component, GridBagConstraints c, int bottomGap) {
        c.insets = new Insets(0, 0, bottomGap, 0);
        panel.add(component, c);
        c.gridy++;
    }

    private static JComponent figure(String label, String value) {
        boolean pending = AcademicResult.PENDING.equals(value);
        return UiFactory.stack(UiFactory.fieldLabel(label), UiFactory.label(value,
                Theme.font(pending ? 13f : 15f, Font.BOLD), pending ? Theme.WARNING : Theme.TEXT));
    }

    private static String html(String text) {
        return UiFactory.wrapHtml(text, WIDTH - 80);
    }
}
