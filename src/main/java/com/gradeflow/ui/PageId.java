package com.gradeflow.ui;

import com.gradeflow.ui.components.IconType;

/** The pages reachable from the sidebar, in sidebar order. */
public enum PageId {
    DASHBOARD("Dashboard", IconType.DASHBOARD),
    STUDENTS("Students", IconType.STUDENTS),
    ADD_STUDENT("Add Student", IconType.ADD_STUDENT),
    MARKSHEETS("Marksheets", IconType.MARKSHEET),
    ANALYTICS("Analytics", IconType.ANALYTICS),
    SETTINGS("Settings", IconType.SETTINGS);

    private final String label;
    private final IconType icon;

    PageId(String label, IconType icon) {
        this.label = label;
        this.icon = icon;
    }

    public String getLabel() {
        return label;
    }

    public IconType getIcon() {
        return icon;
    }
}
