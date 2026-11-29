package com.gradeflow.ui.panels;

import com.gradeflow.AppContext;
import com.gradeflow.config.AppSettings;
import com.gradeflow.config.GradingPolicy;
import com.gradeflow.model.ResultStatus;
import com.gradeflow.model.Sgpa;
import com.gradeflow.model.Subject;
import com.gradeflow.model.Student;
import com.gradeflow.model.StudentResult;
import com.gradeflow.service.ClassStatistics;
import com.gradeflow.service.RankedResult;
import com.gradeflow.service.SgpaBand;
import com.gradeflow.service.SubjectStatistic;
import com.gradeflow.ui.AppPage;
import com.gradeflow.ui.Navigator;
import com.gradeflow.ui.PageId;
import com.gradeflow.ui.components.BarChartPanel;
import com.gradeflow.ui.components.Card;
import com.gradeflow.ui.components.DonutChartPanel;
import com.gradeflow.ui.components.IconType;
import com.gradeflow.ui.components.ListTableModel;
import com.gradeflow.ui.components.ListTableModel.Column;
import com.gradeflow.ui.components.ResultBadgeRenderer;
import com.gradeflow.ui.components.StatCard;
import com.gradeflow.ui.components.UiFactory;
import com.gradeflow.ui.theme.Theme;
import com.gradeflow.util.Formatters;
import com.gradeflow.util.TextUtils;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Class-level insights from live data: SGPA figures, grade, SGPA and result
 * distributions, subject statistics, the full SGPA leaderboard and the records
 * that are still incomplete. Incomplete records are never ranked or averaged.
 */
public class AnalyticsPanel extends JPanel implements AppPage {

    private static final long serialVersionUID = 1L;
    private static final String NONE = "\u2014";

    private final transient AppContext context;
    private final transient Navigator navigator;

    private final StatCard averageCard = new StatCard("Class average SGPA", IconType.TRENDING_UP, new Color(0x7C3AED));
    private final StatCard highestCard = new StatCard("Highest SGPA", IconType.AWARD, new Color(0xB45309));
    private final StatCard lowestCard = new StatCard("Lowest SGPA", IconType.ALERT, new Color(0x0E7490));
    private final StatCard passCard = new StatCard("Pass rate (complete records)", IconType.PERCENT, Theme.SUCCESS);
    private final BarChartPanel gradeChart = new BarChartPanel("Grade distribution",
            "Letter grades across all entered subject marks");
    private final DonutChartPanel resultChart = new DonutChartPanel("Overall results",
            "Pass, fail and incomplete records");
    private final BarChartPanel sgpaChart = new BarChartPanel("SGPA distribution", "Complete records per SGPA range");
    private final BarChartPanel subjectChart = new BarChartPanel("Average marks by subject", " ");

    private final ListTableModel<RankedResult> leaderboardModel = new ListTableModel<>(List.of(
            new Column<RankedResult>("Rank", Integer.class, RankedResult::rank),
            new Column<RankedResult>("Roll No.", Integer.class, r -> r.result().getRollNumber()),
            new Column<RankedResult>("Student", String.class, r -> r.result().getName()),
            new Column<RankedResult>("Percentage", String.class, r -> r.result().getResult().getPercentageDisplay()),
            new Column<RankedResult>("SGPA", String.class, r -> r.sgpa().format()),
            new Column<RankedResult>("Result", ResultStatus.class, r -> r.result().getStatus())));
    private final ListTableModel<StudentResult> pendingModel = new ListTableModel<>(List.of(
            new Column<StudentResult>("Roll No.", Integer.class, StudentResult::getRollNumber),
            new Column<StudentResult>("Student", String.class, StudentResult::getName),
            new Column<StudentResult>("Completed", String.class, r -> r.getResult().getCompletionDisplay()),
            new Column<StudentResult>("Marks pending for", String.class, r -> r.getResult().getPendingSubjects()
                    .stream().map(Subject::getName).collect(Collectors.joining(", ")))));
    private final ListTableModel<SubjectStatistic> subjectModel = new ListTableModel<>(List.of(
            new Column<SubjectStatistic>("Subject", String.class, s -> s.subject().getName()),
            new Column<SubjectStatistic>("Credits", Integer.class, s -> s.subject().getCredits()),
            new Column<SubjectStatistic>("Average", String.class,
                    s -> s.averageMarks().isPresent() ? Formatters.twoDecimals(s.averageMarks().getAsDouble()) : NONE),
            new Column<SubjectStatistic>("Highest", String.class,
                    s -> s.highestMarks().isPresent() ? String.valueOf(s.highestMarks().getAsInt()) : NONE),
            new Column<SubjectStatistic>("Lowest", String.class,
                    s -> s.lowestMarks().isPresent() ? String.valueOf(s.lowestMarks().getAsInt()) : NONE),
            new Column<SubjectStatistic>("Top scorer(s)", String.class, s -> TextUtils.joinNatural(
                    s.topScorers().stream().map(Student::getName).collect(Collectors.toList()))),
            new Column<SubjectStatistic>("Passed", Integer.class, SubjectStatistic::passedCount),
            new Column<SubjectStatistic>("Failed", Integer.class, SubjectStatistic::failedCount),
            new Column<SubjectStatistic>("Pending", Integer.class, SubjectStatistic::pendingCount)));

