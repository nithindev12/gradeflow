package com.gradeflow.ui.panels;

import com.gradeflow.config.AppSettings;
import com.gradeflow.model.Sgpa;
import com.gradeflow.model.SubjectResult;
import com.gradeflow.AppContext;
import com.gradeflow.config.GradingPolicy;
import com.gradeflow.exception.DataAccessException;
import com.gradeflow.exception.StudentNotFoundException;
import com.gradeflow.exception.ValidationException;
import com.gradeflow.model.AcademicResult;
import com.gradeflow.model.Student;
import com.gradeflow.model.Subject;
import com.gradeflow.service.StudentInput;
import com.gradeflow.service.StudentService;
import com.gradeflow.service.StudentValidator;
import com.gradeflow.service.StudentValidator.MarkCheck;
import com.gradeflow.ui.AppPage;
import com.gradeflow.ui.Navigator;
import com.gradeflow.ui.PageId;
import com.gradeflow.ui.components.AppButton;
import com.gradeflow.ui.components.BadgeLabel;
import com.gradeflow.ui.components.Card;
import com.gradeflow.ui.components.IconType;
import com.gradeflow.ui.components.ResultBadgeRenderer;
import com.gradeflow.ui.components.UiFactory;
import com.gradeflow.ui.components.VectorIcon;
import com.gradeflow.ui.dialogs.Dialogs;
import com.gradeflow.ui.theme.Theme;
import com.gradeflow.util.Formatters;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.JTextComponent;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyEvent;
import java.time.LocalDate;
import java.time.Period;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * One form for both adding and editing a student ({@link #startCreate()} and
 * {@link #startEdit(Student)} switch the mode; everything else is shared).
 *
 * <p>Fields are validated by {@link StudentValidator}; the form only displays
 * the messages next to the right fields. Each subject's grade and grade point,
 * and the overall totals, SGPA and result, are previewed live through the same
 * {@code ResultCalculator} used everywhere else. A blank mark means "not entered
 * yet": it is never counted as zero, and the SGPA stays Incomplete until every
 * subject has marks.</p>
 */
public class StudentFormPanel extends JPanel implements AppPage {

    private static final long serialVersionUID = 1L;

    private final transient AppContext context;
    private final transient Navigator navigator;

    private final JTextField rollField = new JTextField(14);
    private final JTextField nameField = UiFactory.textField("e.g. Aarav Sharma", 26);
    private final JTextField dobField = UiFactory.textField(StudentValidator.DATE_FORMAT_HINT, 12);
    private final JTextArea remarksArea = new JTextArea(3, 26);
    private final JLabel ageHint = UiFactory.caption(" ");
    private final JLabel remarksCounter = UiFactory.caption(" ");
    private final JLabel nameError = UiFactory.errorLabel();
    private final JLabel dobError = UiFactory.errorLabel();
    private final JLabel remarksError = UiFactory.errorLabel();
    private final JPanel marksGrid = new JPanel(new GridBagLayout());
    private final transient Map<String, MarkRow> markRows = new LinkedHashMap<>();

    private final JLabel completedValue = valueLabel();
    private final JLabel creditsValue = valueLabel();
    private final JLabel totalValue = valueLabel();
    private final JLabel percentValue = valueLabel();
    private final JLabel weightedValue = valueLabel();
    private final JLabel sgpaValue = UiFactory.label(" ", Theme.font(20f, Font.BOLD), Theme.PRIMARY);
    private final BadgeLabel resultBadge = new BadgeLabel();
    private int nameWrapWidth = 200;
    private final JLabel resultReason = UiFactory.caption(" ");
    private final JLabel progressLabel = UiFactory.caption(" ");
    private final JLabel scaleLabel = UiFactory.label(" ", Theme.small(), Theme.TEXT_MUTED);

    private final Card successBanner = new Card(new BorderLayout(12, 0));
    private final JLabel successText = UiFactory.label(" ", Theme.font(13.5f, Font.BOLD), Theme.SUCCESS);
    private final JLabel formMessage = UiFactory.label(" ", Theme.small(), Theme.TEXT_SUBTLE);
    private final AppButton saveButton = AppButton.primary("Save Student", IconType.SAVE);

    private transient List<Subject> subjects = List.of();
    private Integer editingRoll;
    private int lastSavedRoll = -1;
    private transient StudentInput cleanSnapshot;

    /** Widgets for one subject's marks. */
    private static final class MarkRow {
        final Subject subject;
        final JLabel name = UiFactory.label(" ", Theme.font(13.5f, Font.BOLD), Theme.TEXT);
        final JTextField field = new JTextField(5);
        final BadgeLabel grade = new BadgeLabel();
        final JLabel gradePoint = UiFactory.label(" ", Theme.font(13f, Font.BOLD), Theme.TEXT);
        final BadgeLabel status = new BadgeLabel();
        final JLabel error = UiFactory.errorLabel();

        MarkRow(Subject subject) {
            this.subject = subject;
        }
    }

    public StudentFormPanel(AppContext context, Navigator navigator) {
        super(new BorderLayout());
        this.context = context;
        this.navigator = navigator;
        setBackground(Theme.BACKGROUND);

        JPanel body = Pages.body();
        buildSuccessBanner();
        Pages.addSection(body, successBanner);

        JPanel columns = new JPanel(new GridBagLayout());
        columns.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.gridy = 0;
        c.anchor = GridBagConstraints.NORTH;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.gridx = 0;
        c.weightx = 0.64;
        c.insets = new Insets(0, 0, 0, Theme.GAP);
        columns.add(Pages.flexibleColumn(UiFactory.stack(buildPersonalCard(), UiFactory.vgap(Theme.GAP), buildMarksCard())), c);
        c.gridx = 1;
        c.weightx = 0.36;
        c.insets = new Insets(0, 0, 0, 0);
        columns.add(Pages.flexibleColumn(UiFactory.stack(buildResultsCard(), UiFactory.vgap(Theme.GAP), buildScaleCard())), c);
        Pages.addSection(body, columns);

        add(Pages.scroll(body), BorderLayout.CENTER);
        add(buildActionBar(), BorderLayout.SOUTH);
        installKeyBindings();

        context.getSettingsService().addChangeListener(this::onSettingsChanged);
        context.getStudentService().addChangeListener(() -> {
            if (editingRoll == null && !isDirty()) {
                rollField.setText(context.getStudentService().peekNextRollNumber() + "   (assigned automatically)");
            }
        });
        startCreate();
    }

    // ------------------------------------------------------------------ layout

    private JComponent buildPersonalCard() {
        Card card = new Card(new BorderLayout());
        card.add(UiFactory.cardHeader("Personal information", UiFactory.caption("* required")), BorderLayout.NORTH);

        rollField.setEditable(false);
        rollField.setFocusable(false);
        rollField.setFont(Theme.font(13.5f, Font.BOLD));
        rollField.setToolTipText("Roll numbers are generated automatically and are never reused");
        rollField.getAccessibleContext().setAccessibleName("Roll number");
        nameField.getAccessibleContext().setAccessibleName("Full name");
        nameField.setToolTipText("The student's full name, as it should appear on the marksheet");
        dobField.getAccessibleContext().setAccessibleName("Date of birth, day slash month slash year");
        dobField.setToolTipText("Day/Month/Year, for example 14/08/2008");
        remarksArea.setFont(Theme.body());
        remarksArea.setLineWrap(true);
        remarksArea.setWrapStyleWord(true);
        remarksArea.getAccessibleContext().setAccessibleName("Remarks, optional");
        remarksArea.setFocusTraversalKeysEnabled(true);
        // Tab moves to the next field instead of inserting a tab character.
        remarksArea.setFocusTraversalKeys(java.awt.KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS, null);
        remarksArea.setFocusTraversalKeys(java.awt.KeyboardFocusManager.BACKWARD_TRAVERSAL_KEYS, null);
        JScrollPane remarksScroll = new JScrollPane(remarksArea);
        remarksScroll.setPreferredSize(new Dimension(300, 78));

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = 0;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.anchor = GridBagConstraints.WEST;
        c.insets = new Insets(0, 0, 14, 12);
        form.add(field("ROLL NUMBER", rollField, UiFactory.caption("Assigned automatically; never reused."), null), c);
        c.gridx = 1;
        c.insets = new Insets(0, 0, 14, 0);
        form.add(field("DATE OF BIRTH *", dobField, ageHint, dobError), c);
        c.gridx = 0;
        c.gridy = 1;
        c.gridwidth = 2;
        form.add(field("FULL NAME *", nameField, null, nameError), c);
        c.gridy = 2;
        c.insets = new Insets(0, 0, 0, 0);
        JPanel remarksFooter = new JPanel(new BorderLayout());
        remarksFooter.setOpaque(false);
        remarksFooter.add(remarksError, BorderLayout.CENTER);
        remarksCounter.setHorizontalAlignment(SwingConstants.RIGHT);
        remarksFooter.add(remarksCounter, BorderLayout.EAST);
        form.add(field("REMARKS (OPTIONAL)", remarksScroll, remarksFooter, null), c);
        card.add(form, BorderLayout.CENTER);

        listen(nameField, () -> UiFactory.showError(nameError, null));
        listen(dobField, this::updateAgeHint);
        listen(remarksArea, this::updateRemarksCounter);
        nameField.addFocusListener(new FocusAdapter() {
            @Override
            public void focusLost(FocusEvent e) {
                if (!nameField.getText().isBlank()) {
                    showFieldError(nameField, nameError, context.getStudentValidator().checkName(nameField.getText()).orElse(null));
                }
            }
        });
        dobField.addFocusListener(new FocusAdapter() {
            @Override
            public void focusLost(FocusEvent e) {
                if (!dobField.getText().isBlank()) {
                    showFieldError(dobField, dobError, dateError(dobField.getText()));
                }
            }
        });
        return card;
    }

    /** Width of the fixed columns (marks, grade, grade point, status) plus gaps. */
    private static final int FIXED_MARK_COLUMNS = 80 + 50 + 38 + 92 + 4 * 10;

    private JComponent buildMarksCard() {
        Card card = new Card(new BorderLayout());
        card.add(UiFactory.cardHeader("Semester marks",
                UiFactory.caption("Whole numbers only \u00B7 leave blank if not available yet")), BorderLayout.NORTH);
        marksGrid.setOpaque(false);
        // Long subject names wrap to the width that is actually available.
        marksGrid.addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent e) {
                int width = Math.max(120, marksGrid.getWidth() - FIXED_MARK_COLUMNS);
                if (Math.abs(width - nameWrapWidth) > 4) {
                    nameWrapWidth = width;
                    markRows.values().forEach(StudentFormPanel.this::updateNameLabel);
                    marksGrid.revalidate();
                }
            }
        });
        card.add(marksGrid, BorderLayout.CENTER);
        return card;
    }

    private void updateNameLabel(MarkRow row) {
        row.name.setText(UiFactory.wrapHtml(row.subject.getName(), nameWrapWidth));
    }

    private JComponent buildResultsCard() {
        Card card = new Card(new BorderLayout());
        card.add(UiFactory.cardHeader("Calculated results", UiFactory.caption("Updates as you type")), BorderLayout.NORTH);
        JPanel grid = new JPanel(new GridBagLayout());
        grid.setOpaque(false);
        String[] labels = {"Subjects completed", "Total credits", "Total marks", "Percentage",
                "Weighted grade points", "SGPA", "Overall result"};
        JComponent[] values = {completedValue, creditsValue, totalValue, percentValue, weightedValue, sgpaValue,
                resultBadge};
        sgpaValue.getAccessibleContext().setAccessibleName("SGPA preview");
        GridBagConstraints c = new GridBagConstraints();
        for (int i = 0; i < labels.length; i++) {
            c.gridy = i;
            c.gridx = 0;
            c.weightx = 1;
            c.anchor = GridBagConstraints.WEST;
            c.insets = new Insets(0, 0, 12, 8);
            grid.add(UiFactory.muted(labels[i]), c);
            c.gridx = 1;
            c.weightx = 0;
            c.anchor = GridBagConstraints.EAST;
            c.insets = new Insets(0, 0, 12, 0);
            grid.add(values[i], c);
        }
        c.gridy = labels.length;
        c.gridx = 0;
        c.gridwidth = 2;
        c.anchor = GridBagConstraints.WEST;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(0, 0, 6, 0);
        grid.add(resultReason, c);
        c.gridy++;
        grid.add(progressLabel, c);
        card.add(grid, BorderLayout.CENTER);
        return card;
    }

    private JComponent buildScaleCard() {
        Card card = new Card(new BorderLayout());
        card.add(UiFactory.cardHeader("Grading and SGPA rules", null), BorderLayout.NORTH);
        card.add(scaleLabel, BorderLayout.CENTER);
        return card;
    }

    private void buildSuccessBanner() {
        successBanner.setSurface(Theme.SUCCESS_SOFT, Theme.mix(Theme.SUCCESS, java.awt.Color.WHITE, 0.6));
        successBanner.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 12));
        JLabel icon = new JLabel(new VectorIcon(IconType.CHECK_CIRCLE, 22, Theme.SUCCESS));
        successBanner.add(icon, BorderLayout.WEST);
        successBanner.add(successText, BorderLayout.CENTER);
        AppButton viewList = AppButton.ghost("View in Students", IconType.STUDENTS);
        viewList.addActionListener(e -> navigator.showInDirectory(lastSavedRoll));
        AppButton viewMarksheet = AppButton.ghost("View Marksheet", IconType.MARKSHEET);
        viewMarksheet.addActionListener(e -> navigator.openMarksheet(lastSavedRoll));
        successBanner.add(UiFactory.row(FlowLayout.RIGHT, viewList, viewMarksheet), BorderLayout.EAST);
        successBanner.setVisible(false);
    }

    private JComponent buildActionBar() {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setBackground(Theme.SURFACE);
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.BORDER),
                BorderFactory.createEmptyBorder(12, Theme.PAGE_PADDING, 12, Theme.PAGE_PADDING)));
        bar.add(formMessage, BorderLayout.CENTER);
        AppButton cancel = AppButton.secondary("Cancel", null);
        cancel.setToolTipText("Discard changes (Esc)");
        cancel.addActionListener(e -> cancel());
        saveButton.setToolTipText("Save (Ctrl+S)");
        saveButton.addActionListener(e -> save());
        bar.add(UiFactory.row(FlowLayout.RIGHT, cancel, saveButton), BorderLayout.EAST);
        return bar;
    }

    private static JComponent field(String label, JComponent input, JComponent hint, JLabel error) {
        JPanel panel = UiFactory.stack(UiFactory.fieldLabel(label), input);
        if (hint != null) {
            panel.add(UiFactory.vgap(4));
            hint.setAlignmentX(LEFT_ALIGNMENT);
            panel.add(hint);
        }
        if (error != null) {
            panel.add(UiFactory.vgap(4));
            error.setAlignmentX(LEFT_ALIGNMENT);
            panel.add(error);
        }
        return panel;
    }

    private static JLabel valueLabel() {
        return UiFactory.label("\u2014", Theme.font(15f, Font.BOLD), Theme.TEXT);
    }

    private void installKeyBindings() {
        int mask = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(KeyEvent.VK_S, mask), "save");
        getActionMap().put("save", new AbstractAction() {
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(ActionEvent e) {
                save();
            }
        });
        getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "cancel");
        getActionMap().put("cancel", new AbstractAction() {
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(ActionEvent e) {
                cancel();
            }
        });
    }

    // ------------------------------------------------------------------ modes

    /** Clears the form for a new student. */
    public void startCreate() {
        startCreate(true);
    }

    private void startCreate(boolean hideBanner) {
        editingRoll = null;
        if (hideBanner) {
            successBanner.setVisible(false);
        }
        rebuildMarkRows(Map.of());
        nameField.setText("");
        dobField.setText("");
        remarksArea.setText("");
        rollField.setText(context.getStudentService().peekNextRollNumber() + "   (assigned automatically)");
        saveButton.setText("Save Student");
        afterModeChange();
        SwingUtilities.invokeLater(nameField::requestFocusInWindow);
    }

    /** Fills the form with an existing student for editing. */
    public void startEdit(Student student) {
        editingRoll = student.getRollNumber();
        successBanner.setVisible(false);
        Map<String, String> marks = new LinkedHashMap<>();
        student.getMarks().forEach((id, value) -> marks.put(id, String.valueOf(value)));
        rebuildMarkRows(marks);
        nameField.setText(student.getName());
        dobField.setText(Formatters.inputDate(student.getDateOfBirth()));
        remarksArea.setText(student.getRemarks());
        rollField.setText(String.valueOf(student.getRollNumber()));
        saveButton.setText("Save Changes");
        afterModeChange();
        SwingUtilities.invokeLater(nameField::requestFocusInWindow);
    }

    private void afterModeChange() {
        clearErrors();
        updateAgeHint();
        updateRemarksCounter();
        updatePreview();
        updateScaleText();
        cleanSnapshot = currentInput();
        formMessage.setText(editingRoll == null
                ? "Tip: press Ctrl+S to save, Esc to cancel."
                : "Editing roll number " + editingRoll + ". Roll numbers cannot be changed.");
        formMessage.setForeground(Theme.TEXT_SUBTLE);
    }

    private void rebuildMarkRows(Map<String, String> values) {
        subjects = context.getSettingsService().getSubjects();
        markRows.clear();
        marksGrid.removeAll();
        GridBagConstraints c = new GridBagConstraints();
        String[] headings = {"SUBJECT", "MARKS", "GRADE", "GP", "STATUS"};
        for (int i = 0; i < headings.length; i++) {
            c.gridy = 0;
            c.gridx = i;
            c.weightx = i == 0 ? 1 : 0;
            c.anchor = i == 0 ? GridBagConstraints.WEST : GridBagConstraints.CENTER;
            c.insets = new Insets(0, 0, 6, i == headings.length - 1 ? 0 : 10);
            marksGrid.add(UiFactory.fieldLabel(headings[i]), c);
        }
        int y = 1;
        for (Subject subject : subjects) {
            MarkRow row = new MarkRow(subject);
            markRows.put(subject.getId(), row);
            row.field.setText(values.getOrDefault(subject.getId(), ""));
            row.field.setHorizontalAlignment(SwingConstants.RIGHT);
            row.field.setFont(Theme.font(14f, Font.BOLD));
            row.field.putClientProperty(UiFactory.PLACEHOLDER, "0\u2013" + subject.getMaxMarks());
            row.field.getAccessibleContext().setAccessibleName(subject.getName() + " marks out of " + subject.getMaxMarks());
            row.field.setToolTipText("Whole number from 0 to " + subject.getMaxMarks()
                    + ". Leave blank if the marks are not available yet (blank is never counted as zero).");
            listen(row.field, () -> {
                updateMarkRow(row, true);
                updatePreview();
            });

            updateNameLabel(row);
            JLabel rule = UiFactory.caption(Formatters.plural(subject.getCredits(), "credit", "credits")
                    + "  \u00B7  Maximum " + subject.getMaxMarks());
            c.gridy = y;
            c.gridx = 0;
            c.weightx = 1;
            c.anchor = GridBagConstraints.WEST;
            c.fill = GridBagConstraints.HORIZONTAL;
            c.insets = new Insets(10, 0, 2, 10);
            marksGrid.add(UiFactory.stack(row.name, rule), c);
            c.weightx = 0;
            c.fill = GridBagConstraints.NONE;
            c.anchor = GridBagConstraints.CENTER;
            c.gridx = 1;
            row.field.setPreferredSize(new Dimension(80, 36));
            row.field.setMinimumSize(new Dimension(80, 36));
            marksGrid.add(row.field, c);
            c.gridx = 2;
            fixSize(row.grade, 50, 26);
            marksGrid.add(row.grade, c);
            c.gridx = 3;
            row.gradePoint.setHorizontalAlignment(SwingConstants.CENTER);
            fixSize(row.gradePoint, 38, 26);
            marksGrid.add(row.gradePoint, c);
            c.gridx = 4;
            c.insets = new Insets(10, 0, 2, 0);
            fixSize(row.status, 92, 26);
            marksGrid.add(row.status, c);
            c.gridy = y + 1;
            c.gridx = 0;
            c.gridwidth = 5;
            c.insets = new Insets(0, 0, 0, 0);
            c.fill = GridBagConstraints.HORIZONTAL;
            marksGrid.add(row.error, c);
            c.gridwidth = 1;
            y += 2;
            updateMarkRow(row, false);
        }
        marksGrid.revalidate();
        marksGrid.repaint();
    }

    private static void fixSize(JComponent component, int width, int height) {
        Dimension size = new Dimension(width, height);
        component.setPreferredSize(size);
        component.setMinimumSize(size);
    }

    private void onSettingsChanged() {
        Map<String, String> typed = new LinkedHashMap<>();
        markRows.forEach((id, row) -> typed.put(id, row.field.getText()));
        boolean wasDirty = isDirty();
        rebuildMarkRows(typed);
        updatePreview();
        updateScaleText();
        if (!wasDirty) {
            cleanSnapshot = currentInput();
        }
    }

    // ------------------------------------------------------------------ live feedback

    /** Shows or clears the validation message of one marks field. Grades are filled in by {@link #updatePreview()}. */
    private void updateMarkRow(MarkRow row, boolean showErrors) {
        String text = row.field.getText();
        if (text.isBlank()) {
            UiFactory.markInvalid(row.field, false);
            UiFactory.showError(row.error, null);
            return;
        }
        MarkCheck check = StudentValidator.checkMark(text, row.subject);
        if (!check.isValid()) {
            if (showErrors) {
                showFieldError(row.field, row.error, check.getError());
            }
            return;
        }
        UiFactory.markInvalid(row.field, false);
        UiFactory.showError(row.error, null);
    }

    private void updatePreview() {
        Map<String, String> raw = rawMarks();
        Map<String, Integer> valid = StudentService.parseValidMarks(raw, subjects);
        GradingPolicy policy = context.getSettingsService().getSettings().getGradingPolicy();
        AcademicResult result = context.getMarksheetService().previewMarks(valid);

        int invalid = 0;
        for (SubjectResult subjectResult : result.getSubjectResults()) {
            MarkRow row = markRows.get(subjectResult.getSubject().getId());
            if (row == null) {
                continue;
            }
            boolean blank = raw.getOrDefault(row.subject.getId(), "").isBlank();
            if (subjectResult.isEntered()) {
                String grade = subjectResult.getGradeDisplay();
                row.grade.setBadge(grade, Theme.gradeColor(grade, policy), Theme.gradeSoftColor(grade, policy), null);
                row.gradePoint.setText(String.valueOf(subjectResult.getGradePoint()));
                row.gradePoint.setForeground(subjectResult.isFailed() ? Theme.DANGER : Theme.TEXT);
                ResultBadgeRenderer.apply(row.status, subjectResult.isPassed()
                        ? com.gradeflow.model.ResultStatus.PASS : com.gradeflow.model.ResultStatus.FAIL);
            } else {
                row.grade.setBadge(SubjectResult.PENDING_LABEL, Theme.TEXT_SUBTLE, Theme.SURFACE_ALT, null);
                row.gradePoint.setText(SubjectResult.PENDING_LABEL);
                row.gradePoint.setForeground(Theme.TEXT_SUBTLE);
                if (blank) {
                    row.status.setBadge("Not entered", Theme.TEXT_SUBTLE, Theme.SURFACE_ALT, null);
                } else {
                    invalid++;
                    row.status.setBadge("Invalid", Theme.WARNING, Theme.WARNING_SOFT, IconType.ALERT);
                }
            }
        }

        boolean complete = result.isComplete();
        completedValue.setText(result.getCompletionDisplay());
        creditsValue.setText(String.valueOf(result.getTotalCredits()));
        totalValue.setText(complete ? result.getTotalMarks() + " / " + result.getMaxTotalMarks()
                : valid.isEmpty() ? "\u2014 / " + result.getMaxTotalMarks()
                : result.getTotalMarks() + " / " + result.getMaxTotalMarks() + " so far");
        percentValue.setText(result.getPercentageDisplay());
        percentValue.setForeground(complete ? Theme.TEXT : Theme.TEXT_SUBTLE);
        weightedValue.setText(complete ? String.valueOf(result.getWeightedGradePoints())
                : valid.isEmpty() ? "\u2014" : result.getWeightedGradePoints() + " so far");
        sgpaValue.setText(result.getSgpa().map(Sgpa::format).orElse("Incomplete"));
        sgpaValue.setFont(Theme.font(complete ? 20f : 14f, Font.BOLD));
        sgpaValue.setForeground(complete ? Theme.PRIMARY : Theme.WARNING);
        ResultBadgeRenderer.apply(resultBadge, result.getStatus());
        resultReason.setText(UiFactory.wrapHtml(result.describeOutcome(), 230));
        resultReason.setForeground(switch (result.getStatus()) {
            case PASS -> Theme.SUCCESS;
            case FAIL -> Theme.DANGER;
            case INCOMPLETE -> Theme.WARNING;
        });
        if (subjects.isEmpty()) {
            progressLabel.setText("No subjects are configured. Add subjects in Settings.");
        } else if (!complete) {
            progressLabel.setText(UiFactory.wrapHtml("Valid marks for " + result.getCompletionDisplay() + " subjects"
                    + (invalid > 0 ? "; " + Formatters.plural(invalid, "entry needs", "entries need") + " correcting" : "")
                    + ". SGPA is calculated only when every subject has marks.", 230));
        } else {
            long failed = result.getSubjectResults().stream().filter(SubjectResult::isFailed).count();
            progressLabel.setText(failed == 0 ? "All subjects passed."
                    : failed + " of " + subjects.size() + " subjects with grade " + policy.getFailLabel() + ".");
        }
    }

    private void updateScaleText() {
        AppSettings settings = context.getSettingsService().getSettings();
        GradingPolicy policy = settings.getGradingPolicy();
        String text = String.join("\n", policy.describeScale())
                + "\n\nGrades use each subject's exact percentage: 89 out of 100 is A+ and 90 is O."
                + " A subject is passed with " + Formatters.compactNumber(policy.getMinimumPassPercentage())
                + "% or more; any grade " + policy.getFailLabel() + " makes the overall result FAIL, whatever the SGPA."
                + "\n\nSGPA = total of (credits \u00D7 grade point) \u00F7 total credits (" + settings.getTotalCredits()
                + "), shown to two decimal places. It is calculated only after every subject has marks.";
        scaleLabel.setText(UiFactory.wrapHtml(text, 230));
    }

    private void updateAgeHint() {
        UiFactory.showError(dobError, null);
        UiFactory.markInvalid(dobField, false);
        try {
            LocalDate date = context.getStudentValidator().parseDateOfBirth(dobField.getText());
            Period age = Period.between(date, LocalDate.now(context.getClock()));
            ageHint.setText(Formatters.displayDate(date) + "  \u00B7  age " + age.getYears());
        } catch (IllegalArgumentException e) {
            ageHint.setText("Day/Month/Year, e.g. 14/08/2008");
        }
    }

    private void updateRemarksCounter() {
        int length = remarksArea.getText().strip().length();
        remarksCounter.setText(length + " / " + StudentValidator.MAX_REMARKS_LENGTH);
        remarksCounter.setForeground(length > StudentValidator.MAX_REMARKS_LENGTH ? Theme.DANGER : Theme.TEXT_SUBTLE);
        UiFactory.showError(remarksError, null);
    }

    private String dateError(String text) {
        try {
            context.getStudentValidator().parseDateOfBirth(text);
            return null;
        } catch (IllegalArgumentException e) {
            return e.getMessage();
        }
    }

    // ------------------------------------------------------------------ save / cancel

    private StudentInput currentInput() {
        return new StudentInput(nameField.getText(), dobField.getText(), remarksArea.getText(), rawMarks());
    }

    private Map<String, String> rawMarks() {
        Map<String, String> marks = new LinkedHashMap<>();
        markRows.forEach((id, row) -> marks.put(id, row.field.getText()));
        return marks;
    }

    private boolean isDirty() {
        return cleanSnapshot != null && !currentInput().equals(cleanSnapshot);
    }

    private void save() {
        clearErrors();
        StudentInput input = currentInput();
        try {
            if (editingRoll == null) {
                Student saved = context.getStudentService().addStudent(input);
                lastSavedRoll = saved.getRollNumber();
                startCreate(false);
                successText.setText("Saved " + saved.getName() + " with roll number " + saved.getRollNumber()
                        + ". The form is ready for the next student.");
                successBanner.setVisible(true);
                navigator.showSuccess("Saved " + saved.getName() + " (Roll " + saved.getRollNumber() + ").");
            } else {
                Student saved = context.getStudentService().updateStudent(editingRoll, input);
                cleanSnapshot = input;
                navigator.showSuccess("Saved changes to " + saved.getName() + " (Roll " + saved.getRollNumber() + ").");
                navigator.showInDirectory(saved.getRollNumber());
            }
        } catch (ValidationException e) {
            showErrors(e.getFieldErrors());
            formMessage.setText(e.getMessage() + " Nothing has been saved yet.");
            formMessage.setForeground(Theme.DANGER);
        } catch (StudentNotFoundException e) {
            cleanSnapshot = input;
            navigator.showError("Student not found", e);
            navigator.navigateTo(PageId.STUDENTS);
        } catch (DataAccessException e) {
            navigator.showError("Could not save student", e);
        }
    }

    private void cancel() {
        if (isDirty() && !Dialogs.confirm(navigator.getFrame(), "Discard changes?",
                "You have unsaved changes. Discard them?", "Discard Changes", true)) {
            return;
        }
        cleanSnapshot = currentInput();
        if (editingRoll == null) {
            startCreate();
        }
        navigator.goBack();
    }

    private void showErrors(Map<String, String> errors) {
        JComponent first = null;
        for (Map.Entry<String, String> error : errors.entrySet()) {
            String key = error.getKey();
            JComponent field;
            if (StudentValidator.FIELD_NAME.equals(key)) {
                field = nameField;
                showFieldError(nameField, nameError, error.getValue());
            } else if (StudentValidator.FIELD_DATE_OF_BIRTH.equals(key)) {
                field = dobField;
                showFieldError(dobField, dobError, error.getValue());
            } else if (StudentValidator.FIELD_REMARKS.equals(key)) {
                field = remarksArea;
                UiFactory.showError(remarksError, error.getValue());
            } else {
                MarkRow row = markRows.get(key.substring(key.indexOf('.') + 1));
                if (row == null) {
                    continue;
                }
                field = row.field;
                showFieldError(row.field, row.error, error.getValue());
            }
            if (first == null) {
                first = field;
            }
        }
        if (first != null) {
            JComponent target = first;
            target.requestFocusInWindow();
            SwingUtilities.invokeLater(() -> target.scrollRectToVisible(new java.awt.Rectangle(0, -40,
                    target.getWidth(), target.getHeight() + 80)));
        }
    }

    private static void showFieldError(JComponent field, JLabel errorLabel, String message) {
        UiFactory.markInvalid(field, message != null);
        UiFactory.showError(errorLabel, message);
    }

    private void clearErrors() {
        showFieldError(nameField, nameError, null);
        showFieldError(dobField, dobError, null);
        UiFactory.showError(remarksError, null);
        for (MarkRow row : markRows.values()) {
            showFieldError(row.field, row.error, null);
        }
    }

    private void listen(JTextComponent component, Runnable onChange) {
        component.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                changed();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                changed();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                changed();
            }

            private void changed() {
                onChange.run();
                if (formMessage.getForeground() == Theme.DANGER) {
                    formMessage.setText("Tip: press Ctrl+S to save, Esc to cancel.");
                    formMessage.setForeground(Theme.TEXT_SUBTLE);
                }
                if (successBanner.isVisible() && isDirty()) {
                    successBanner.setVisible(false);
                }
            }
        });
    }

    // ------------------------------------------------------------------ AppPage

    @Override
    public PageId getPageId() {
        return PageId.ADD_STUDENT;
    }

    @Override
    public String getTitle() {
        return editingRoll == null ? "Add Student" : "Edit Student";
    }

    @Override
    public String getSubtitle() {
        return editingRoll == null
                ? "Enter personal details and marks; results are calculated as you type"
                : "Update the details or marks of roll number " + editingRoll;
    }

    @Override
    public JComponent getComponent() {
        return this;
    }

    @Override
    public boolean confirmLeave() {
        if (!isDirty()) {
            return true;
        }
        boolean discard = Dialogs.confirm(navigator.getFrame(), "Discard unsaved changes?",
                "You have unsaved changes to this student. Leave without saving them?", "Discard Changes", true);
        if (discard) {
            cleanSnapshot = currentInput();
            clearErrors();
        }
        return discard;
    }
}
