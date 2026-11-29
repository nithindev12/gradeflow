package com.gradeflow.ui;

import com.gradeflow.config.AppSettings;
import com.gradeflow.ui.components.IconType;
import com.gradeflow.ui.components.UiFactory;
import com.gradeflow.ui.components.VectorIcon;
import com.gradeflow.ui.theme.Theme;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;

/** Left-hand navigation: brand, page list, and the current institution. */
class Sidebar extends JPanel {

    private static final long serialVersionUID = 1L;
    static final int WIDTH = 236;

    private final Map<PageId, NavButton> buttons = new EnumMap<>(PageId.class);
    private final JLabel institutionLabel;
    private final JLabel classLabel;

    Sidebar(Consumer<PageId> onSelect, String shortcutPrefix) {
        super(new BorderLayout());
        setPreferredSize(new Dimension(WIDTH, 600));
        setBorder(BorderFactory.createEmptyBorder(22, 14, 18, 14));

        add(brand(), BorderLayout.NORTH);

        JPanel navigation = new JPanel();
        navigation.setOpaque(false);
        navigation.setLayout(new BoxLayout(navigation, BoxLayout.Y_AXIS));
        navigation.setBorder(BorderFactory.createEmptyBorder(26, 0, 0, 0));
        JLabel menu = UiFactory.label("MENU", Theme.font(11f, Font.BOLD), Theme.SIDEBAR_TEXT_MUTED);
        menu.setBorder(BorderFactory.createEmptyBorder(0, 14, 8, 0));
        navigation.add(menu);
        ButtonGroup group = new ButtonGroup();
        int index = 1;
        for (PageId page : PageId.values()) {
            NavButton button = new NavButton(page, shortcutPrefix + index++);
            button.addActionListener(e -> onSelect.accept(page));
            group.add(button);
            buttons.put(page, button);
            button.setAlignmentX(LEFT_ALIGNMENT);
            navigation.add(button);
            navigation.add(Box.createVerticalStrut(4));
        }
        add(navigation, BorderLayout.CENTER);

        institutionLabel = UiFactory.label(" ", Theme.font(12.5f, Font.BOLD), Color.WHITE);
        classLabel = UiFactory.label(" ", Theme.caption(), Theme.SIDEBAR_TEXT_MUTED);
        JPanel institutionCard = new InstitutionCard();
        institutionCard.setLayout(new BoxLayout(institutionCard, BoxLayout.Y_AXIS));
        institutionCard.setBorder(BorderFactory.createEmptyBorder(12, 14, 12, 14));
        JLabel caption = UiFactory.label("INSTITUTION", Theme.font(10.5f, Font.BOLD), Theme.SIDEBAR_TEXT_MUTED);
        institutionCard.add(caption);
        institutionCard.add(Box.createVerticalStrut(4));
        institutionCard.add(institutionLabel);
        institutionCard.add(Box.createVerticalStrut(2));
        institutionCard.add(classLabel);
        add(institutionCard, BorderLayout.SOUTH);
    }

    private JComponent brand() {
        JPanel brand = new JPanel(new BorderLayout(12, 0));
        brand.setOpaque(false);
        brand.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 0));
        JLabel logo = new JLabel(new LogoIcon(38));
        brand.add(logo, BorderLayout.WEST);
        JLabel name = UiFactory.label("GradeFlow", Theme.font(18f, Font.BOLD), Color.WHITE);
        JLabel tagline = UiFactory.label("Semester Grades", Theme.caption(), Theme.SIDEBAR_TEXT_MUTED);
        brand.add(UiFactory.stack(name, tagline), BorderLayout.CENTER);
        return brand;
    }

    void setSelected(PageId page) {
        NavButton button = buttons.get(page);
        if (button != null && !button.isSelected()) {
            button.setSelected(true);
        }
    }

    void setInstitution(AppSettings settings) {
        institutionLabel.setText(settings.getInstitutionName());
        institutionLabel.setToolTipText(settings.getInstitutionName());
        classLabel.setText(settings.getClassName() + "  \u00B7  " + settings.getAcademicYear());
    }

    @Override
    protected void paintComponent(Graphics g) {
        g.setColor(Theme.SIDEBAR);
        g.fillRect(0, 0, getWidth(), getHeight());
    }

    /** Rounded panel slightly lighter than the sidebar. */
    private static final class InstitutionCard extends JPanel {
        private static final long serialVersionUID = 1L;

        InstitutionCard() {
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(Theme.SIDEBAR_HOVER);
            g.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 12, 12));
            g.dispose();
        }
    }

    /** The GradeFlow mark: a graduation cap on a rounded accent square. Also used for the window icon. */
    static final class LogoIcon implements javax.swing.Icon {
        private final int size;

        LogoIcon(int size) {
            this.size = size;
        }

        @Override
        public void paintIcon(java.awt.Component c, Graphics graphics, int x, int y) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(Theme.PRIMARY);
            g.fill(new RoundRectangle2D.Float(x, y, size, size, size * 0.32f, size * 0.32f));
            int iconSize = Math.round(size * 0.62f);
            new VectorIcon(IconType.LOGO, iconSize, Color.WHITE)
                    .paintIcon(c, g, x + (size - iconSize) / 2, y + (size - iconSize) / 2);
            g.dispose();
        }

        @Override
        public int getIconWidth() {
            return size;
        }

        @Override
        public int getIconHeight() {
            return size;
        }
    }
}
