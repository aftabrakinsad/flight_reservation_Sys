package frs.presentation.admin;

import frs.business.control.AirportController;
import frs.business.domain.Airport;
import frs.presentation.common.ObjectTableModel;
import frs.presentation.common.Refreshable;
import frs.presentation.common.Theme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.LinkedHashMap;
import java.util.List;

/** Admin tab: list every airport, add/update/remove. */
public class AirportManagementView extends JPanel implements Refreshable {
    private final AirportController airportController;
    private final ObjectTableModel<Airport> tableModel;
    private final JTable table;
    private final JButton updateButton = new JButton("Update airport");
    private final JButton removeButton = new JButton("Remove airport");

    public AirportManagementView(AirportController airportController) {
        this.airportController = airportController;

        setLayout(new BorderLayout());
        setBackground(Color.WHITE);
        setBorder(new EmptyBorder(16, 16, 16, 16));

        LinkedHashMap<String, java.util.function.Function<Airport, Object>> columns = new LinkedHashMap<>();
        columns.put("Code", Airport::getCode);
        columns.put("City", Airport::getCity);
        tableModel = new ObjectTableModel<>(columns);
        table = new JTable(tableModel);
        table.setRowHeight(26);
        table.getTableHeader().setFont(Theme.FONT_LABEL.deriveFont(Font.BOLD));
        table.setFont(Theme.FONT_LABEL);
        table.setFillsViewportHeight(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getSelectionModel().addListSelectionListener(e -> updateButtonStates());

        add(new JScrollPane(table), BorderLayout.CENTER);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.setOpaque(false);
        JButton addButton = new JButton("Add airport");
        for (JButton b : List.of(addButton, updateButton, removeButton)) {
            b.putClientProperty("JButton.buttonType", "roundRect");
            b.setFocusPainted(false);
        }
        updateButton.setEnabled(false);
        removeButton.setEnabled(false);
        addButton.addActionListener(e -> onAdd());
        updateButton.addActionListener(e -> onUpdate());
        removeButton.addActionListener(e -> onRemove());
        buttons.add(addButton);
        buttons.add(updateButton);
        buttons.add(removeButton);
        add(buttons, BorderLayout.SOUTH);

        refresh();
    }

    private void updateButtonStates() {
        boolean selected = table.getSelectedRow() >= 0;
        updateButton.setEnabled(selected);
        removeButton.setEnabled(selected);
    }

    @Override
    public void refresh() {
        tableModel.setRows(airportController.findAll());
        updateButtonStates();
    }

    private void onAdd() {
        AirportFormDialog dialog = new AirportFormDialog(SwingUtilities.getWindowAncestor(this), null);
        dialog.setVisible(true);
        if (dialog.isSaved()) {
            try {
                airportController.addAirport(dialog.getCode(), dialog.getCity());
                refresh();
            } catch (RuntimeException ex) {
                String message = ex instanceof IllegalArgumentException ? ex.getMessage() : "That airport code already exists.";
                JOptionPane.showMessageDialog(this, message, "Add airport failed", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void onUpdate() {
        int row = table.getSelectedRow();
        if (row < 0) return;
        Airport selected = tableModel.getRow(row);
        AirportFormDialog dialog = new AirportFormDialog(SwingUtilities.getWindowAncestor(this), selected);
        dialog.setVisible(true);
        if (dialog.isSaved()) {
            try {
                airportController.updateAirport(new Airport(selected.getCode(), dialog.getCity()));
                refresh();
            } catch (RuntimeException ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Update airport failed", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void onRemove() {
        int row = table.getSelectedRow();
        if (row < 0) return;
        Airport selected = tableModel.getRow(row);
        int choice = JOptionPane.showConfirmDialog(this, "Remove airport " + selected + "?",
                "Remove Airport", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (choice != JOptionPane.YES_OPTION) return;
        try {
            airportController.removeAirport(selected.getCode());
            refresh();
        } catch (RuntimeException ex) {
            JOptionPane.showMessageDialog(this, "Cannot remove this airport: it is used by existing flights or routes.",
                    "Remove airport failed", JOptionPane.ERROR_MESSAGE);
        }
    }
}
