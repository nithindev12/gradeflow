package com.gradeflow.ui.panels;

import com.gradeflow.AppContext;
import com.gradeflow.config.AppSettings;
import com.gradeflow.model.Marksheet;
import com.gradeflow.model.StudentResult;
import com.gradeflow.service.StudentService;
import com.gradeflow.ui.AppPage;
import com.gradeflow.ui.ExportController;
import com.gradeflow.ui.Navigator;
import com.gradeflow.ui.PageId;
import com.gradeflow.ui.PrintController;
import com.gradeflow.ui.components.AppButton;
import com.gradeflow.ui.components.Card;
import com.gradeflow.ui.components.EmptyStatePanel;
import com.gradeflow.ui.components.IconType;
import com.gradeflow.ui.components.MarksheetPreview;
import com.gradeflow.ui.components.UiFactory;
import com.gradeflow.ui.components.VectorIcon;
import com.gradeflow.ui.dialogs.Dialogs;
import com.gradeflow.ui.theme.Theme;
import com.gradeflow.util.Formatters;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Marksheet preview with student search, printing and PDF export. The preview,
 * the printout and the PDF are all drawn from the same {@link Marksheet}.
 */
public class MarksheetPanel extends JPanel implements AppPage {

    private static final long serialVersionUID = 1L;

    private final transient AppContext context;
    private final transient Navigator navigator;
    private final transient ExportController exportController;
    private final transient PrintController printController;

    private final DefaultListModel<StudentResult> listModel = new DefaultListModel<>();
    private final JList<StudentResult> studentList = new JList<>(listModel);
    private final JTextField searchField = UiFactory.textField("Search roll number or name", 16);
    private final JLabel listCount = UiFactory.caption(" ");
    private final MarksheetPreview preview = new MarksheetPreview();
    private final JLabel previewTitle = UiFactory.label("Marksheet", Theme.heading(), Theme.TEXT);
    private final JLabel previewCaption = UiFactory.caption(" ");
    private final AppButton printButton = AppButton.secondary("Print", IconType.PRINT);
    private final AppButton exportButton = AppButton.primary("Export PDF", IconType.DOWNLOAD);
    private final AppButton exportAllButton = AppButton.secondary("Export All", IconType.MARKSHEET);
    private final CardLayout deckLayout = new CardLayout();
    private final JPanel deck = new JPanel(deckLayout);
    private Integer pendingSelection;
    private boolean updatingList;

