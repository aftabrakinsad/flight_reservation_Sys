package frs.presentation.common;

import javax.swing.table.AbstractTableModel;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.function.Function;

/**
 * A JTable model built from a column-name -> extractor map instead of a
 * hand-rolled DefaultTableModel per screen. Every management view just
 * defines its columns and calls setRows(); Object's toString() is used for
 * cell display unless the extractor already returns a String.
 */
public class ObjectTableModel<T> extends AbstractTableModel {
    private final LinkedHashMap<String, Function<T, Object>> columns;
    private List<T> rows = List.of();

    public ObjectTableModel(LinkedHashMap<String, Function<T, Object>> columns) {
        this.columns = columns;
    }

    public void setRows(List<T> rows) {
        this.rows = rows;
        fireTableDataChanged();
    }

    public T getRow(int viewIndex) {
        return rows.get(viewIndex);
    }

    @Override
    public int getRowCount() { return rows.size(); }

    @Override
    public int getColumnCount() { return columns.size(); }

    @Override
    public String getColumnName(int column) {
        return columns.keySet().toArray(new String[0])[column];
    }

    @Override
    public Object getValueAt(int rowIndex, int columnIndex) {
        Function<T, Object> extractor = columns.values().toArray(new Function[0])[columnIndex];
        Object value = extractor.apply(rows.get(rowIndex));
        return value == null ? "" : value;
    }

    @Override
    public boolean isCellEditable(int rowIndex, int columnIndex) { return false; }
}
