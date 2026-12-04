package frs.test;

import frs.presentation.common.FlightTable;
import org.junit.jupiter.api.Test;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import static org.junit.jupiter.api.Assertions.*;

class FlightTableTest {
    private FlightTable sample() {
        return new FlightTable(new DefaultTableModel(
                new Object[][]{{"A & B -> <Toronto>", "2027-01-15 17:45"}},
                new String[]{"Route", "Departure"}));
    }

    @Test void reorderingKeepsRawValuesAndReadableTimes() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            FlightTable t = sample();
            t.moveColumn(0, 1);
            t.fitColumns();
            t.setSize(t.getPreferredSize());
            t.doLayout();
            assertEquals("A & B -> <Toronto>", t.getValueAt(0, 1));
            for (int c = 0; c < 2; c++) {
                JLabel cell = (JLabel)t.prepareRenderer(t.getCellRenderer(0, c), 0, c);
                assertTrue(cell.getText().contains(c == 0 ? "<br>17:45" : "&lt;Toronto&gt;"));
                var bounds = t.getCellRect(0, c, false);
                assertTrue(bounds.width >= cell.getPreferredSize().width);
                assertTrue(bounds.height >= cell.getPreferredSize().height);
            }
        });
    }

    @Test void longRoutesScrollAndWiderWindowsFill() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            FlightTable t = sample();
            t.setValueAt("Vancouver International Airport -> Toronto Pearson International Airport", 0, 0);
            t.fitColumns();
            JScrollPane pane = new JScrollPane(t);
            pane.setSize(180, 150);
            pane.doLayout();
            assertTrue(pane.getHorizontalScrollBar().isVisible());
            pane.setSize(t.getPreferredSize().width + 100, 150);
            pane.doLayout();
            assertFalse(pane.getHorizontalScrollBar().isVisible());
            assertTrue(t.getScrollableTracksViewportWidth());
        });
    }

    @Test void emptyRefreshShrinksColumnsAndKeepsHeaders() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            FlightTable t = sample();
            t.fitColumns();
            int width = t.getPreferredSize().width;
            ((DefaultTableModel)t.getModel()).setRowCount(0);
            t.fitColumns();
            assertTrue(t.getPreferredSize().width < width);
            assertTrue(t.getPreferredSize().width >= t.getTableHeader().getPreferredSize().width);
        });
    }
}
