package com.gradeflow.ui;

import com.gradeflow.AppContext;
import com.gradeflow.config.AppSettings;
import com.gradeflow.exception.GradeFlowException;
import com.gradeflow.model.Student;
import com.gradeflow.ui.components.Toast;
import com.gradeflow.ui.dialogs.Dialogs;
import com.gradeflow.ui.panels.AnalyticsPanel;
import com.gradeflow.ui.panels.DashboardPanel;
import com.gradeflow.ui.panels.MarksheetPanel;
import com.gradeflow.ui.panels.SettingsPanel;
import com.gradeflow.ui.panels.StudentFormPanel;
import com.gradeflow.ui.panels.StudentTablePanel;
import com.gradeflow.ui.theme.Theme;

import javax.swing.AbstractAction;
import javax.swing.ActionMap;
import javax.swing.InputMap;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.Image;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * The application window: sidebar, header, page area (a {@link CardLayout}) and
 * status bar. It owns navigation between pages and user feedback, and knows
 * pages only through the {@link AppPage} interface.
 */
public class MainFrame extends JFrame implements Navigator {

    private static final long serialVersionUID = 1L;
    private static final Logger LOG = Logger.getLogger(MainFrame.class.getName());
    private static final int HISTORY_LIMIT = 20;

    private final transient AppContext context;
    private final CardLayout cards = new CardLayout();
    private final JPanel content = new JPanel(cards);
    private final Map<PageId, AppPage> pages = new EnumMap<>(PageId.class);
    private final Deque<PageId> history = new ArrayDeque<>();
    private final Sidebar sidebar;
    private final HeaderBar header;
    private final StatusBar statusBar = new StatusBar();
    private final StudentFormPanel formPanel;
    private final StudentTablePanel tablePanel;
    private final MarksheetPanel marksheetPanel;
    private PageId current;

