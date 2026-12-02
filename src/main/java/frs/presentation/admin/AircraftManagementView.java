package frs.presentation.admin;

import frs.business.control.AircraftController;
import frs.business.domain.Aircraft;
import frs.presentation.common.ObjectTableModel;
import frs.presentation.common.Refreshable;
import frs.presentation.common.Theme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.LinkedHashMap;
import java.util.List;

/** Admin tab: list every aircraft layout, add/update/remove. */
public class AircraftManagementView extends JPanel implements Refreshable {
    private final AircraftController aircraftController;
    private final ObjectTableModel<Aircraft> tableModel;
    private final JTable table;
    private final JButton updateButton = new JButton("Update aircraft");
    private final JButton removeButton = new JButton("Remove aircraft");

    public AircraftManagementView(AircraftController aircraftController) {
        this.aircraftController = aircraftController;

        setLayout(new BorderLayout());
        setBackground(Color.WHITE);
        setBorder(new EmptyBorder(16, 16, 16, 16));

        LinkedHashMap<String, java.util.function.Function<Aircraft, Object>> columns = new LinkedHashMap<>();
        columns.put("Model", Aircraft::getModel);
        columns.put("Rows", Aircraft::getRows);
        columns.put("Seats/row", Aircraft::getSeatsPerRow);
        columns.put("First rows", Aircraft::getFirstRows);
        columns.put("Business rows", Aircraft::getBusinessRows);
        columns.put("Capacity", Aircraft::getCapacity);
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
        JButton addButton = new JButton("Add aircraft");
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
        tableModel.setRows(aircraftController.findAll());
        updateButtonStates();
    }

    private void onAdd() {
        AircraftFormDialog dialog = new AircraftFormDialog(SwingUtilities.getWindowAncestor(this), null);
        dialog.setVisible(true);
        if (dialog.isSaved()) {
            try {
                aircraftController.addAircraft(dialog.getModel(), dialog.getRows(), dialog.getSeatsPerRow(),
                        dialog.getFirstRows(), dialog.getBusinessRows());
                refresh();
            } catch (RuntimeException ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Add aircraft failed", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void onUpdate() {
        int row = table.getSelectedRow();
        if (row < 0) return;
        Aircraft selected = tableModel.getRow(row);
        AircraftFormDialog dialog = new AircraftFormDialog(SwingUtilities.getWindowAncestor(this), selected);
        dialog.setVisible(true);
        if (dialog.isSaved()) {
            try {
                aircraftController.updateAircraft(new Aircraft(selected.getId(), dialog.getModel(), dialog.getRows(),
                        dialog.getSeatsPerRow(), dialog.getFirstRows(), dialog.getBusinessRows()));
                refresh();
            } catch (RuntimeException ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Update aircraft failed", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void onRemove() {
        int row = table.getSelectedRow();
        if (row < 0) return;
        Aircraft selected = tableModel.getRow(row);
        int choice = JOptionPane.showConfirmDialog(this, "Remove aircraft " + selected.getModel() + "?",
                "Remove Aircraft", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (choice != JOptionPane.YES_OPTION) return;
        try {
            aircraftController.removeAircraft(selected.getId());
            refresh();
        } catch (RuntimeException ex) {
            JOptionPane.showMessageDialog(this, "Cannot remove this aircraft: it is used by existing flights.",
                    "Remove aircraft failed", JOptionPane.ERROR_MESSAGE);
        }
    }
}
