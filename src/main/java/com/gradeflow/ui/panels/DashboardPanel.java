package com.gradeflow.ui.panels;

import com.gradeflow.AppContext;
import com.gradeflow.config.AppSettings;
import com.gradeflow.config.GradingPolicy;
import com.gradeflow.exception.GradeFlowException;
import com.gradeflow.model.StudentResult;
import com.gradeflow.service.ClassStatistics;
import com.gradeflow.service.StatisticsService;
import com.gradeflow.service.SubjectStatistic;
import com.gradeflow.model.Sgpa;
import com.gradeflow.ui.AppPage;
import com.gradeflow.ui.Navigator;
import com.gradeflow.ui.PageId;
import com.gradeflow.ui.components.ActivityListPanel;
import com.gradeflow.ui.components.AppButton;
import com.gradeflow.ui.components.BarChartPanel;
import com.gradeflow.ui.components.Card;
import com.gradeflow.ui.components.IconType;
import com.gradeflow.ui.components.RankingListPanel;
import com.gradeflow.ui.components.StatCard;
import com.gradeflow.ui.components.UiFactory;
import com.gradeflow.ui.theme.Theme;
import com.gradeflow.util.Formatters;
import com.gradeflow.util.TextUtils;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Overview of the class: eight key figures, grade and subject charts, the SGPA
 * leaderboard and recent activity. All values are calculated live from the saved
 * records. Averages and SGPA extremes use complete records only; incomplete
 * records are counted separately and never treated as zero.
 */
public class DashboardPanel extends JPanel implements AppPage {

