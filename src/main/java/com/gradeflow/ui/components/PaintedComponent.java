package com.gradeflow.ui.components;

import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
import javax.swing.JComponent;

/**
 * Base class for GradeFlow's custom-painted components (badges, charts, the
 * marksheet preview, ...).
 *
 * <p>A plain {@link JComponent} has no accessibility information, so screen
 * readers cannot describe it. This class supplies an accessible context with a
 * sensible role, and every custom component inherits it.</p>
 */
public abstract class PaintedComponent extends JComponent {

    private static final long serialVersionUID = 1L;

    /** The role reported to assistive technologies, e.g. LABEL or PANEL. */
    protected AccessibleRole accessibleRole() {
        return AccessibleRole.LABEL;
    }

    @Override
    public AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new AccessibleJComponent() {
                private static final long serialVersionUID = 1L;

                @Override
                public AccessibleRole getAccessibleRole() {
                    return accessibleRole();
                }
            };
        }
        return accessibleContext;
    }
}
