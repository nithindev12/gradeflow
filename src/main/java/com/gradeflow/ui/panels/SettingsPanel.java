package com.gradeflow.ui.panels;

import com.gradeflow.AppContext;
import com.gradeflow.config.AppSettings;
import com.gradeflow.config.GradeBand;
import com.gradeflow.config.GradingPolicy;
import com.gradeflow.exception.DataAccessException;
import com.gradeflow.exception.GradeFlowException;
import com.gradeflow.exception.ValidationException;
import com.gradeflow.model.ResultsReport;
import com.gradeflow.service.SettingsInput;
import com.gradeflow.service.SettingsInput.GradeBandInput;
import com.gradeflow.service.SettingsService;
import com.gradeflow.service.SettingsValidator;
import com.gradeflow.ui.AppPage;
import com.gradeflow.ui.BackgroundTask;
import com.gradeflow.ui.ExportController;
import com.gradeflow.ui.Navigator;
import com.gradeflow.ui.PageId;
import com.gradeflow.ui.components.AppButton;
import com.gradeflow.ui.components.Card;
import com.gradeflow.ui.components.IconType;
import com.gradeflow.ui.components.UiFactory;
import com.gradeflow.ui.components.VectorIcon;
import com.gradeflow.ui.dialogs.Dialogs;
import com.gradeflow.ui.theme.Theme;
import com.gradeflow.util.Formatters;
import com.gradeflow.util.TextUtils;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import java.awt.BorderLayout;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Institution details, subjects, grading scale, and data management. Changes are
 * validated by {@link SettingsValidator} and saved by {@link SettingsService}.
 */
public class SettingsPanel extends JPanel implements AppPage {

    private static final long serialVersionUID = 1L;

    private final transient AppContext context;
    private final transient Navigator navigator;
    private final transient ExportController exportController;

    /** Most grade bands the scale editor offers (plus the fail grade). */
    static final int MAX_GRADE_BANDS = 12;

    private final JTextField institutionField = UiFactory.textField("e.g. " + AppSettings.DEFAULT_INSTITUTION, 28);
    private final JTextField classField = UiFactory.textField("e.g. " + AppSettings.DEFAULT_CLASS, 14);
    private final JTextField yearField = UiFactory.textField("e.g. " + AppSettings.DEFAULT_ACADEMIC_YEAR, 14);
    private final Map<String, JComponent> fieldsByKey = new LinkedHashMap<>();
    private final SubjectSettingsTableModel subjectModel = new SubjectSettingsTableModel();
    private final JTable subjectTable = new JTable(subjectModel);
    private final AppButton addSubject = AppButton.secondary("Add Subject", IconType.PLUS);
    private final AppButton removeSubject = AppButton.secondary("Remove", IconType.DELETE);
    private final JLabel subjectNote = UiFactory.caption(" ");
    private final JLabel creditTotal = UiFactory.label(" ", Theme.font(13f, java.awt.Font.BOLD), Theme.TEXT);
    private final AppButton addGrade = AppButton.secondary("Add Grade", IconType.PLUS);
    private final AppButton removeGrade = AppButton.secondary("Remove Lowest", IconType.DELETE);
    private final JPanel gradeGrid = new JPanel(new GridBagLayout());
    private final List<JTextField[]> gradeFields = new ArrayList<>();
    private final JTextField failLabelField = new JTextField(8);
    private final Card errorCard = new Card(new BorderLayout(12, 0));
    private final JLabel errorText = UiFactory.label(" ", Theme.small(), Theme.DANGER);
    private final JTextField dataFolderField = new JTextField();
    private String cleanSignature = "";

    public SettingsPanel(AppContext context, Navigator navigator, ExportController exportController) {
        super(new BorderLayout());
        this.context = context;
        this.navigator = navigator;
        this.exportController = exportController;
        setBackground(Theme.BACKGROUND);

        JPanel body = Pages.body();
        buildErrorCard();
        Pages.addSection(body, errorCard);
        Pages.addSection(body, Pages.columns(buildInstitutionCard(), buildGradingCard()));
        Pages.addSection(body, Pages.columns(buildSubjectsCard(), buildDataCard()));
        add(Pages.scroll(body), BorderLayout.CENTER);
        add(buildActionBar(), BorderLayout.SOUTH);

        context.getStudentService().addChangeListener(this::updateSubjectControls);
        loadFrom(context.getSettingsService().getSettings());
    }

