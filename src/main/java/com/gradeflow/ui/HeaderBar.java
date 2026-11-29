package com.gradeflow.ui;

import com.gradeflow.ui.components.AppButton;
import com.gradeflow.ui.components.BadgeLabel;
import com.gradeflow.ui.components.IconType;
import com.gradeflow.ui.components.UiFactory;
import com.gradeflow.ui.theme.Theme;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.FlowLayout;

/** Top bar of the content area: page title and subtitle, class context, and a quick "Add Student" action. */
class HeaderBar extends JPanel {

    private static final long serialVersionUID = 1L;

    private final JLabel title = UiFactory.label(" ", Theme.pageTitle(), Theme.TEXT);
    private final JLabel subtitle = UiFactory.label(" ", Theme.small(), Theme.TEXT_MUTED);
    private final BadgeLabel context = new BadgeLabel();
    private final AppButton addButton = AppButton.primary("Add Student", IconType.PLUS);

    HeaderBar(Runnable onAddStudent) {
        super(new BorderLayout(16, 0));
        setBackground(Theme.SURFACE);
        setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER),
                BorderFactory.createEmptyBorder(16, Theme.PAGE_PADDING, 16, Theme.PAGE_PADDING)));
        add(UiFactory.stack(title, UiFactory.vgap(2), subtitle), BorderLayout.CENTER);

        addButton.setToolTipText("Add a new student (Ctrl+N)");
        addButton.addActionListener(e -> onAddStudent.run());
        JPanel actions = UiFactory.row(FlowLayout.RIGHT, context, addButton);
        add(actions, BorderLayout.EAST);
    }

    void setPage(String titleText, String subtitleText, boolean showAddButton) {
        title.setText(titleText);
        subtitle.setText(subtitleText == null || subtitleText.isEmpty() ? " " : subtitleText);
        addButton.setVisible(showAddButton);
    }

    void setContext(String text) {
        context.setBadge(text, Theme.PRIMARY, Theme.PRIMARY_SOFT, IconType.CALENDAR);
        context.setToolTipText("Class and academic year (change in Settings)");
    }
}
