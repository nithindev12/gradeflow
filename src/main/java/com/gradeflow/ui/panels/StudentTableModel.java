package com.gradeflow.ui.panels;

import com.gradeflow.model.ResultStatus;
import com.gradeflow.model.Sgpa;
import com.gradeflow.model.StudentResult;
import com.gradeflow.ui.components.ListTableModel;

import java.time.LocalDate;
import java.util.List;

/**
 * Table model for the student directory. Each row is a {@link StudentResult},
 * so the table shows exactly the values calculated by {@code ResultCalculator}.
 *
 * <p>Percentage and SGPA are {@code null} for an incomplete record; the table
 * renders that as "Pending" and sorts it below every calculated value.</p>
 */
public class StudentTableModel extends ListTableModel<StudentResult> {

    private static final long serialVersionUID = 1L;

    public static final int COLUMN_ROLL = 0;
    public static final int COLUMN_NAME = 1;
    public static final int COLUMN_DATE_OF_BIRTH = 2;
    public static final int COLUMN_COMPLETED = 3;
    public static final int COLUMN_PERCENTAGE = 4;
    public static final int COLUMN_SGPA = 5;
    public static final int COLUMN_RESULT = 6;

    public StudentTableModel() {
        super(List.of(
                new Column<>("Roll No.", Integer.class, StudentResult::getRollNumber),
                new Column<>("Student Name", String.class, StudentResult::getName),
                new Column<>("Date of Birth", LocalDate.class, r -> r.getStudent().getDateOfBirth()),
                new Column<>("Completed", Integer.class, r -> r.getResult().getCompletedSubjectCount()),
                new Column<>("Percentage", Double.class,
                        r -> r.getPercentage().isPresent() ? r.getPercentage().getAsDouble() : null),
                new Column<>("SGPA", Sgpa.class, r -> r.getSgpa().orElse(null)),
                new Column<>("Result", ResultStatus.class, StudentResult::getStatus)));
    }

    /** Model row index of a roll number, or -1. */
    public int indexOfRoll(int rollNumber) {
        List<StudentResult> rows = getRows();
        for (int i = 0; i < rows.size(); i++) {
            if (rows.get(i).getRollNumber() == rollNumber) {
                return i;
            }
        }
        return -1;
    }
}