    // ------------------------------------------------------------------ layout

    private void buildErrorCard() {
        errorCard.setSurface(Theme.DANGER_SOFT, Theme.mix(Theme.DANGER, java.awt.Color.WHITE, 0.6));
        errorCard.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));
        errorCard.add(new JLabel(new VectorIcon(IconType.ALERT, 20, Theme.DANGER)), BorderLayout.WEST);
        errorCard.add(errorText, BorderLayout.CENTER);
        errorCard.setVisible(false);
    }

    private JComponent buildInstitutionCard() {
        Card card = new Card(new BorderLayout());
        card.add(UiFactory.cardHeader("Institution", UiFactory.caption("Printed on every marksheet")), BorderLayout.NORTH);
        JPanel formHolder = new JPanel(new BorderLayout());
        formHolder.setOpaque(false);
        institutionField.getAccessibleContext().setAccessibleName("Institution name");
        classField.getAccessibleContext().setAccessibleName("Class name");
        yearField.getAccessibleContext().setAccessibleName("Academic year");
        fieldsByKey.put(SettingsValidator.FIELD_INSTITUTION, institutionField);
        fieldsByKey.put(SettingsValidator.FIELD_CLASS, classField);
        fieldsByKey.put(SettingsValidator.FIELD_ACADEMIC_YEAR, yearField);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = 0;
        c.gridy = 0;
        c.gridwidth = 2;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(0, 0, 14, 0);
        form.add(UiFactory.stack(UiFactory.fieldLabel("INSTITUTION NAME"), institutionField), c);
        c.gridy = 1;
        c.gridwidth = 1;
        c.insets = new Insets(0, 0, 0, 12);
        form.add(UiFactory.stack(UiFactory.fieldLabel("CLASS / SEMESTER"), classField), c);
        c.gridx = 1;
        c.insets = new Insets(0, 0, 0, 0);
        form.add(UiFactory.stack(UiFactory.fieldLabel("ACADEMIC YEAR"), yearField), c);
        formHolder.add(form, BorderLayout.NORTH);
        card.add(formHolder, BorderLayout.CENTER);
        return card;
    }

    private JComponent buildGradingCard() {
        Card card = new Card(new BorderLayout(0, 10));
        card.add(UiFactory.cardHeader("Grading scale",
                UiFactory.caption("Minimum subject percentage and grade point")), BorderLayout.NORTH);
        gradeGrid.setOpaque(false);
        JPanel gridHolder = new JPanel(new BorderLayout());
        gridHolder.setOpaque(false);
        gridHolder.add(gradeGrid, BorderLayout.NORTH);
        card.add(gridHolder, BorderLayout.CENTER);
        failLabelField.getAccessibleContext().setAccessibleName("Fail grade label");
        fieldsByKey.put(SettingsValidator.FIELD_FAIL_LABEL, failLabelField);

        addGrade.setToolTipText("Add a grade below the current lowest grade");
        addGrade.addActionListener(e -> {
            List<String[]> rows = currentBandText();
            String lowestMin = rows.isEmpty() ? "40" : rows.get(rows.size() - 1)[1];
            rows.add(new String[]{"", lowestMin, "1"});
            rebuildGradeGrid(rows, failLabelField.getText());
            gradeFields.get(gradeFields.size() - 1)[0].requestFocusInWindow();
        });
        removeGrade.setToolTipText("Remove the lowest grade (marks below the new lowest grade get the fail grade)");
        removeGrade.addActionListener(e -> {
            List<String[]> rows = currentBandText();
            if (rows.size() > 1) {
                rows.remove(rows.size() - 1);
                rebuildGradeGrid(rows, failLabelField.getText());
            }
        });
        JPanel south = new JPanel(new BorderLayout(0, 8));
        south.setOpaque(false);
        south.add(UiFactory.row(FlowLayout.LEFT, addGrade, removeGrade), BorderLayout.NORTH);
        south.add(UiFactory.label(UiFactory.wrapHtml("Each subject is graded on its own percentage. List grades from "
                + "best to lowest: minimums must decrease strictly and grade points must not increase, so grades "
                + "never overlap or leave gaps. A subject below the lowest minimum gets the fail grade (0 points). "
                + "The defaults are a configurable starting point; check them against your institution's current "
                + "regulations.", 340), Theme.caption(), Theme.TEXT_SUBTLE), BorderLayout.CENTER);
        card.add(south, BorderLayout.SOUTH);
        return card;
    }

    private static List<String[]> bandText(GradingPolicy policy) {
        List<String[]> rows = new ArrayList<>();
        for (GradeBand band : policy.getBands()) {
            rows.add(new String[]{band.getLabel(), Formatters.compactNumber(band.getMinPercentage()),
                    String.valueOf(band.getGradePoint())});
        }
        return rows;
    }

    private List<String[]> currentBandText() {
        List<String[]> rows = new ArrayList<>();
        for (JTextField[] fields : gradeFields) {
            rows.add(new String[]{fields[0].getText(), fields[1].getText(), fields[2].getText()});
        }
        return rows;
    }

    private void rebuildGradeGrid(List<String[]> bands, String failLabel) {
        gradeGrid.removeAll();
        gradeFields.clear();
        fieldsByKey.keySet().removeIf(key -> key.startsWith("grades."));
        GridBagConstraints c = new GridBagConstraints();
        c.anchor = GridBagConstraints.WEST;
        c.gridy = 0;
        c.insets = new Insets(0, 0, 6, 10);
        String[] headings = {"GRADE", "MINIMUM %", "GRADE POINT", ""};
        for (int i = 0; i < headings.length; i++) {
            c.gridx = i;
            gradeGrid.add(UiFactory.fieldLabel(headings[i]), c);
        }
        for (int i = 0; i < bands.size(); i++) {
            JTextField label = new JTextField(bands.get(i)[0], 5);
            JTextField min = new JTextField(bands.get(i)[1], 5);
            JTextField point = new JTextField(bands.get(i)[2], 4);
            label.getAccessibleContext().setAccessibleName("Grade " + (i + 1) + " label");
            min.getAccessibleContext().setAccessibleName("Grade " + (i + 1) + " minimum percentage");
            point.getAccessibleContext().setAccessibleName("Grade " + (i + 1) + " grade point");
            for (JTextField field : List.of(label, min, point)) {
                field.setMinimumSize(field.getPreferredSize());
            }
            gradeFields.add(new JTextField[]{label, min, point});
            fieldsByKey.put(SettingsValidator.gradeField(i, SettingsValidator.GRADE_LABEL), label);
            fieldsByKey.put(SettingsValidator.gradeField(i, SettingsValidator.GRADE_MIN), min);
            fieldsByKey.put(SettingsValidator.gradeField(i, SettingsValidator.GRADE_POINT), point);
            c.gridy = i + 1;
            c.gridx = 0;
            gradeGrid.add(label, c);
            c.gridx = 1;
            gradeGrid.add(min, c);
            c.gridx = 2;
            gradeGrid.add(point, c);
            c.gridx = 3;
            c.weightx = 1;
            gradeGrid.add(UiFactory.caption(i == 0 ? "% to 100%" : "% and above"), c);
            c.weightx = 0;
        }
        c.gridy = bands.size() + 1;
        c.gridx = 0;
        c.insets = new Insets(6, 0, 4, 10);
        failLabelField.setText(failLabel);
        failLabelField.setColumns(5);
        failLabelField.setMinimumSize(failLabelField.getPreferredSize());
        gradeGrid.add(failLabelField, c);
        c.gridx = 1;
        gradeGrid.add(UiFactory.caption("below lowest"), c);
        c.gridx = 2;
        gradeGrid.add(UiFactory.caption(String.valueOf(GradingPolicy.FAIL_GRADE_POINT) + " (fixed)"), c);
        c.gridx = 3;
        gradeGrid.add(UiFactory.caption("Subject fail"), c);
        addGrade.setEnabled(bands.size() < MAX_GRADE_BANDS);
        removeGrade.setEnabled(bands.size() > 1);
        gradeGrid.revalidate();
        gradeGrid.repaint();
    }

    private JComponent buildSubjectsCard() {
        Card card = new Card(new BorderLayout(0, 10));
        card.add(UiFactory.cardHeader("Subjects", UiFactory.caption("Up to " + AppSettings.MAX_SUBJECTS + " subjects")),
                BorderLayout.NORTH);
        subjectTable.setRowHeight(34);
        subjectTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        subjectTable.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);
        subjectTable.getTableHeader().setReorderingAllowed(false);
        subjectTable.setSurrendersFocusOnKeystroke(true);
        subjectTable.getAccessibleContext().setAccessibleName("Subjects, credits and maximum marks");
        subjectTable.getColumnModel().getColumn(0).setPreferredWidth(300);
        subjectTable.getColumnModel().getColumn(1).setPreferredWidth(64);
        subjectTable.getColumnModel().getColumn(2).setPreferredWidth(80);
        subjectTable.setToolTipText("Double-click a cell to edit it");
        subjectModel.addTableModelListener(e -> updateCreditTotal());
        subjectTable.getSelectionModel().addListSelectionListener(e -> updateSubjectControls());
        JScrollPane scroll = new JScrollPane(subjectTable);
        scroll.setBorder(BorderFactory.createLineBorder(Theme.BORDER));
        scroll.setPreferredSize(new Dimension(380, 34 * 7 + 40));
        card.add(scroll, BorderLayout.CENTER);

        addSubject.addActionListener(e -> {
            stopEditing();
            subjectModel.addRow();
            int row = subjectModel.getRowCount() - 1;
            subjectTable.setRowSelectionInterval(row, row);
            subjectTable.editCellAt(row, 0);
            subjectTable.requestFocusInWindow();
            updateSubjectControls();
        });
        removeSubject.addActionListener(e -> {
            stopEditing();
            int row = subjectTable.getSelectedRow();
            if (row >= 0) {
                subjectModel.removeRow(row);
            }
            updateSubjectControls();
        });
        JPanel south = new JPanel(new BorderLayout(8, 0));
        south.setOpaque(false);
        JPanel buttonsRow = new JPanel(new BorderLayout());
        buttonsRow.setOpaque(false);
        buttonsRow.add(UiFactory.row(FlowLayout.LEFT, addSubject, removeSubject), BorderLayout.WEST);
        buttonsRow.add(creditTotal, BorderLayout.EAST);
        creditTotal.getAccessibleContext().setAccessibleName("Total credits");
        south.add(buttonsRow, BorderLayout.NORTH);
        south.add(subjectNote, BorderLayout.CENTER);
        card.add(south, BorderLayout.SOUTH);
        return card;
    }

    private JComponent buildDataCard() {
        Card card = new Card(new BorderLayout(0, 12));
        card.add(UiFactory.cardHeader("Data and backups", UiFactory.caption("Saved automatically after every change")),
                BorderLayout.NORTH);
        dataFolderField.setEditable(false);
        dataFolderField.getAccessibleContext().setAccessibleName("Data folder");
        dataFolderField.setText(context.getPaths().getDataDirectory().toString());
        dataFolderField.setToolTipText(dataFolderField.getText());
        AppButton openFolder = AppButton.secondary("Open", IconType.FOLDER);
        openFolder.setToolTipText("Open the data folder in your file manager");
        openFolder.addActionListener(e -> openDataFolder());
        JPanel folderRow = new JPanel(new BorderLayout(8, 0));
        folderRow.setOpaque(false);
        folderRow.add(dataFolderField, BorderLayout.CENTER);
        folderRow.add(openFolder, BorderLayout.EAST);

        AppButton backup = AppButton.secondary("Backup", IconType.SAVE);
        backup.setToolTipText("Copy the student records file into the backups folder");
        backup.addActionListener(e -> createBackup());
        AppButton csv = AppButton.secondary("Export CSV", IconType.TABLE);
        csv.addActionListener(e -> exportCsv());
        AppButton sample = AppButton.secondary("Sample Data", IconType.DATABASE);
        sample.setToolTipText("Load the demonstration class (existing records are backed up and replaced)");
        sample.addActionListener(e -> loadSampleData());
        AppButton deleteAll = AppButton.danger("Delete All", IconType.DELETE);
        deleteAll.setToolTipText("Delete every student record (a backup is saved first)");
        deleteAll.addActionListener(e -> deleteAllRecords());

        JPanel buttons = new JPanel(new java.awt.GridLayout(2, 2, 8, 8));
        buttons.setOpaque(false);
        buttons.add(backup);
        buttons.add(csv);
        buttons.add(sample);
        buttons.add(deleteAll);

        folderRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, folderRow.getPreferredSize().height));
        JPanel center = UiFactory.stack(UiFactory.fieldLabel("DATA FOLDER"), folderRow, UiFactory.vgap(14), buttons);
        JPanel centerHolder = new JPanel(new BorderLayout());
        centerHolder.setOpaque(false);
        centerHolder.add(center, BorderLayout.NORTH);
        card.add(centerHolder, BorderLayout.CENTER);
        card.add(UiFactory.label(UiFactory.wrapHtml("Replacing or deleting records always saves a backup in the "
                + "\"backups\" folder first. Sample data is never mixed into existing records.", 320),
                Theme.caption(), Theme.TEXT_SUBTLE), BorderLayout.SOUTH);
        return card;
    }

    private JComponent buildActionBar() {
        JPanel bar = new JPanel(new BorderLayout());
        bar.setBackground(Theme.SURFACE);
        bar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.BORDER),
                BorderFactory.createEmptyBorder(12, Theme.PAGE_PADDING, 12, Theme.PAGE_PADDING)));
        AppButton defaults = AppButton.ghost("Restore Defaults", IconType.REFRESH);
        defaults.setToolTipText("Fill in the default settings (institution, seven subjects, 21 credits, default "
                + "grading scale). Student records are not changed.");
        defaults.addActionListener(e -> restoreDefaults());
        bar.add(UiFactory.row(FlowLayout.LEFT, defaults), BorderLayout.WEST);
        AppButton revert = AppButton.secondary("Revert", null);
        revert.setToolTipText("Discard unsaved changes on this page");
        revert.addActionListener(e -> {
            loadFrom(context.getSettingsService().getSettings());
            navigator.showInfo("Unsaved settings changes were discarded.");
        });
        AppButton save = AppButton.primary("Save Settings", IconType.SAVE);
        save.addActionListener(e -> save());
        bar.add(UiFactory.row(FlowLayout.RIGHT, revert, save), BorderLayout.EAST);
        return bar;
    }

    // ------------------------------------------------------------------ load / save

    private void loadFrom(AppSettings settings) {
        stopEditing();
        institutionField.setText(settings.getInstitutionName());
        classField.setText(settings.getClassName());
        yearField.setText(settings.getAcademicYear());
        subjectModel.load(settings.getSubjects());
        rebuildGradeGrid(bandText(settings.getGradingPolicy()), settings.getGradingPolicy().getFailLabel());
        clearErrors();
        updateSubjectControls();
        cleanSignature = signature();
    }

    private SettingsInput currentInput() {
        List<GradeBandInput> bands = new ArrayList<>();
        for (JTextField[] row : gradeFields) {
            bands.add(new GradeBandInput(row[0].getText(), row[1].getText(), row[2].getText()));
        }
        return new SettingsInput(institutionField.getText(), classField.getText(), yearField.getText(),
                subjectModel.toInputs(), bands, failLabelField.getText());
    }

    private String signature() {
        StringBuilder signature = new StringBuilder();
        signature.append(institutionField.getText()).append('|').append(classField.getText()).append('|')
                .append(yearField.getText()).append('|').append(subjectModel.signature()).append('|');
        for (JTextField[] row : gradeFields) {
            signature.append(row[0].getText()).append('=').append(row[1].getText()).append('/')
                    .append(row[2].getText()).append(';');
        }
        return signature.append(failLabelField.getText()).toString();
    }

    private boolean isDirty() {
        stopEditing();
        return !signature().equals(cleanSignature);
    }

    private void save() {
        stopEditing();
        clearErrors();
        try {
            AppSettings updated = context.getSettingsValidator().validate(currentInput());
            List<String> impact = context.getSettingsService().describeImpact(updated);
            if (!impact.isEmpty() && !Dialogs.confirm(navigator.getFrame(), "Save settings that affect results?",
                    "Saving these settings changes the results of existing students:\n\n\u2022 "
                            + String.join("\n\u2022 ", impact)
                            + "\n\nNo student record or mark is deleted. Save the settings?",
                    "Save Settings", false)) {
                navigator.showInfo("Settings were not saved.");
                return;
            }
            context.getSettingsService().updateSettings(updated);
            loadFrom(updated);
            navigator.showSuccess("Settings saved. Marksheets and statistics now use the new settings.");
        } catch (ValidationException e) {
            showErrors(e.getFieldErrors());
        } catch (DataAccessException e) {
            navigator.showError("Could not save settings", e);
        }
    }

    private void restoreDefaults() {
        AppSettings defaults = AppSettings.defaults();
        if (!Dialogs.confirm(navigator.getFrame(), "Restore default settings?",
                "Fill in the default settings: " + defaults.getInstitutionName() + ", " + defaults.getClassName()
                        + ", " + defaults.getAcademicYear() + ", the " + defaults.getSubjects().size()
                        + " default subjects (" + defaults.getTotalCredits() + " credits) and the default grading "
                        + "scale.\n\nStudent records are not changed or deleted. Nothing is saved until you click "
                        + "Save Settings.",
                "Fill In Defaults", false)) {
            return;
        }
        loadFrom(defaults);
        cleanSignature = "";
        navigator.showInfo("Default settings filled in. Click Save Settings to apply them.");
    }

    private void showErrors(Map<String, String> errors) {
        StringBuilder text = new StringBuilder("Settings were not saved:");
        for (Map.Entry<String, String> error : errors.entrySet()) {
            text.append("\n\u2022 ").append(error.getValue());
            JComponent field = fieldsByKey.get(error.getKey());
            if (field != null) {
                UiFactory.markInvalid(field, true);
            }
        }
        errorText.setText(UiFactory.wrapHtml(text.toString(), 760));
        errorCard.setVisible(true);
        errorCard.scrollRectToVisible(new java.awt.Rectangle(0, 0, 10, 10));
        navigator.showInfo("Please correct the settings highlighted on the page.");
    }

    private void clearErrors() {
        errorCard.setVisible(false);
        for (JComponent field : fieldsByKey.values()) {
            UiFactory.markInvalid(field, false);
        }
    }

    private void stopEditing() {
        if (subjectTable.isEditing() && subjectTable.getCellEditor() != null) {
            subjectTable.getCellEditor().stopCellEditing();
        }
    }

    private void updateSubjectControls() {
        addSubject.setEnabled(subjectModel.getRowCount() < AppSettings.MAX_SUBJECTS);
        removeSubject.setEnabled(subjectTable.getSelectedRow() >= 0 && subjectModel.getRowCount() > 1);
        boolean hasRecords = context.getStudentService().count() > 0;
        subjectNote.setText(UiFactory.wrapHtml("Double-click a cell to edit names, credits and maximum marks. "
                + "Combined theory and lab courses stay one subject with one set of marks."
                + (hasRecords ? " With student records present, a new subject is Pending for everyone until marks "
                + "are entered; a removed subject's marks are kept in the data file but no longer counted. "
                + "You will see the effect before anything is saved." : ""), 340));
        updateCreditTotal();
    }

    private void updateCreditTotal() {
        int total = subjectModel.totalCredits();
        creditTotal.setText(total < 0 ? "Total credits: check values"
                : "Total credits: " + total + "  \u00B7  " + Formatters.plural(subjectModel.getRowCount(), "subject", "subjects"));
        creditTotal.setForeground(total <= 0 ? Theme.DANGER : Theme.TEXT);
    }

    // ------------------------------------------------------------------ data actions

    private void openDataFolder() {
        Path folder = context.getPaths().getDataDirectory();
        if (!Files.isDirectory(folder)) {
            Dialogs.info(navigator.getFrame(), "Folder not created yet",
                    "The data folder will be created when the first record or setting is saved:\n" + folder);
            return;
        }
        if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.OPEN)) {
            Dialogs.info(navigator.getFrame(), "Data folder", "Your records are stored in:\n" + folder);
            return;
        }
        BackgroundTask.run(navigator.getFrame(), () -> {
            Desktop.getDesktop().open(folder.toFile());
            return folder;
        }, opened -> { }, error -> Dialogs.info(navigator.getFrame(), "Data folder",
                "The folder could not be opened automatically. Your records are stored in:\n" + folder));
    }

    private void createBackup() {
        try {
            String location = context.getStudentService().createBackup();
            navigator.showSuccess("Backup saved: " + location);
        } catch (DataAccessException e) {
            navigator.showError("Backup failed", e);
        }
    }

    private void exportCsv() {
        ResultsReport report = context.getMarksheetService().createResultsReport();
        if (report.getResults().isEmpty()) {
            Dialogs.info(navigator.getFrame(), "Nothing to export", "There are no student records to export yet.");
            return;
        }
        exportController.export(navigator.getFrame(), context.getCsvExportService(), report,
                "GradeFlow_Results_" + TextUtils.toFileName(report.getClassName()) + "_" + report.getAcademicYear(),
                "results for " + Formatters.plural(report.getResults().size(), "student", "students") + " as CSV");
    }

    private void loadSampleData() {
        int existing = context.getStudentService().count();
        int sampleSize = context.getSampleDataService().getSampleSize();
        boolean confirmed = existing == 0
                ? Dialogs.confirm(navigator.getFrame(), "Load sample data?",
                "Add a demonstration class of " + sampleSize + " students? You can delete them later.",
                "Load Sample Data", false)
                : Dialogs.confirm(navigator.getFrame(), "Replace existing records?",
                "There are already " + Formatters.plural(existing, "student record", "student records")
                        + ". Loading sample data will REPLACE them with " + sampleSize + " demonstration students.\n\n"
                        + "A backup of the current records will be saved in the backups folder first.",
                "Replace With Sample Data", true);
        if (!confirmed) {
            return;
        }
        try {
            int count = context.getSampleDataService().loadSampleData(existing > 0).size();
            navigator.showSuccess("Loaded " + count + " sample students" + (existing > 0 ? " (previous records backed up)." : "."));
        } catch (GradeFlowException e) {
            navigator.showError("Sample data could not be loaded", e);
        }
    }

    private void deleteAllRecords() {
        int existing = context.getStudentService().count();
        if (existing == 0) {
            Dialogs.info(navigator.getFrame(), "No records", "There are no student records to delete.");
            return;
        }
        if (!Dialogs.confirm(navigator.getFrame(), "Delete all student records?",
                "Permanently delete all " + Formatters.plural(existing, "student record", "student records")
                        + "?\n\nA backup will be saved in the backups folder first. Roll numbers already used will not be reused.",
                "Delete All Records", true)) {
            return;
        }
        try {
            int removed = context.getStudentService().deleteAllStudents();
            navigator.showSuccess("Deleted " + removed + " records. A backup was saved first.");
        } catch (DataAccessException e) {
            navigator.showError("Records could not be deleted", e);
        }
    }

    // ------------------------------------------------------------------ AppPage

    @Override
    public PageId getPageId() {
        return PageId.SETTINGS;
    }

    @Override
    public String getTitle() {
        return "Settings";
    }

    @Override
    public String getSubtitle() {
        return "Institution, subjects, grading scale and data";
    }

    @Override
    public JComponent getComponent() {
        return this;
    }

    @Override
    public void onShow() {
        if (!isDirty()) {
            loadFrom(context.getSettingsService().getSettings());
        }
        updateSubjectControls();
    }

    @Override
    public boolean confirmLeave() {
        if (!isDirty()) {
            return true;
        }
        boolean discard = Dialogs.confirm(navigator.getFrame(), "Discard unsaved settings?",
                "You have changed settings without saving them. Leave this page and discard the changes?",
                "Discard Changes", true);
        if (discard) {
            loadFrom(context.getSettingsService().getSettings());
        }
        return discard;
    }
}