    public MainFrame(AppContext context) {
        super("GradeFlow \u2014 Semester Grade Management System");
        this.context = context;

        int menuMask = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        String shortcutPrefix = menuMask == InputEvent.META_DOWN_MASK ? "\u2318" : "Ctrl+";
        ExportController exportController = new ExportController(this, context.getActivityLog());
        PrintController printController = new PrintController(this, context.getActivityLog());

        sidebar = new Sidebar(this::navigateTo, shortcutPrefix);
        header = new HeaderBar(this::openNewStudentForm);
        tablePanel = new StudentTablePanel(context, this, exportController);
        formPanel = new StudentFormPanel(context, this);
        marksheetPanel = new MarksheetPanel(context, this, exportController, printController);

        List<AppPage> allPages = List.of(
                new DashboardPanel(context, this),
                tablePanel,
                formPanel,
                marksheetPanel,
                new AnalyticsPanel(context, this),
                new SettingsPanel(context, this, exportController));
        content.setBackground(Theme.BACKGROUND);
        for (AppPage page : allPages) {
            pages.put(page.getPageId(), page);
            content.add(page.getComponent(), page.getPageId().name());
        }

        JPanel main = new JPanel(new BorderLayout());
        main.add(header, BorderLayout.NORTH);
        main.add(content, BorderLayout.CENTER);
        main.add(statusBar, BorderLayout.SOUTH);
        JPanel root = new JPanel(new BorderLayout());
        root.add(sidebar, BorderLayout.WEST);
        root.add(main, BorderLayout.CENTER);
        setContentPane(root);

        context.getSettingsService().addChangeListener(this::applySettings);
        context.getStudentService().addChangeListener(this::updateRecordInfo);
        applySettings();
        updateRecordInfo();
        installShortcuts(menuMask);

        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                requestExit();
            }
        });
        setIconImages(createWindowIcons());
        setMinimumSize(new Dimension(1100, 700));
        Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        setSize(Math.min(1400, screen.width - 40), Math.min(880, screen.height - 40));
        setLocationRelativeTo(null);

        show(PageId.DASHBOARD);
        int count = context.getStudentService().count();
        statusBar.setMessage("Loaded " + (count == 1 ? "1 student" : count + " students") + ".", StatusBar.Kind.INFO);
    }

    // ------------------------------------------------------------------ Navigator

    @Override
    public void navigateTo(PageId target) {
        if (target == PageId.ADD_STUDENT) {
            openNewStudentForm();
            return;
        }
        if (target == current) {
            pages.get(target).onShow();
            return;
        }
        if (!leaveCurrentPage()) {
            return;
        }
        remember(current);
        show(target);
    }

    @Override
    public void openNewStudentForm() {
        if (!leaveCurrentPage()) {
            return;
        }
        formPanel.startCreate();
        if (current != PageId.ADD_STUDENT) {
            remember(current);
            show(PageId.ADD_STUDENT);
        } else {
            refreshHeader();
        }
    }

    @Override
    public void openStudentEditor(int rollNumber) {
        Optional<Student> student = context.getStudentService().findStudent(rollNumber);
        if (student.isEmpty()) {
            showError("Student not found", new com.gradeflow.exception.StudentNotFoundException(rollNumber));
            return;
        }
        if (!leaveCurrentPage()) {
            return;
        }
        formPanel.startEdit(student.get());
        if (current != PageId.ADD_STUDENT) {
            remember(current);
            show(PageId.ADD_STUDENT);
        } else {
            refreshHeader();
        }
    }

    @Override
    public void openMarksheet(int rollNumber) {
        if (current != PageId.MARKSHEETS && !leaveCurrentPage()) {
            return;
        }
        marksheetPanel.selectStudent(rollNumber);
        if (current != PageId.MARKSHEETS) {
            remember(current);
            show(PageId.MARKSHEETS);
        }
    }

    @Override
    public void showInDirectory(int rollNumber) {
        if (current != PageId.STUDENTS && !leaveCurrentPage()) {
            return;
        }
        if (current != PageId.STUDENTS) {
            remember(current);
            show(PageId.STUDENTS);
        }
        tablePanel.selectStudent(rollNumber);
    }

    @Override
    public void goBack() {
        if (!leaveCurrentPage()) {
            return;
        }
        PageId target = PageId.DASHBOARD;
        while (!history.isEmpty()) {
            PageId candidate = history.pop();
            if (candidate != current && candidate != PageId.ADD_STUDENT) {
                target = candidate;
                break;
            }
        }
        show(target);
    }

    @Override
    public void refreshHeader() {
        AppPage page = pages.get(current);
        if (page != null) {
            header.setPage(page.getTitle(), page.getSubtitle(), current != PageId.ADD_STUDENT);
        }
    }

    @Override
    public void showSuccess(String message) {
        Toast.show(getRootPane(), message, Toast.Kind.SUCCESS);
        statusBar.setMessage(message, StatusBar.Kind.SUCCESS);
    }

    @Override
    public void showInfo(String message) {
        Toast.show(getRootPane(), message, Toast.Kind.INFO);
        statusBar.setMessage(message, StatusBar.Kind.INFO);
    }

    @Override
    public void showError(String title, GradeFlowException error) {
        LOG.log(Level.WARNING, title + ": " + error.getMessage(), error.getCause() != null ? error.getCause() : error);
        statusBar.setMessage(title + ": " + error.getMessage().split("\n")[0], StatusBar.Kind.ERROR);
        Dialogs.error(this, title, error.getMessage());
    }

    @Override
    public JFrame getFrame() {
        return this;
    }

    // ------------------------------------------------------------------ internals

    private boolean leaveCurrentPage() {
        if (current == null || pages.get(current).confirmLeave()) {
            return true;
        }
        sidebar.setSelected(current);
        return false;
    }

    private void remember(PageId page) {
        if (page != null) {
            history.push(page);
            while (history.size() > HISTORY_LIMIT) {
                history.removeLast();
            }
        }
    }

    private void show(PageId page) {
        cards.show(content, page.name());
        current = page;
        sidebar.setSelected(page);
        refreshHeader();
        pages.get(page).onShow();
    }

    private void applySettings() {
        AppSettings settings = context.getSettingsService().getSettings();
        sidebar.setInstitution(settings);
        header.setContext(settings.getClassName() + "  \u00B7  " + settings.getAcademicYear());
        refreshHeader();
    }

    private void updateRecordInfo() {
        statusBar.setRecordInfo(context.getStudentService().count(), context.getStudentService().describeLocation());
    }

    private void requestExit() {
        if (!leaveCurrentPage()) {
            return;
        }
        LOG.info("GradeFlow closed by the user");
        dispose();
        System.exit(0);
    }

    private void installShortcuts(int menuMask) {
        InputMap inputs = getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        ActionMap actions = getRootPane().getActionMap();
        PageId[] all = PageId.values();
        for (int i = 0; i < all.length; i++) {
            PageId page = all[i];
            String key = "navigate-" + page.name();
            inputs.put(KeyStroke.getKeyStroke(KeyEvent.VK_1 + i, menuMask), key);
            actions.put(key, action(() -> navigateTo(page)));
        }
        inputs.put(KeyStroke.getKeyStroke(KeyEvent.VK_N, menuMask), "new-student");
        actions.put("new-student", action(this::openNewStudentForm));
    }

    private static AbstractAction action(Runnable runnable) {
        return new AbstractAction() {
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(ActionEvent e) {
                runnable.run();
            }
        };
    }

    private static List<Image> createWindowIcons() {
        List<Image> icons = new ArrayList<>();
        for (int size : new int[]{16, 24, 32, 48, 64, 128}) {
            BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = image.createGraphics();
            new Sidebar.LogoIcon(size).paintIcon(null, g, 0, 0);
            g.dispose();
            icons.add(image);
        }
        return icons;
    }
}
