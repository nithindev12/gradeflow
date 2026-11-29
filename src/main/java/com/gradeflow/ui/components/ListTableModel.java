package com.gradeflow.ui.components;

import javax.swing.table.AbstractTableModel;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

/**
 * A read-only {@link javax.swing.table.TableModel} over a list of objects.
 * Each column is declared once as a name, a type and a function that extracts
 * the cell value, so tables never manipulate individual cells by hand.
 *
 * @param <T> the row type
 */
public class ListTableModel<T> extends AbstractTableModel {

    private static final long serialVersionUID = 1L;

    /** Declares one column: header text, value type (for sorting/rendering) and value extractor. */
    public static final class Column<T> {
        private final String name;
        private final Class<?> type;
        private final Function<T, Object> extractor;

        public Column(String name, Class<?> type, Function<T, Object> extractor) {
            this.name = Objects.requireNonNull(name, "name");
            this.type = Objects.requireNonNull(type, "type");
            this.extractor = Objects.requireNonNull(extractor, "extractor");
        }
    }

    private final List<Column<T>> columns;
    private List<T> rows = List.of();

    public ListTableModel(List<Column<T>> columns) {
        this.columns = List.copyOf(columns);
    }

    /** Replaces all rows and notifies the table. */
    public void setRows(List<T> newRows) {
        this.rows = List.copyOf(newRows);
        fireTableDataChanged();
    }

    public List<T> getRows() {
        return rows;
    }

    public T getRow(int modelRow) {
        return rows.get(modelRow);
    }

    @Override
    public int getRowCount() {
        return rows.size();
    }

    @Override
    public int getColumnCount() {
        return columns.size();
    }

    @Override
    public String getColumnName(int column) {
        return columns.get(column).name;
    }

    @Override
    public Class<?> getColumnClass(int column) {
        return columns.get(column).type;
    }

    @Override
    public Object getValueAt(int row, int column) {
        return columns.get(column).extractor.apply(rows.get(row));
    }

    @Override
    public boolean isCellEditable(int row, int column) {
        return false;
    }
}
