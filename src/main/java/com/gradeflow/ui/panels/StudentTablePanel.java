package com.gradeflow.ui.panels;

import com.gradeflow.AppContext;
import com.gradeflow.config.GradingPolicy;
import com.gradeflow.exception.DataAccessException;
import com.gradeflow.exception.StudentNotFoundException;
import com.gradeflow.model.AcademicResult;
import com.gradeflow.model.ResultStatus;
import com.gradeflow.model.Sgpa;
import com.gradeflow.model.ResultsReport;
import com.gradeflow.model.StudentResult;
import com.gradeflow.service.StatisticsService;
import com.gradeflow.service.StudentService;
import com.gradeflow.ui.AppPage;
import com.gradeflow.ui.ExportController;
import com.gradeflow.ui.Navigator;
import com.gradeflow.ui.PageId;
import com.gradeflow.ui.components.AppButton;
import com.gradeflow.ui.components.Card;
import com.gradeflow.ui.components.EmptyStatePanel;
import com.gradeflow.ui.components.IconType;
import com.gradeflow.ui.components.ResultBadgeRenderer;
import com.gradeflow.ui.components.UiFactory;
import com.gradeflow.ui.components.VectorIcon;
import com.gradeflow.ui.dialogs.Dialogs;
import com.gradeflow.ui.theme.Theme;
import com.gradeflow.util.Formatters;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.RowFilter;
import javax.swing.RowSorter;
import javax.swing.SortOrder;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableColumnModel;
import javax.swing.table.TableRowSorter;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;

/**
 * The student directory: a searchable, sortable, filterable {@link JTable} with a
 * details panel and actions to view, edit, delete and export.
 */
public class StudentTablePanel extends JPanel implements AppPage {

    private static final long serialVersionUID = 1L;
    private static final String ALL_SGPAS = "All SGPAs";
    private static final String SGPA_PENDING = "SGPA pending";
    private static final String ALL_RESULTS = "All results";
    private static final String PASSED_ONLY = "Passed";
    private static final String FAILED_ONLY = "Failed";
    private static final String INCOMPLETE_ONLY = "Incomplete";

    private final transient AppContext context;
    private final transient Navigator navigator;
    private final transient ExportController exportController;

    private final StudentTableModel model = new StudentTableModel();
    private final JTable table = new JTable(model);
    private final TableRowSorter<StudentTableModel> sorter = new TableRowSorter<>(model);
    private final JTextField searchField = UiFactory.textField("Search by roll number or name", 22);
    private final JComboBox<String> sgpaFilter = new JComboBox<>(sgpaOptions());
    private final JComboBox<String> resultFilter = new JComboBox<>(
            new String[]{ALL_RESULTS, PASSED_ONLY, FAILED_ONLY, INCOMPLETE_ONLY});
    private final AppButton clearFilters = AppButton.ghost("Clear", IconType.CLOSE);
    private final CardLayout tableCards = new CardLayout();
    private final JPanel tableDeck = new JPanel(tableCards);
    private final JLabel footer = UiFactory.caption(" ");
    private final StudentDetailsPanel detailsPanel;
    /** Columns that are hidden, in this order, as the table gets narrower: date of birth, then percentage. */
    private final java.util.Map<javax.swing.table.TableColumn, Integer> optionalColumns = new java.util.LinkedHashMap<>();
    private boolean updatingFilters;

    public StudentTablePanel(AppContext context, Navigator navigator, ExportController exportController) {
        super(new BorderLayout(0, Theme.GAP));
        this.context = context;
        this.navigator = navigator;
        this.exportController = exportController;
        setBackground(Theme.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(Theme.PAGE_PADDING, Theme.PAGE_PADDING, Theme.PAGE_PADDING, Theme.PAGE_PADDING));

        detailsPanel = new StudentDetailsPanel(navigator::openMarksheet, navigator::openStudentEditor, this::deleteStudent);
        add(buildToolbar(), BorderLayout.NORTH);

        JPanel center = new JPanel(new BorderLayout(Theme.GAP, 0));
        center.setOpaque(false);
        center.add(buildTableCard(), BorderLayout.CENTER);
        center.add(detailsPanel, BorderLayout.EAST);
        add(center, BorderLayout.CENTER);

        Runnable refresh = () -> Pages.refreshIfShowing(this, this::refresh);
        context.getStudentService().addChangeListener(refresh);
        context.getSettingsService().addChangeListener(refresh);
    }