    public MarksheetPanel(AppContext context, Navigator navigator, ExportController exportController,
                          PrintController printController) {
        super(new BorderLayout(Theme.GAP, 0));
        this.context = context;
        this.navigator = navigator;
        this.exportController = exportController;
        this.printController = printController;
        setBackground(Theme.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(Theme.PAGE_PADDING, Theme.PAGE_PADDING, Theme.PAGE_PADDING, Theme.PAGE_PADDING));

        add(buildStudentPicker(), BorderLayout.WEST);
        add(buildPreviewArea(), BorderLayout.CENTER);

        Runnable refresh = () -> Pages.refreshIfShowing(this, this::refresh);
        context.getStudentService().addChangeListener(refresh);
        context.getSettingsService().addChangeListener(refresh);

        int mask = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_P, mask), "print");
        getActionMap().put("print", new AbstractAction() {
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(ActionEvent e) {
                if (isShowing()) {
                    printSelected();
                }
            }
        });
    }

    private JComponent buildStudentPicker() {
        Card card = new Card(new BorderLayout(0, 10));
        card.setPreferredSize(new Dimension(270, 400));
        card.add(UiFactory.cardHeader("Students", listCount), BorderLayout.NORTH);

        searchField.putClientProperty(UiFactory.LEADING_ICON, new VectorIcon(IconType.SEARCH, 16, Theme.TEXT_SUBTLE));
        searchField.getAccessibleContext().setAccessibleName("Search students for a marksheet");
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                refresh();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                refresh();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                refresh();
            }
        });

        studentList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        studentList.setCellRenderer(new StudentCellRenderer());
        studentList.setFixedCellHeight(54);
        studentList.getAccessibleContext().setAccessibleName("Students");
        studentList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && !updatingList) {
                updatePreview();
            }
        });
        JScrollPane scroll = new JScrollPane(studentList);
        scroll.setBorder(BorderFactory.createLineBorder(Theme.BORDER));

        JPanel center = new JPanel(new BorderLayout(0, 10));
        center.setOpaque(false);
        center.add(searchField, BorderLayout.NORTH);
        center.add(scroll, BorderLayout.CENTER);
        card.add(center, BorderLayout.CENTER);
        return card;
    }

    private JComponent buildPreviewArea() {
        Card card = new Card(new BorderLayout());
        card.setBorder(BorderFactory.createEmptyBorder(1, 1, 1, 1));

        JPanel toolbar = new JPanel(new BorderLayout(12, 0));
        toolbar.setOpaque(false);
        toolbar.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER),
                BorderFactory.createEmptyBorder(12, 14, 12, 14)));
        AppButton back = AppButton.ghost("Back", IconType.BACK);
        back.setToolTipText("Return to the previous page");
        back.addActionListener(e -> navigator.goBack());
        toolbar.add(back, BorderLayout.WEST);
        toolbar.add(UiFactory.stack(previewTitle, previewCaption), BorderLayout.CENTER);

        printButton.setToolTipText("Print this marksheet (Ctrl+P)");
        printButton.addActionListener(e -> printSelected());
        exportButton.setToolTipText("Save this marksheet as a one-page PDF");
        exportButton.addActionListener(e -> exportSelected());
        exportAllButton.setToolTipText("Save every student's marksheet in one PDF, one page per student");
        exportAllButton.addActionListener(e -> exportAll());
        toolbar.add(UiFactory.row(FlowLayout.RIGHT, exportAllButton, printButton, exportButton), BorderLayout.EAST);
        card.add(toolbar, BorderLayout.NORTH);

        JScrollPane previewScroll = new JScrollPane(preview);
        previewScroll.setBorder(BorderFactory.createEmptyBorder());
        previewScroll.getVerticalScrollBar().setUnitIncrement(24);
        previewScroll.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        deck.setOpaque(false);
        deck.add(previewScroll, "preview");

        AppButton add = AppButton.primary("Add Student", IconType.PLUS);
        add.addActionListener(e -> navigator.openNewStudentForm());
        deck.add(new EmptyStatePanel(IconType.MARKSHEET, "No marksheets yet",
                "Marksheets are generated automatically from student records. Add a student to create the first one.",
                add), "no-records");
        deck.add(new EmptyStatePanel(IconType.SEARCH, "Select a student",
                "Choose a student on the left to preview, print or export their marksheet."), "no-selection");
        card.add(deck, BorderLayout.CENTER);
        return card;
    }

    // ------------------------------------------------------------------ AppPage

    @Override
    public PageId getPageId() {
        return PageId.MARKSHEETS;
    }

    @Override
    public String getTitle() {
        return "Marksheets";
    }

    @Override
    public String getSubtitle() {
        return "Preview, print and export report cards";
    }

    @Override
    public JComponent getComponent() {
        return this;
    }

    @Override
    public void onShow() {
        refresh();
    }

    /** Shows the given student's marksheet (applied immediately, or when the page is shown). */
    public void selectStudent(int rollNumber) {
        pendingSelection = rollNumber;
        if (!searchField.getText().isEmpty()) {
            searchField.setText("");
        }
        if (isShowing()) {
            refresh();
        }
    }

    // ------------------------------------------------------------------ behaviour

    private void refresh() {
        List<StudentResult> all = context.getMarksheetService().getAllResults();
        String query = searchField.getText();
        List<StudentResult> shown = all.stream()
                .filter(r -> StudentService.matchesQuery(r.getStudent(), query))
                .collect(Collectors.toList());
        int wanted = pendingSelection != null ? pendingSelection
                : studentList.getSelectedValue() != null ? studentList.getSelectedValue().getRollNumber() : -1;
        pendingSelection = null;

        updatingList = true;
        try {
            listModel.clear();
            shown.forEach(listModel::addElement);
            int index = -1;
            for (int i = 0; i < shown.size(); i++) {
                if (shown.get(i).getRollNumber() == wanted) {
                    index = i;
                }
            }
            if (index < 0 && !shown.isEmpty() && query.isBlank()) {
                index = 0;
            }
            if (index >= 0) {
                studentList.setSelectedIndex(index);
                studentList.ensureIndexIsVisible(index);
            }
        } finally {
            updatingList = false;
        }
        listCount.setText(query.isBlank() ? Formatters.plural(all.size(), "student", "students")
                : shown.size() + " of " + all.size());
        updatePreview();
    }

    private void updatePreview() {
        StudentResult selected = studentList.getSelectedValue();
        boolean hasRecords = context.getStudentService().count() > 0;
        exportAllButton.setEnabled(hasRecords);
        printButton.setEnabled(selected != null);
        exportButton.setEnabled(selected != null);
        if (selected == null) {
            preview.setMarksheet(null);
            previewTitle.setText("Marksheet");
            previewCaption.setText(hasRecords ? "No student selected" : "No student records yet");
            deckLayout.show(deck, hasRecords ? "no-selection" : "no-records");
            return;
        }
        Marksheet marksheet = context.getMarksheetService().toMarksheet(selected);
        preview.setMarksheet(marksheet);
        previewTitle.setText(selected.getName());
        previewCaption.setText("Roll " + selected.getRollNumber() + "  \u00B7  SGPA "
                + selected.getResult().getSgpaDisplay() + "  \u00B7  " + selected.getStatus().name()
                + "  \u00B7  Issued " + Formatters.displayDate(marksheet.getIssueDate()));
        deckLayout.show(deck, "preview");
    }

    private Marksheet currentMarksheet() {
        return preview.getMarksheet();
    }

    private void printSelected() {
        Marksheet marksheet = currentMarksheet();
        if (marksheet == null) {
            Dialogs.info(navigator.getFrame(), "Nothing to print", "Select a student first.");
            return;
        }
        printController.print(navigator.getFrame(), List.of(marksheet), "Marksheet - " + marksheet.getStudent().getName());
    }

    private void exportSelected() {
        Marksheet marksheet = currentMarksheet();
        if (marksheet == null) {
            Dialogs.info(navigator.getFrame(), "Nothing to export", "Select a student first.");
            return;
        }
        String name = "Marksheet_Roll" + marksheet.getStudent().getRollNumber() + "_" + marksheet.getStudent().getName();
        exportController.export(navigator.getFrame(), context.getPdfExportService(), List.of(marksheet), name,
                "the marksheet for " + marksheet.getStudent().getName());
    }

    private void exportAll() {
        List<Marksheet> marksheets = context.getMarksheetService().createAllMarksheets();
        if (marksheets.isEmpty()) {
            Dialogs.info(navigator.getFrame(), "Nothing to export", "There are no student records yet.");
            return;
        }
        AppSettings settings = context.getSettingsService().getSettings();
        exportController.export(navigator.getFrame(), context.getPdfExportService(), marksheets,
                "Marksheets_" + settings.getClassName() + "_" + settings.getAcademicYear(),
                Formatters.plural(marksheets.size(), "marksheet", "marksheets") + " as one PDF");
    }

    /** List row: name, roll number, SGPA and result. */
    private final class StudentCellRenderer extends JPanel implements ListCellRenderer<StudentResult> {
        private static final long serialVersionUID = 1L;
        private final JLabel name = UiFactory.label(" ", Theme.font(13.5f, Font.BOLD), Theme.TEXT);
        private final JLabel detail = UiFactory.caption(" ");

        StudentCellRenderer() {
            super(new BorderLayout());
            setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
            add(UiFactory.stack(name, UiFactory.vgap(2), detail), BorderLayout.CENTER);
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends StudentResult> list, StudentResult value,
                                                      int index, boolean isSelected, boolean cellHasFocus) {
            name.setText(value.getName());
            detail.setText(value.isComplete()
                    ? "Roll " + value.getRollNumber() + "  \u00B7  SGPA " + value.getResult().getSgpaDisplay()
                    + "  \u00B7  " + value.getStatus().name()
                    : "Roll " + value.getRollNumber() + "  \u00B7  Incomplete (" + value.getResult().getCompletionDisplay()
                    + ")");
            detail.setForeground(switch (value.getStatus()) {
                case PASS -> Theme.TEXT_SUBTLE;
                case FAIL -> Theme.DANGER;
                case INCOMPLETE -> Theme.WARNING;
            });
            setBackground(isSelected ? Theme.PRIMARY_SOFT : Theme.SURFACE);
            setOpaque(true);
            getAccessibleContext().setAccessibleName(value.getName() + ", roll " + value.getRollNumber()
                    + ", SGPA " + value.getResult().getSgpaDisplay() + ", " + value.getStatus().getDisplayName());
            return this;
        }
    }
}
