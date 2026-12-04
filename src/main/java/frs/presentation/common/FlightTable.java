package frs.presentation.common;

import javax.swing.*;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableColumn;
import javax.swing.table.TableModel;
import java.awt.*;
import java.awt.event.MouseEvent;
import java.util.Objects;

/** Keep the model's original values for selection and search. Only the display wraps. */
public final class FlightTable extends JTable {
    private int requiredWidth;

    public FlightTable(TableModel model) {
        super(model);
        setFont(Theme.FONT_LABEL);
        getTableHeader().setFont(Theme.FONT_LABEL.deriveFont(Font.BOLD));
        setFillsViewportHeight(true);
        setDefaultRenderer(Object.class, new Cell());
        ToolTipManager.sharedInstance().registerComponent(this);
    }

    /** Call once after loading a batch, including when filtering down to zero rows. */
    public void fitColumns() {
        int width = 0;
        int height = getFontMetrics(getFont()).getHeight() + 10;
        var header = getTableHeader().getDefaultRenderer();
        for (int col = 0; col < getColumnCount(); col++) {
            TableColumn column = getColumnModel().getColumn(col);
            int widest = header.getTableCellRendererComponent(this, column.getHeaderValue(),
                    false, false, -1, col).getPreferredSize().width;
            for (int row = 0; row < getRowCount(); row++) {
                Dimension size = prepareRenderer(getCellRenderer(row, col), row, col).getPreferredSize();
                widest = Math.max(widest, size.width);
                height = Math.max(height, size.height + 8);
            }
            int minimum = widest + getColumnModel().getColumnMargin() + 8;
            column.setMinWidth(minimum);
            column.setPreferredWidth(minimum);
            width += minimum;
        }
        requiredWidth = width;
        setRowHeight(height);
        revalidate();
    }

    // Fill a wide viewport and allow horizontal scrolling when the content needs more room.
    @Override
    public boolean getScrollableTracksViewportWidth() {
        return getParent() == null || getParent().getWidth() >= requiredWidth;
    }

    @Override
    public String getToolTipText(MouseEvent event) {
        int row = rowAtPoint(event.getPoint());
        int col = columnAtPoint(event.getPoint());
        if (row < 0 || col < 0) return null;
        return "<html>" + escape(Objects.toString(getValueAt(row, col), "")) + "</html>";
    }

    private static String escape(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private static String display(String column, String value) {
        String text = escape(value);
        return switch (column) {
            case "Route" -> text.replace(" -&gt; ", "<br>→ ").replace(" → ", "<br>→ ");
            case "Departure", "Arrival", "Departs", "Arrives" -> text.replaceFirst(" ", "<br>");
            case "Flight" -> text.replaceFirst(" ([^ ]+)$", "<br>$1");
            case "Seat" -> text.replace(" (", "<br>(");
            default -> text;
        };
    }

    private static final class Cell extends DefaultTableCellRenderer {
        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                                                        boolean focus, int row, int col) {
            String text = display(table.getColumnName(col), Objects.toString(value, ""));
            return super.getTableCellRendererComponent(table, text.contains("<br>") || text.contains("&")
                    ? "<html>" + text + "</html>" : text,
                    selected, focus, row, col);
        }
    }
}
