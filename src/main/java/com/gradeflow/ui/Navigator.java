package com.gradeflow.ui;

import com.gradeflow.exception.GradeFlowException;

import javax.swing.JFrame;

/**
 * What a page may ask the main window to do. Pages depend on this small
 * interface rather than on {@link MainFrame} itself, which keeps them decoupled.
 */
public interface Navigator {

    void navigateTo(PageId page);

    /** Opens the student form, empty, for a new student. */
    void openNewStudentForm();

    /** Opens the student form pre-filled with an existing student. */
    void openStudentEditor(int rollNumber);

    /** Shows the marksheet of one student. */
    void openMarksheet(int rollNumber);

    /** Shows the student directory with one student selected. */
    void showInDirectory(int rollNumber);

    /** Returns to the previously visible page. */
    void goBack();

    /** Re-reads the current page's title and subtitle into the header. */
    void refreshHeader();

    void showSuccess(String message);

    void showInfo(String message);

    void showError(String title, GradeFlowException error);

    /** Parent window for dialogs. */
    JFrame getFrame();
}
