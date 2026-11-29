package com.gradeflow.ui.panels;

import com.gradeflow.model.Subject;
import com.gradeflow.service.SettingsInput.SubjectInput;

import javax.swing.table.AbstractTableModel;
import java.util.ArrayList;
import java.util.List;

/**
 * Editable table of subjects on the Settings page. Values are kept as text so
 * {@code SettingsValidator} can explain any mistake (e.g. "credits must be a
 * whole number from 0 to 20") instead of the table silently rejecting input.
 */
class SubjectSettingsTableModel extends AbstractTableModel {

    private static final long serialVersionUID = 1L;
    private static final String[] COLUMNS = {"Subject", "Credits", "Max marks"};

    /** One editable row; {@code id} is null for a newly added subject. */
    private static final class Row {
        final String id;
        String name;
        String credits;
        String maxMarks;

        Row(String id, String name, String credits, String maxMarks) {
            this.id = id;
            this.name = name;
            this.credits = credits;
            this.maxMarks = maxMarks;
        }
    }

    private final List<Row> rows = new ArrayList<>();

    void load(List<Subject> subjects) {
        rows.clear();
        for (Subject subject : subjects) {
            rows.add(new Row(subject.getId(), subject.getName(), String.valueOf(subject.getCredits()),
                    String.valueOf(subject.getMaxMarks())));
        }
        fireTableDataChanged();
    }

    void addRow() {
        rows.add(new Row(null, "New subject", "3", String.valueOf(Subject.DEFAULT_MAX_MARKS)));
        fireTableRowsInserted(rows.size() - 1, rows.size() - 1);
    }

    void removeRow(int index) {
        rows.remove(index);
        fireTableRowsDeleted(index, index);
    }

    List<SubjectInput> toInputs() {
        List<SubjectInput> inputs = new ArrayList<>();
        for (Row row : rows) {
            inputs.add(new SubjectInput(row.id, row.name, row.credits, row.maxMarks));
        }
        return inputs;
    }

    /** Text summary used to detect unsaved changes. */
    String signature() {
        StringBuilder signature = new StringBuilder();
        for (Row row : rows) {
            signature.append(row.id).append('/').append(row.name).append('/').append(row.credits)
                    .append('/').append(row.maxMarks).append(';');
        }
        return signature.toString();
    }

    /**
     * Total of the credits typed so far, or -1 if any credit value is not a whole
     * number (the validator explains the problem when saving).
     */
    int totalCredits() {
        int total = 0;
        for (Row row : rows) {
            String text = row.credits == null ? "" : row.credits.trim();
            if (!text.matches("\\d{1,3}")) {
                return -1;
            }
            total += Integer.parseInt(text);
        }
        return total;
    }

    @Override
    public int getRowCount() {
        return rows.size();
    }

    @Override
    public int getColumnCount() {
        return COLUMNS.length;
    }

    @Override
    public String getColumnName(int column) {
        return COLUMNS[column];
    }

    @Override
    public Class<?> getColumnClass(int column) {
        return String.class;
    }

    @Override
    public boolean isCellEditable(int row, int column) {
        return true;
    }

    @Override
    public Object getValueAt(int rowIndex, int column) {
        Row row = rows.get(rowIndex);
        return switch (column) {
            case 0 -> row.name;
            case 1 -> row.credits;
            default -> row.maxMarks;
        };
    }

    @Override
    public void setValueAt(Object value, int rowIndex, int column) {
        Row row = rows.get(rowIndex);
        String text = value == null ? "" : value.toString();
        switch (column) {
            case 0 -> row.name = text;
            case 1 -> row.credits = text;
            default -> row.maxMarks = text;
        }
        fireTableCellUpdated(rowIndex, column);
    }
}