    private final CardLayout tablesLayout = new CardLayout();
    private final JPanel tablesDeck = new JPanel(tablesLayout);
    private final javax.swing.JLabel totalsLine = UiFactory.label(" ", Theme.small(), Theme.TEXT_MUTED);

    public AnalyticsPanel(AppContext context, Navigator navigator) {
        super(new BorderLayout());
        this.context = context;
        this.navigator = navigator;
        setBackground(Theme.BACKGROUND);

        JPanel body = Pages.body();
        JPanel stats = new JPanel(new GridLayout(1, 4, Theme.GAP, 0));
        stats.setOpaque(false);
        stats.add(averageCard);
        stats.add(highestCard);
        stats.add(lowestCard);
        stats.add(passCard);
        Pages.addSection(body, stats);
        Pages.addSection(body, totalsLine);

        gradeChart.setAxisTitles("Grade", "Subject grades");
        gradeChart.setEmptyMessage("No subject marks entered yet.");
        resultChart.setEmptyMessage("No students yet.");
        Pages.addSection(body, Pages.columns(Pages.chartCard(gradeChart, 300), Pages.chartCard(resultChart, 300)));

        sgpaChart.setAxisTitles("SGPA", "Students");
        sgpaChart.setEmptyMessage("SGPA ranges appear once a record has marks for every subject.");
        subjectChart.setValueFormatter(Formatters::twoDecimals);
        subjectChart.setEmptyMessage("No subject marks entered yet.");
        Pages.addSection(body, Pages.columns(Pages.chartCard(sgpaChart, 300), Pages.chartCard(subjectChart, 300)));

        tablesDeck.setOpaque(false);
        JPanel tables = new JPanel(new BorderLayout(0, Theme.GAP));
        tables.setOpaque(false);
        tables.add(tableCard("Subject statistics", "Over the students with marks for each subject; "
                + "students sharing the top mark are all listed", buildSubjectTable(), 8), BorderLayout.NORTH);
        tables.add(Pages.columns(
                tableCard("SGPA leaderboard", "Complete records only; equal SGPAs share a rank (1, 2, 2, 4)",
                        buildLeaderboardTable(), 10),
                tableCard("Pending records", "Not ranked or averaged until every subject has marks",
                        buildPendingTable(), 10)), BorderLayout.CENTER);
        tablesDeck.add(tables, "tables");
        Card empty = new Card(new BorderLayout());
        empty.add(new com.gradeflow.ui.components.EmptyStatePanel(IconType.ANALYTICS, "No data to analyse yet",
                "Subject statistics and the SGPA leaderboard appear once student records exist."), BorderLayout.CENTER);
        empty.setPreferredSize(new Dimension(400, 260));
        tablesDeck.add(empty, "empty");
        Pages.addSection(body, tablesDeck);
        add(Pages.scroll(body), BorderLayout.CENTER);

        Runnable refresh = () -> Pages.refreshIfShowing(this, this::refresh);
        context.getStudentService().addChangeListener(refresh);
        context.getSettingsService().addChangeListener(refresh);
    }

    private JTable buildLeaderboardTable() {
        JTable table = readOnlyTable(leaderboardModel);
        table.getColumnModel().getColumn(5).setCellRenderer(new ResultBadgeRenderer());
        setWidths(table, 46, 64, 170, 86, 60, 100);
        openMarksheetOnDoubleClick(table, row -> leaderboardModel.getRow(row).result().getRollNumber());
        return table;
    }

    private JTable buildPendingTable() {
        JTable table = readOnlyTable(pendingModel);
        setWidths(table, 64, 150, 80, 220);
        openMarksheetOnDoubleClick(table, row -> pendingModel.getRow(row).getRollNumber());
        return table;
    }