    private JComponent buildToolbar() {
        Card toolbar = new Card(new BorderLayout(12, 0));
        toolbar.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));

        searchField.putClientProperty(UiFactory.LEADING_ICON, new VectorIcon(IconType.SEARCH, 16, Theme.TEXT_SUBTLE));
        searchField.putClientProperty("JTextField.showClearButton", Boolean.TRUE);
        searchField.setToolTipText("Type a roll number (e.g. 7) or part of a name");
        searchField.getAccessibleContext().setAccessibleName("Search students");
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                applyFilter();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                applyFilter();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                applyFilter();
            }
        });
        sgpaFilter.setToolTipText("Show only students in one SGPA range (as displayed, two decimals)");
        sgpaFilter.getAccessibleContext().setAccessibleName("Filter by SGPA");
        sgpaFilter.addActionListener(e -> {
            if (!updatingFilters) {
                applyFilter();
            }
        });
        resultFilter.setToolTipText("Show only passed, failed or incomplete records");
        resultFilter.getAccessibleContext().setAccessibleName("Filter by result");
        resultFilter.addActionListener(e -> applyFilter());
        clearFilters.setToolTipText("Clear search and filters");
        clearFilters.addActionListener(e -> clearAllFilters());

        // Filters wrap onto a second row in narrow windows instead of being cut off.
        JPanel left = new JPanel(new com.gradeflow.ui.components.WrapLayout(FlowLayout.LEFT, 8, 3));
        left.setOpaque(false);
        for (JComponent control : List.of(searchField, sgpaFilter, resultFilter, clearFilters)) {
            left.add(control);
        }
        left.addComponentListener(new java.awt.event.ComponentAdapter() {
            private int lastWidth = -1;

            @Override
            public void componentResized(java.awt.event.ComponentEvent e) {
                if (left.getWidth() != lastWidth) {
                    lastWidth = left.getWidth();
                    SwingUtilities.invokeLater(toolbar::revalidate);
                }
            }
        });
        toolbar.add(left, BorderLayout.CENTER);

        AppButton export = AppButton.secondary("Export CSV", IconType.TABLE);
        export.setToolTipText("Export every student and their results to a CSV spreadsheet");
        export.addActionListener(e -> exportCsv());
        AppButton add = AppButton.primary("Add Student", IconType.PLUS);
        add.addActionListener(e -> navigator.openNewStudentForm());
        toolbar.add(UiFactory.row(FlowLayout.RIGHT, export, add), BorderLayout.EAST);
        return toolbar;
    }

    private JComponent buildTableCard() {
        configureTable();
        Card card = new Card(new BorderLayout());
        card.setBorder(BorderFactory.createEmptyBorder(1, 1, 1, 1));

        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(Theme.SURFACE);
        scroll.getViewport().addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent e) {
                updateResponsiveColumns(scroll.getViewport().getWidth());
            }
        });
        tableDeck.setOpaque(false);
        tableDeck.add(scroll, "table");

        AppButton addFirst = AppButton.primary("Add Student", IconType.PLUS);
        addFirst.addActionListener(e -> navigator.openNewStudentForm());
        AppButton sample = AppButton.secondary("Load Sample Data", IconType.DATABASE);
        sample.setToolTipText("Load a demonstration class of " + context.getSampleDataService().getSampleSize() + " students");
        sample.addActionListener(e -> loadSampleData());
        tableDeck.add(new EmptyStatePanel(IconType.STUDENTS, "No students yet",
                "Student records you add will appear here, with their completed subjects, percentage, SGPA and result.",
                addFirst, sample), "empty");
        AppButton clear = AppButton.secondary("Clear Filters", IconType.CLOSE);
        clear.addActionListener(e -> clearAllFilters());
        tableDeck.add(new EmptyStatePanel(IconType.SEARCH, "No matching students",
                "No student matches the current search and filters.", clear), "nomatch");
        card.add(tableDeck, BorderLayout.CENTER);

        footer.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, Theme.BORDER),
                BorderFactory.createEmptyBorder(9, 14, 9, 14)));
        card.add(footer, BorderLayout.SOUTH);
        return card;
    }

    private void configureTable() {
        table.setRowSorter(sorter);
        table.setRowHeight(38);
        table.setFillsViewportHeight(true);
        table.setShowVerticalLines(false);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getTableHeader().setReorderingAllowed(false);
        table.setFont(Theme.body());
        table.getAccessibleContext().setAccessibleName("Student directory");
        table.setToolTipText("Double-click or press Enter to open the marksheet");

        sorter.setComparator(StudentTableModel.COLUMN_RESULT, Comparator.comparing(v -> ((ResultStatus) v).ordinal()));
        sorter.setSortKeys(List.of(new RowSorter.SortKey(StudentTableModel.COLUMN_ROLL, SortOrder.ASCENDING)));

        TableColumnModel columns = table.getColumnModel();
        columns.getColumn(StudentTableModel.COLUMN_ROLL).setCellRenderer(new PaddedRenderer(SwingConstants.LEFT, null));
        columns.getColumn(StudentTableModel.COLUMN_NAME).setCellRenderer(new PaddedRenderer(SwingConstants.LEFT, null));
        columns.getColumn(StudentTableModel.COLUMN_DATE_OF_BIRTH).setCellRenderer(
                new PaddedRenderer(SwingConstants.LEFT, v -> Formatters.displayDate((LocalDate) v)));
        columns.getColumn(StudentTableModel.COLUMN_COMPLETED).setCellRenderer(new PaddedRenderer(SwingConstants.LEFT,
                v -> v + " of " + context.getSettingsService().getSettings().getSubjects().size()));
        columns.getColumn(StudentTableModel.COLUMN_PERCENTAGE).setCellRenderer(
                new PaddedRenderer(SwingConstants.RIGHT, v -> Formatters.percent((Double) v)));
        columns.getColumn(StudentTableModel.COLUMN_SGPA).setCellRenderer(
                new PaddedRenderer(SwingConstants.RIGHT, v -> ((Sgpa) v).format()));
        columns.getColumn(StudentTableModel.COLUMN_RESULT).setCellRenderer(new ResultBadgeRenderer());
        int[] widths = {70, 200, 116, 90, 100, 86, 128};
        int[] minimums = {50, 100, 96, 70, 84, 78, 120};
        for (int i = 0; i < widths.length; i++) {
            columns.getColumn(i).setPreferredWidth(widths[i]);
            columns.getColumn(i).setMinWidth(minimums[i]);
        }
        optionalColumns.put(columns.getColumn(StudentTableModel.COLUMN_DATE_OF_BIRTH), 720);
        optionalColumns.put(columns.getColumn(StudentTableModel.COLUMN_PERCENTAGE), 560);

        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateDetails();
            }
        });
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && table.rowAtPoint(e.getPoint()) >= 0) {
                    selectedRoll().ifPresent(navigator::openMarksheet);
                }
            }

            @Override
            public void mousePressed(MouseEvent e) {
                maybeShowPopup(e);
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                maybeShowPopup(e);
            }
        });
        table.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "open-marksheet");
        table.getActionMap().put("open-marksheet", new AbstractAction() {
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(ActionEvent e) {
                selectedRoll().ifPresent(navigator::openMarksheet);
            }
        });
        table.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), "delete-student");
        table.getActionMap().put("delete-student", new AbstractAction() {
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(ActionEvent e) {
                selectedRoll().ifPresent(StudentTablePanel.this::deleteStudent);
            }
        });
    }

    /**
     * Hides optional columns when the table is narrow, so names, SGPA and results
     * stay readable; they come back, in their original position, when there is room.
     */
    private void updateResponsiveColumns(int width) {
        if (width <= 0) {
            return;
        }
        TableColumnModel columns = table.getColumnModel();
        boolean changed = false;
        for (java.util.Map.Entry<javax.swing.table.TableColumn, Integer> entry : optionalColumns.entrySet()) {
            javax.swing.table.TableColumn column = entry.getKey();
            boolean shown = java.util.Collections.list(columns.getColumns()).contains(column);
            boolean wanted = width >= entry.getValue();
            if (shown && !wanted) {
                columns.removeColumn(column);
                changed = true;
            } else if (!shown && wanted) {
                columns.addColumn(column);
                changed = true;
            }
        }
        if (changed) {
            // Restore model order (added columns are appended at the end).
            for (int target = 0; target < columns.getColumnCount(); target++) {
                int smallest = target;
                for (int i = target + 1; i < columns.getColumnCount(); i++) {
                    if (columns.getColumn(i).getModelIndex() < columns.getColumn(smallest).getModelIndex()) {
                        smallest = i;
                    }
                }
                if (smallest != target) {
                    columns.moveColumn(smallest, target);
                }
            }
        }
    }

    private static String[] sgpaOptions() {
        List<String> options = new java.util.ArrayList<>();
        options.add(ALL_SGPAS);
        List<String> bands = new java.util.ArrayList<>(StatisticsService.sgpaBandLabels());
        java.util.Collections.reverse(bands); // highest range first
        options.addAll(bands);
        options.add(SGPA_PENDING);
        return options.toArray(String[]::new);
    }

    private void maybeShowPopup(MouseEvent e) {
        if (!e.isPopupTrigger()) {
            return;
        }
        int viewRow = table.rowAtPoint(e.getPoint());
        if (viewRow < 0) {
            return;
        }
        table.setRowSelectionInterval(viewRow, viewRow);
        int roll = model.getRow(table.convertRowIndexToModel(viewRow)).getRollNumber();
        JPopupMenu menu = new JPopupMenu();
        JMenuItem view = new JMenuItem("View marksheet", new VectorIcon(IconType.MARKSHEET, 16, Theme.TEXT_MUTED));
        view.addActionListener(a -> navigator.openMarksheet(roll));
        JMenuItem edit = new JMenuItem("Edit student", new VectorIcon(IconType.EDIT, 16, Theme.TEXT_MUTED));
        edit.addActionListener(a -> navigator.openStudentEditor(roll));
        JMenuItem delete = new JMenuItem("Delete student", new VectorIcon(IconType.DELETE, 16, Theme.DANGER));
        delete.addActionListener(a -> deleteStudent(roll));
        menu.add(view);
        menu.add(edit);
        menu.addSeparator();
        menu.add(delete);
        menu.show(table, e.getX(), e.getY());
    }

    // ------------------------------------------------------------------ AppPage

    @Override
    public PageId getPageId() {
        return PageId.STUDENTS;
    }

    @Override
    public String getTitle() {
        return "Students";
    }

    @Override
    public String getSubtitle() {
        return "Search, sort and filter student records; select a row for details";
    }

    @Override
    public JComponent getComponent() {
        return this;
    }

    @Override
    public void onShow() {
        refresh();
    }

    /** Selects (and reveals) one student, clearing filters if they would hide the row. */
    public void selectStudent(int rollNumber) {
        refresh();
        int modelRow = model.indexOfRoll(rollNumber);
        if (modelRow < 0) {
            return;
        }
        if (table.convertRowIndexToView(modelRow) < 0) {
            clearAllFilters();
        }
        int viewRow = table.convertRowIndexToView(modelRow);
        if (viewRow >= 0) {
            table.setRowSelectionInterval(viewRow, viewRow);
            table.scrollRectToVisible(table.getCellRect(viewRow, 0, true));
            table.requestFocusInWindow();
        }
    }

    // ------------------------------------------------------------------ behaviour

    private void refresh() {
        Integer selected = selectedRoll().orElse(null);
        model.setRows(context.getMarksheetService().getAllResults());
        applyFilter();
        if (selected != null) {
            int modelRow = model.indexOfRoll(selected);
            int viewRow = modelRow < 0 ? -1 : table.convertRowIndexToView(modelRow);
            if (viewRow >= 0) {
                table.setRowSelectionInterval(viewRow, viewRow);
            }
        }
        updateDetails();
    }

    private void applyFilter() {
        String query = searchField.getText();
        Object band = sgpaFilter.getSelectedItem();
        String bandValue = band == null || ALL_SGPAS.equals(band) ? null : band.toString();
        Object result = resultFilter.getSelectedItem();
        ResultStatus status = PASSED_ONLY.equals(result) ? ResultStatus.PASS
                : FAILED_ONLY.equals(result) ? ResultStatus.FAIL
                : INCOMPLETE_ONLY.equals(result) ? ResultStatus.INCOMPLETE : null;
        sorter.setRowFilter(new RowFilter<StudentTableModel, Integer>() {
            @Override
            public boolean include(Entry<? extends StudentTableModel, ? extends Integer> entry) {
                StudentResult row = model.getRow(entry.getIdentifier());
                return StudentService.matchesQuery(row.getStudent(), query)
                        && matchesSgpaBand(row, bandValue)
                        && (status == null || status == row.getStatus());
            }
        });
        boolean filtering = !query.isBlank() || bandValue != null || status != null;
        clearFilters.setEnabled(filtering);
        int shown = table.getRowCount();
        int total = model.getRowCount();
        tableCards.show(tableDeck, total == 0 ? "empty" : shown == 0 ? "nomatch" : "table");
        footer.setText(total == 0 ? "No records" : "Showing " + shown + " of " + Formatters.plural(total, "student", "students")
                + (filtering ? " (filtered)" : "") + "   \u00B7   Double-click a row or press Enter to open the marksheet");
        if (selectedRoll().isEmpty()) {
            updateDetails();
        }
    }

    private static boolean matchesSgpaBand(StudentResult row, String band) {
        if (band == null) {
            return true;
        }
        if (SGPA_PENDING.equals(band)) {
            return row.getSgpa().isEmpty();
        }
        return row.getSgpa().map(sgpa -> band.equals(StatisticsService.sgpaBandOf(sgpa))).orElse(false);
    }

    private void clearAllFilters() {
        searchField.setText("");
        updatingFilters = true;
        sgpaFilter.setSelectedItem(ALL_SGPAS);
        updatingFilters = false;
        resultFilter.setSelectedItem(ALL_RESULTS);
        applyFilter();
    }

    private java.util.Optional<Integer> selectedRoll() {
        int viewRow = table.getSelectedRow();
        if (viewRow < 0) {
            return java.util.Optional.empty();
        }
        return java.util.Optional.of(model.getRow(table.convertRowIndexToModel(viewRow)).getRollNumber());
    }

    private void updateDetails() {
        java.util.Optional<Integer> roll = selectedRoll();
        if (roll.isEmpty()) {
            detailsPanel.clear();
            return;
        }
        int modelRow = model.indexOfRoll(roll.get());
        GradingPolicy policy = context.getSettingsService().getSettings().getGradingPolicy();
        detailsPanel.show(model.getRow(modelRow), policy);
    }

    private void deleteStudent(int rollNumber) {
        StudentResult row = model.getRows().stream()
                .filter(r -> r.getRollNumber() == rollNumber).findFirst().orElse(null);
        if (row == null) {
            return;
        }
        boolean confirmed = Dialogs.confirm(navigator.getFrame(), "Delete student?",
                "Delete " + row.getName() + " (Roll " + rollNumber + ")?\n\n"
                        + "This permanently removes the student and all of their marks. "
                        + "Roll number " + rollNumber + " will not be given to anyone else.",
                "Delete Student", true);
        if (!confirmed) {
            navigator.showInfo("Deletion cancelled. " + row.getName() + " was not changed.");
            return;
        }
        try {
            context.getStudentService().deleteStudent(rollNumber);
            navigator.showSuccess("Deleted " + row.getName() + " (Roll " + rollNumber + ").");
        } catch (StudentNotFoundException e) {
            refresh();
            navigator.showError("Student not found", e);
        } catch (DataAccessException e) {
            navigator.showError("Could not delete student", e);
        }
    }

    private void loadSampleData() {
        try {
            int count = context.getSampleDataService().loadSampleData(false).size();
            navigator.showSuccess("Loaded " + count + " sample students.");
        } catch (com.gradeflow.exception.GradeFlowException e) {
            navigator.showError("Sample data could not be loaded", e);
        } catch (IllegalStateException e) {
            navigator.showInfo("Records already exist. Use Settings to replace them with sample data.");
        }
    }

    private void exportCsv() {
        ResultsReport report = context.getMarksheetService().createResultsReport();
        if (report.getResults().isEmpty()) {
            Dialogs.info(navigator.getFrame(), "Nothing to export", "There are no student records to export yet.");
            return;
        }
        exportController.export(navigator.getFrame(), context.getCsvExportService(), report,
                "GradeFlow_Results_" + report.getClassName() + "_" + report.getAcademicYear(),
                "results for " + Formatters.plural(report.getResults().size(), "student", "students") + " as CSV");
    }

    /** Text cell with comfortable padding and optional formatting. */
    private static final class PaddedRenderer extends DefaultTableCellRenderer {
        private static final long serialVersionUID = 1L;
        private final transient java.util.function.Function<Object, String> formatter;

        PaddedRenderer(int alignment, java.util.function.Function<Object, String> formatter) {
            this.formatter = formatter;
            setHorizontalAlignment(alignment);
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                                                       boolean hasFocus, int row, int column) {
            int modelColumn = table.convertColumnIndexToModel(column);
            boolean pending = value == null && (modelColumn == StudentTableModel.COLUMN_PERCENTAGE
                    || modelColumn == StudentTableModel.COLUMN_SGPA);
            Object shown = pending ? AcademicResult.PENDING
                    : value != null && formatter != null ? formatter.apply(value) : value;
            super.getTableCellRendererComponent(table, shown, isSelected, false, row, column);
            setBorder(BorderFactory.createEmptyBorder(0, 14, 0, 14));
            if (modelColumn == StudentTableModel.COLUMN_NAME || modelColumn == StudentTableModel.COLUMN_SGPA) {
                setFont(Theme.font(13.5f, java.awt.Font.BOLD));
            } else {
                setFont(Theme.body());
            }
            if (pending) {
                setFont(Theme.font(12.5f, java.awt.Font.ITALIC));
            }
            setForeground(pending ? Theme.WARNING
                    : modelColumn == StudentTableModel.COLUMN_ROLL ? Theme.TEXT_MUTED : Theme.TEXT);
            return this;
        }
    }
}
