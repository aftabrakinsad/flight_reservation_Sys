package frs.presentation.admin;

import frs.business.control.AirportController;
import frs.business.control.RouteController;
import frs.business.domain.Airport;
import frs.business.domain.Route;
import frs.presentation.common.ObjectTableModel;
import frs.presentation.common.Refreshable;
import frs.presentation.common.Theme;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Admin tab: list every route, add or remove one. Flights can only be scheduled on these routes. */
public class RouteManagementView extends JPanel implements Refreshable {
    private final RouteController routeController;
    private final AirportController airportController;
    private final ObjectTableModel<Route> tableModel;
    private final JTable table;
    private final JButton removeButton = new JButton("Remove route");
    private Map<String, String> citiesByCode = Map.of();

    public RouteManagementView(RouteController routeController, AirportController airportController) {
        this.routeController = routeController;
        this.airportController = airportController;

        setLayout(new BorderLayout());
        setBackground(Color.WHITE);
        setBorder(new EmptyBorder(16, 16, 16, 16));

        LinkedHashMap<String, Function<Route, Object>> columns = new LinkedHashMap<>();
        columns.put("Origin", r -> describe(r.getOrigin()));
        columns.put("Destination", r -> describe(r.getDestination()));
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
        JButton addButton = new JButton("Add route");
        for (JButton b : List.of(addButton, removeButton)) {
            b.putClientProperty("JButton.buttonType", "roundRect");
            b.setFocusPainted(false);
        }
        removeButton.setEnabled(false);
        addButton.addActionListener(e -> onAdd());
        removeButton.addActionListener(e -> onRemove());
        buttons.add(addButton);
        buttons.add(removeButton);
        add(buttons, BorderLayout.SOUTH);

        refresh();
    }

    private String describe(String code) {
        String city = citiesByCode.get(code);
        return city == null ? code : city + " (" + code + ")";
    }

    private void updateButtonStates() {
        removeButton.setEnabled(table.getSelectedRow() >= 0);
    }

    @Override
    public void refresh() {
        citiesByCode = airportController.findAll().stream()
                .collect(Collectors.toMap(Airport::getCode, Airport::getCity, (a, b) -> a));
        tableModel.setRows(routeController.findAll());
        updateButtonStates();
    }

    private void onAdd() {
        RouteFormDialog dialog = new RouteFormDialog(SwingUtilities.getWindowAncestor(this), airportController.findAll());
        dialog.setVisible(true);
        if (dialog.isSaved()) {
            try {
                routeController.addRoute(dialog.getOrigin().getCode(), dialog.getDestination().getCode());
                refresh();
            } catch (RuntimeException ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Add route failed", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void onRemove() {
        int row = table.getSelectedRow();
        if (row < 0) return;
        Route selected = tableModel.getRow(row);
        int choice = JOptionPane.showConfirmDialog(this, "Remove route " + selected + "?",
                "Remove Route", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (choice != JOptionPane.YES_OPTION) return;
        try {
            routeController.removeRoute(selected.getId());
            refresh();
        } catch (RuntimeException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Remove route failed", JOptionPane.ERROR_MESSAGE);
        }
    }
}