    private JTable buildSubjectTable() {
        JTable table = readOnlyTable(subjectModel);
        setWidths(table, 280, 60, 70, 64, 64, 200, 62, 58, 64);
        return table;
    }

    private static void setWidths(JTable table, int... widths) {
        for (int i = 0; i < widths.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
    }

    private void openMarksheetOnDoubleClick(JTable table, java.util.function.IntUnaryOperator rollOfModelRow) {
        table.setToolTipText("Double-click a student to open their marksheet");
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                int row = table.rowAtPoint(e.getPoint());
                if (e.getClickCount() == 2 && row >= 0) {
                    navigator.openMarksheet(rollOfModelRow.applyAsInt(table.convertRowIndexToModel(row)));
                }
            }
        });
    }

    private static JTable readOnlyTable(ListTableModel<?> model) {
        JTable table = new JTable(model);
        table.setRowHeight(36);
        table.setFillsViewportHeight(true);
        table.setShowVerticalLines(false);
        table.setFocusable(false);
        table.setRowSelectionAllowed(false);
        table.getTableHeader().setReorderingAllowed(false);
        table.setFont(Theme.small());
        DefaultTableCellRenderer padded = new DefaultTableCellRenderer() {
            private static final long serialVersionUID = 1L;

            @Override
            public java.awt.Component getTableCellRendererComponent(JTable t, Object value, boolean selected,
                                                                    boolean focus, int row, int column) {
                super.getTableCellRendererComponent(t, value, false, false, row, column);
                setBorder(BorderFactory.createEmptyBorder(0, 12, 0, 12));
                setToolTipText(value == null ? null : value.toString());
                return this;
            }
        };
        padded.setHorizontalAlignment(SwingConstants.LEFT);
        table.setDefaultRenderer(String.class, padded);
        table.setDefaultRenderer(Integer.class, padded);
        return table;
    }

    private static Card tableCard(String title, String caption, JTable table, int visibleRows) {
        Card card = new Card(new BorderLayout());
        JPanel header = UiFactory.cardHeader(title, null);
        header.add(UiFactory.caption(caption), BorderLayout.SOUTH);
        card.add(header, BorderLayout.NORTH);
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createLineBorder(Theme.BORDER));
        scroll.setPreferredSize(new Dimension(400, 36 * visibleRows + 40));
        card.add(scroll, BorderLayout.CENTER);
        return card;
    }

    @Override
    public PageId getPageId() {
        return PageId.ANALYTICS;
    }

    @Override
    public String getTitle() {
        return "Analytics";
    }

    @Override
    public String getSubtitle() {
        return "Class-level insights calculated from the current records";
    }

    @Override
    public JComponent getComponent() {
        return this;
    }

    @Override
    public void onShow() {
        refresh();
    }

    private void refresh() {
        AppSettings settings = context.getSettingsService().getSettings();
        List<StudentResult> results = context.getMarksheetService().getAllResults();
        ClassStatistics stats = context.getStatisticsService().compute(results, settings);
        GradingPolicy policy = settings.getGradingPolicy();

        if (stats.isEmpty()) {
            for (StatCard card : List.of(averageCard, highestCard, lowestCard, passCard)) {
                card.setValue(NONE);
                card.setCaption("No students yet", null);
            }
            totalsLine.setText(" ");
            gradeChart.setData(List.of(), null, true);
            resultChart.setData(List.of(), "", "");
            sgpaChart.setData(List.of(), null, true);
            subjectChart.setData(List.of(), null, false);
            subjectChart.setSubtitle(" ");
            leaderboardModel.setRows(List.of());
            pendingModel.setRows(List.of());
            subjectModel.setRows(List.of());
            tablesLayout.show(tablesDeck, "empty");
            return;
        }

        int complete = stats.getCompleteCount();
        String noComplete = "No complete records yet";
        averageCard.setValue(stats.getClassAverageSgpa()
                .map(v -> v.setScale(Sgpa.DISPLAY_SCALE, RoundingMode.HALF_UP).toPlainString()).orElse(NONE));
        averageCard.setCaption(complete == 0 ? noComplete : "Mean of " + Formatters.plural(complete,
                "complete record", "complete records"), null);
        describeExtreme(highestCard, stats.getHighestSgpa(), noComplete);
        describeExtreme(lowestCard, stats.getLowestSgpa(), noComplete);
        passCard.setValue(complete == 0 ? NONE : Formatters.percent(stats.getPassPercentageOfComplete()));
        passCard.setCaption(complete == 0 ? noComplete
                : stats.getPassedCount() + " passed \u00B7 " + stats.getFailedCount() + " failed of " + complete, null);
        totalsLine.setText(Formatters.plural(stats.getTotalStudents(), "student", "students") + " on record  \u00B7  "
                + complete + " complete  \u00B7  " + stats.getIncompleteCount() + " incomplete  \u00B7  "
                + (complete == 0 ? "" : "class average " + Formatters.percent(stats.getClassAveragePercentage()
                .orElse(0)) + "  \u00B7  ")
                + Formatters.plural(settings.getSubjects().size(), "subject", "subjects") + ", "
                + stats.getTotalCredits() + " credits");

        int graded = stats.getGradeDistribution().values().stream().mapToInt(Integer::intValue).sum();
        List<BarChartPanel.Bar> gradeBars = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : stats.getGradeDistribution().entrySet()) {
            String grade = entry.getKey();
            gradeBars.add(new BarChartPanel.Bar(grade, entry.getValue(), Theme.gradeColor(grade, policy),
                    grade + " (" + policy.gradePointOf(grade) + " points): "
                            + Formatters.plural(entry.getValue(), "subject grade", "subject grades")));
        }
        gradeChart.setData(graded == 0 ? List.of() : gradeBars, null, true);

        Map<ResultStatus, Integer> distribution = stats.getResultDistribution();
        resultChart.setData(List.of(
                        new DonutChartPanel.Segment("Pass", distribution.get(ResultStatus.PASS), Theme.SUCCESS),
                        new DonutChartPanel.Segment("Fail", distribution.get(ResultStatus.FAIL), Theme.DANGER),
                        new DonutChartPanel.Segment("Incomplete", distribution.get(ResultStatus.INCOMPLETE),
                                Theme.WARNING)),
                String.valueOf(stats.getTotalStudents()), "students");

        List<BarChartPanel.Bar> sgpaBars = new ArrayList<>();
        for (SgpaBand band : stats.getSgpaDistribution()) {
            sgpaBars.add(new BarChartPanel.Bar(band.label(), band.count(), new Color(0x7C3AED),
                    "SGPA " + band.label() + ": " + Formatters.plural(band.count(), "student", "students")));
        }
        sgpaChart.setData(complete == 0 ? List.of() : sgpaBars, null, true);

        boolean uniform = settings.hasUniformMaxMarks();
        int max = settings.getSubjects().get(0).getMaxMarks();
        subjectChart.setSubtitle(uniform ? "Mean marks out of " + max + " (hover a bar for the full name)"
                : "Mean as a percentage of each subject's maximum");
        subjectChart.setAxisTitles(null, uniform ? "Average marks" : "Average %");
        boolean anyMarks = stats.getSubjectStatistics().stream().anyMatch(st -> st.studentsWithMarks() > 0);
        List<BarChartPanel.Bar> subjectBars = new ArrayList<>();
        for (SubjectStatistic subject : stats.getSubjectStatistics()) {
            double value = (uniform ? subject.averageMarks() : subject.averagePercentage()).orElse(0);
            subjectBars.add(new BarChartPanel.Bar(subject.subject().getShortName(), value, Theme.PRIMARY,
                    subject.subject().getName() + (subject.studentsWithMarks() == 0 ? ": no marks yet"
                            : ": average " + Formatters.twoDecimals(subject.averageMarks().getAsDouble())
                            + ", highest " + subject.highestMarks().getAsInt()
                            + ", lowest " + subject.lowestMarks().getAsInt())));
        }
        subjectChart.setData(anyMarks ? subjectBars : List.of(), uniform ? (double) max : 100.0, false);

        leaderboardModel.setRows(stats.getLeaderboard());
        pendingModel.setRows(stats.getPendingResults());
        subjectModel.setRows(stats.getSubjectStatistics());
        tablesLayout.show(tablesDeck, "tables");
    }

    private static void describeExtreme(StatCard card, List<StudentResult> students, String emptyCaption) {
        if (students.isEmpty()) {
            card.setValue(NONE);
            card.setCaption(emptyCaption, null);
            return;
        }
        StudentResult first = students.get(0);
        card.setValue(first.getResult().getSgpaDisplay());
        List<String> names = students.stream().map(StudentResult::getName).collect(Collectors.toList());
        card.setCaption(students.size() == 1 ? names.get(0) + " (Roll " + first.getRollNumber() + ")"
                : "Tied: " + TextUtils.joinNatural(names), null);
    }
}
