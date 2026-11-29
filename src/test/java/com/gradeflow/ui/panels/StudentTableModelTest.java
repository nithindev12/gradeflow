package com.gradeflow.ui.panels;

import com.gradeflow.config.AppSettings;
import com.gradeflow.model.Sgpa;
import com.gradeflow.model.StudentResult;
import com.gradeflow.service.ResultCalculator;
import org.junit.jupiter.api.Test;

import javax.swing.RowSorter;
import javax.swing.SortOrder;
import javax.swing.table.TableRowSorter;
import java.util.List;

import static com.gradeflow.TestFixtures.SGPA_NINE;
import static com.gradeflow.TestFixtures.all;
import static com.gradeflow.TestFixtures.student;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

/** The student directory's columns and sorting (no window is opened). */
class StudentTableModelTest {

    private final ResultCalculator calculator = new ResultCalculator();
    private final AppSettings settings = AppSettings.defaults();

    private StudentTableModel model() {
        StudentTableModel model = new StudentTableModel();
        model.setRows(List.of(
                calculator.evaluate(student(1, "Satya Nadella", SGPA_NINE), settings),
                calculator.evaluate(student(2, "Fei-Fei Li", 81, 79, null), settings),
                calculator.evaluate(student(3, "Lisa Su", all(95)), settings)));
        return model;
    }

    @Test
    void columnsShowCompletionPercentageSgpaAndResult() {
        StudentTableModel model = model();
        assertEquals(List.of("Roll No.", "Student Name", "Date of Birth", "Completed", "Percentage", "SGPA", "Result"),
                java.util.stream.IntStream.range(0, model.getColumnCount()).mapToObj(model::getColumnName).toList());
        assertEquals(7, model.getValueAt(0, StudentTableModel.COLUMN_COMPLETED));
        assertEquals(new Sgpa(189, 21), model.getValueAt(0, StudentTableModel.COLUMN_SGPA));
        assertEquals(2, model.getValueAt(1, StudentTableModel.COLUMN_COMPLETED));
        assertNull(model.getValueAt(1, StudentTableModel.COLUMN_SGPA), "pending SGPA");
        assertNull(model.getValueAt(1, StudentTableModel.COLUMN_PERCENTAGE), "pending percentage");
    }

    @Test
    void sortingBySgpaPutsPendingRecordsLast() {
        StudentTableModel model = model();
        TableRowSorter<StudentTableModel> sorter = new TableRowSorter<>(model);
        sorter.setSortKeys(List.of(new RowSorter.SortKey(StudentTableModel.COLUMN_SGPA, SortOrder.DESCENDING)));
        sorter.sort();
        List<String> order = java.util.stream.IntStream.range(0, sorter.getViewRowCount())
                .mapToObj(i -> model.getRow(sorter.convertRowIndexToModel(i)))
                .map(StudentResult::getName).toList();
        assertEquals(List.of("Lisa Su", "Satya Nadella", "Fei-Fei Li"), order);
    }
}