    private static final long serialVersionUID = 1L;
    private static final DateTimeFormatter TODAY = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH);

    private final transient AppContext context;
    private final transient Navigator navigator;

    private final StatCard totalCard = new StatCard("Total students", IconType.STUDENTS, Theme.PRIMARY);
    private final StatCard averagePercentCard = new StatCard("Class average %", IconType.PERCENT, new Color(0x0F766E));
    private final StatCard averageSgpaCard = new StatCard("Class average SGPA", IconType.TRENDING_UP, new Color(0x7C3AED));
    private final StatCard highestCard = new StatCard("Highest SGPA", IconType.AWARD, new Color(0xB45309));
    private final StatCard lowestCard = new StatCard("Lowest SGPA", IconType.ANALYTICS, new Color(0x0E7490));
    private final StatCard creditsCard = new StatCard("Total credits", IconType.MARKSHEET, new Color(0x4338CA));
    private final StatCard completeCard = new StatCard("Complete records", IconType.CHECK_CIRCLE, Theme.SUCCESS);
    private final StatCard incompleteCard = new StatCard("Incomplete records", IconType.CLOCK, Theme.WARNING);
    private final BarChartPanel gradeChart = new BarChartPanel("Grade distribution",
            "Letter grades across all entered subject marks");
    private final BarChartPanel subjectChart = new BarChartPanel("Subject-wise average", "Average marks per subject");
    private final RankingListPanel topList = new RankingListPanel(
            "The SGPA leaderboard appears once a student has marks for every subject.");
    private final ActivityListPanel activityList = new ActivityListPanel();
    private final JLabel heroTitle = UiFactory.label(" ", Theme.font(19f, Font.BOLD), Theme.TEXT);
    private final JLabel heroText = UiFactory.label(" ", Theme.body(), Theme.TEXT_MUTED);
    private final JLabel heroDate = UiFactory.label(" ", Theme.caption(), Theme.PRIMARY);
    private final CardLayout heroActionCards = new CardLayout();
    private final JPanel heroActions = new JPanel(heroActionCards);

    public DashboardPanel(AppContext context, Navigator navigator) {
        super(new BorderLayout());
        this.context = context;
        this.navigator = navigator;
        setBackground(Theme.BACKGROUND);

        JPanel body = Pages.body();
        Pages.addSection(body, buildHero());

        GridLayout statsGrid = new GridLayout(2, 4, Theme.GAP, Theme.GAP);
        JPanel stats = new JPanel(statsGrid);
        stats.setOpaque(false);
        for (StatCard card : List.of(totalCard, averagePercentCard, averageSgpaCard, highestCard, lowestCard,
                creditsCard, completeCard, incompleteCard)) {
            stats.add(card);
        }
        // Four cards per row on wide windows, two per row on narrow ones.
        stats.addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent e) {
                int columns = stats.getWidth() < 860 ? 2 : 4;
                if (statsGrid.getColumns() != columns) {
                    statsGrid.setColumns(columns);
                    statsGrid.setRows(8 / columns);
                    stats.revalidate();
                }
            }
        });
        Pages.addSection(body, stats);

        gradeChart.setAxisTitles(null, "Subject grades");
        gradeChart.setEmptyMessage("Add students to see the grade distribution.");
        subjectChart.setEmptyMessage("Add students to see subject averages.");
        subjectChart.setValueFormatter(Formatters::twoDecimals);
        Pages.addSection(body, Pages.columns(Pages.chartCard(gradeChart, 290), Pages.chartCard(subjectChart, 290)));

        AppButton viewAnalytics = AppButton.ghost("Analytics", IconType.ANALYTICS);
        viewAnalytics.addActionListener(e -> navigator.navigateTo(PageId.ANALYTICS));
        Card topPerformers = listCard("SGPA leaderboard", viewAnalytics, topList,
                "Top " + StatisticsService.TOP_PERFORMER_LIMIT + " by SGPA; equal SGPAs share a rank. "
                        + "Incomplete records are not ranked.");
        Card activity = listCard("Recent activity", null, activityList, "The latest changes and exports.");
        Pages.addSection(body, Pages.columns(topPerformers, activity));
        add(Pages.scroll(body), BorderLayout.CENTER);

        Runnable refresh = () -> Pages.refreshIfShowing(this, this::refresh);
        context.getStudentService().addChangeListener(refresh);
        context.getSettingsService().addChangeListener(refresh);
        context.getActivityLog().addChangeListener(refresh);
    }

    private JComponent buildHero() {
        Card hero = new Card(new BorderLayout(24, 0));
        hero.setSurface(new Color(0xF0F4FF), new Color(0xD8E2FB));
        hero.setBorder(BorderFactory.createEmptyBorder(22, 24, 22, 24));
        hero.add(UiFactory.stack(heroDate, UiFactory.vgap(4), heroTitle, UiFactory.vgap(4), heroText), BorderLayout.CENTER);

        AppButton add = AppButton.primary("Add Student", IconType.PLUS);
        add.addActionListener(e -> navigator.openNewStudentForm());
        AppButton students = AppButton.secondary("View Students", IconType.STUDENTS);
        students.addActionListener(e -> navigator.navigateTo(PageId.STUDENTS));
        AppButton marksheets = AppButton.secondary("Generate Marksheets", IconType.MARKSHEET);
        marksheets.addActionListener(e -> navigator.navigateTo(PageId.MARKSHEETS));

        AppButton addFirst = AppButton.primary("Add Student", IconType.PLUS);
        addFirst.addActionListener(e -> navigator.openNewStudentForm());
        AppButton sample = AppButton.secondary("Load Sample Data", IconType.DATABASE);
        sample.setToolTipText("Loads a demonstration class of " + context.getSampleDataService().getSampleSize() + " students");
        sample.addActionListener(e -> loadSampleData());

        heroActions.setOpaque(false);
        heroActions.add(UiFactory.row(FlowLayout.RIGHT, students, marksheets, add), "data");
        heroActions.add(UiFactory.row(FlowLayout.RIGHT, sample, addFirst), "empty");
        JPanel actionHolder = new JPanel(new BorderLayout());
        actionHolder.setOpaque(false);
        actionHolder.add(heroActions, BorderLayout.CENTER);
        hero.add(actionHolder, BorderLayout.EAST);
        // On narrow windows the buttons move below the text so the heading is never truncated.
        hero.addComponentListener(new java.awt.event.ComponentAdapter() {
            @Override
            public void componentResized(java.awt.event.ComponentEvent e) {
                boolean narrow = hero.getWidth() < 1000;
                String wanted = narrow ? BorderLayout.SOUTH : BorderLayout.EAST;
                if (!wanted.equals(((BorderLayout) hero.getLayout()).getConstraints(actionHolder))) {
                    hero.remove(actionHolder);
                    actionHolder.setBorder(BorderFactory.createEmptyBorder(narrow ? 14 : 0, 0, 0, 0));
                    hero.add(actionHolder, wanted);
                    hero.revalidate();
                }
            }
        });
        return hero;
    }

    private static Card listCard(String title, JComponent action, JComponent list, String caption) {
        Card card = new Card(new BorderLayout());
        // Both list cards get a trailing component of the same height so their headings line up.
        JComponent trailing = action != null ? action : (JComponent) javax.swing.Box.createVerticalStrut(38);
        JPanel header = UiFactory.cardHeader(title, trailing);
        header.add(UiFactory.caption(caption), BorderLayout.SOUTH);
        card.add(header, BorderLayout.NORTH);
        card.add(list, BorderLayout.CENTER);
        return card;
    }

    private void loadSampleData() {
        try {
            int count = context.getSampleDataService().loadSampleData(false).size();
            navigator.showSuccess("Loaded " + count + " sample students. Explore the dashboard, students and marksheets.");
        } catch (GradeFlowException e) {
            navigator.showError("Sample data could not be loaded", e);
        } catch (IllegalStateException e) {
            navigator.showInfo("Records already exist. Use Settings \u203A Data to replace them with sample data.");
        }
    }

    @Override
    public PageId getPageId() {
        return PageId.DASHBOARD;
    }

    @Override
    public String getTitle() {
        return "Dashboard";
    }

    @Override
    public String getSubtitle() {
        return "Live overview of the class, calculated from the saved records";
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
        ZoneId zone = context.getClock().getZone();

        heroDate.setText(TODAY.format(LocalDate.now(context.getClock())).toUpperCase(Locale.ENGLISH));
        if (stats.isEmpty()) {
            heroTitle.setText("Welcome to GradeFlow");
            heroText.setText(UiFactory.wrapHtml("No student records yet. Add your first student, or load a demonstration "
                    + "class of " + context.getSampleDataService().getSampleSize()
                    + " students to explore every feature.", 430));
            heroActionCards.show(heroActions, "empty");
        } else {
            heroTitle.setText(settings.getInstitutionName());
            heroText.setText(settings.getClassName() + "  \u00B7  " + settings.getAcademicYear() + "  \u00B7  "
                    + Formatters.plural(stats.getTotalStudents(), "student", "students") + "  \u00B7  "
                    + stats.getPassedCount() + " passed, " + stats.getFailedCount() + " failed, "
                    + stats.getIncompleteCount() + " incomplete");
            heroActionCards.show(heroActions, "data");
        }

        updateStatCards(stats, settings);
        updateGradeChart(stats, policy);
        updateSubjectChart(stats, settings);
        topList.setEntries(stats.getTopRanked(StatisticsService.TOP_PERFORMER_LIMIT));
        activityList.setEntries(context.getActivityLog().recent(6), Instant.now(context.getClock()), zone);
    }

    private void updateStatCards(ClassStatistics stats, AppSettings settings) {
        String none = "\u2014";
        totalCard.setValue(String.valueOf(stats.getTotalStudents()));
        totalCard.setCaption("Next roll number: " + context.getStudentService().peekNextRollNumber(), null);

        int complete = stats.getCompleteCount();
        String basis = "Mean of " + Formatters.plural(complete, "complete record", "complete records");
        averagePercentCard.setValue(stats.getClassAveragePercentage().isPresent()
                ? Formatters.percent(stats.getClassAveragePercentage().getAsDouble()) : none);
        averagePercentCard.setCaption(complete == 0 ? noCompleteRecords(stats) : basis, null);
        averageSgpaCard.setValue(stats.getClassAverageSgpa()
                .map(value -> value.setScale(Sgpa.DISPLAY_SCALE, RoundingMode.HALF_UP).toPlainString()).orElse(none));
        averageSgpaCard.setCaption(complete == 0 ? noCompleteRecords(stats) : basis, null);

        showExtreme(highestCard, stats.getHighestSgpa(), stats);
        showExtreme(lowestCard, stats.getLowestSgpa(), stats);

        creditsCard.setValue(String.valueOf(settings.getTotalCredits()));
        creditsCard.setCaption(Formatters.plural(settings.getSubjects().size(), "subject", "subjects")
                + " this semester", null);

        completeCard.setValue(String.valueOf(complete));
        completeCard.setCaption(stats.isEmpty() ? "No students yet"
                : stats.getPassedCount() + " passed \u00B7 " + stats.getFailedCount() + " failed",
                stats.getFailedCount() > 0 ? Theme.DANGER : null);

        incompleteCard.setValue(String.valueOf(stats.getIncompleteCount()));
        incompleteCard.setCaption(stats.getIncompleteCount() == 0
                        ? (stats.isEmpty() ? "No students yet" : "Every record has all marks")
                        : "SGPA pending until all marks",
                stats.getIncompleteCount() > 0 ? Theme.WARNING : null);
    }

    private static String noCompleteRecords(ClassStatistics stats) {
        return stats.isEmpty() ? "No students yet" : "No complete records yet";
    }

    /** Shows the SGPA and the student (or tied students) on a highest/lowest card. */
    private static void showExtreme(StatCard card, List<StudentResult> students, ClassStatistics stats) {
        if (students.isEmpty()) {
            card.setValue("\u2014");
            card.setCaption(noCompleteRecords(stats), null);
            return;
        }
        String sgpa = students.get(0).getResult().getSgpaDisplay();
        card.setValue(sgpa);
        if (students.size() == 1) {
            card.setCaption(students.get(0).getName() + " \u00B7 Roll " + students.get(0).getRollNumber(), null);
        } else {
            card.setCaption("Tied: " + TextUtils.joinNatural(
                    students.stream().map(StudentResult::getName).collect(Collectors.toList())), null);
        }
    }

    private void updateGradeChart(ClassStatistics stats, GradingPolicy policy) {
        int graded = stats.getGradeDistribution().values().stream().mapToInt(Integer::intValue).sum();
        if (graded == 0) {
            gradeChart.setData(List.of(), null, true);
            return;
        }
        List<BarChartPanel.Bar> bars = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : stats.getGradeDistribution().entrySet()) {
            int count = entry.getValue();
            String grade = entry.getKey();
            bars.add(new BarChartPanel.Bar(grade, count, Theme.gradeColor(grade, policy),
                    grade + " (" + policy.gradePointOf(grade) + " points): "
                            + Formatters.plural(count, "subject grade", "subject grades") + " ("
                            + Formatters.percent(count * 100.0 / graded) + " of " + graded + ")"));
        }
        gradeChart.setData(bars, null, true);
    }

    private void updateSubjectChart(ClassStatistics stats, AppSettings settings) {
        boolean anyMarks = stats.getSubjectStatistics().stream().anyMatch(subject -> subject.studentsWithMarks() > 0);
        if (!anyMarks) {
            subjectChart.setData(List.of(), null, false);
            return;
        }
        boolean uniform = settings.hasUniformMaxMarks();
        int max = settings.getSubjects().get(0).getMaxMarks();
        subjectChart.setSubtitle(uniform ? "Average marks out of " + max + " (hover a bar for the full name)"
                : "Average as a percentage of each subject's maximum");
        subjectChart.setAxisTitles(null, uniform ? "Average marks" : "Average %");
        List<BarChartPanel.Bar> bars = new ArrayList<>();
        for (SubjectStatistic subject : stats.getSubjectStatistics()) {
            double value = (uniform ? subject.averageMarks() : subject.averagePercentage()).orElse(0);
            String tooltip = subject.subject().getName() + " (" + subject.subject().getCredits() + " credits): "
                    + (subject.studentsWithMarks() == 0 ? "no marks yet"
                    : "average " + Formatters.twoDecimals(subject.averageMarks().getAsDouble()) + " of "
                    + subject.subject().getMaxMarks() + " \u00B7 highest " + subject.highestMarks().getAsInt()
                    + " \u00B7 " + subject.passedCount() + "/" + subject.studentsWithMarks() + " passed");
            bars.add(new BarChartPanel.Bar(subject.subject().getShortName(), value, Theme.PRIMARY, tooltip));
        }
        subjectChart.setData(bars, uniform ? (double) max : 100.0, false);
    }
}
