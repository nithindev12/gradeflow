package com.gradeflow.ui;

import javax.swing.JComponent;

/**
 * A page shown in the main window's content area.
 *
 * <p>{@link MainFrame} treats every page through this interface: it asks each
 * page for its title, tells it when it becomes visible, and asks whether it is
 * safe to leave (for example, a form with unsaved changes can ask the user).</p>
 */
public interface AppPage {

    PageId getPageId();

    /** Title shown in the header; may change (e.g. "Add Student" vs "Edit Student"). */
    String getTitle();

    String getSubtitle();

    JComponent getComponent();

    /** Called each time the page is shown. */
    default void onShow() {
    }

    /** Return false to stay on this page (e.g. the user chose to keep editing). */
    default boolean confirmLeave() {
        return true;
    }
}
