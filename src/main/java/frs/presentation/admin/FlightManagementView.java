package frs.presentation.admin;

import frs.business.control.AircraftController;
import frs.business.control.AirportController;
import frs.business.control.FlightManagementController;
import frs.business.domain.Aircraft;
import frs.business.domain.Airport;
import frs.business.domain.Flight;
import frs.presentation.common.ObjectTableModel;
import frs.presentation.common.DepartureRefresh;
import frs.presentation.common.Refreshable;
import frs.presentation.common.Theme;
import frs.util.DateTimeUtil;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Admin tab: list every flight, add/update/cancel/remove. */
public class FlightManagementView extends JPanel implements Refreshable {
    private final DepartureRefresh departures = new DepartureRefresh(this, this::refresh);
    private final FlightManagementController flightController;
    private final AirportController airportController;
    private final AircraftController aircraftController;
    private final ObjectTableModel<Flight> tableModel;
    private final JTable table;
    private final Map<String, Airport> airportsByCode = new HashMap<>();
    private final Map<Integer, Aircraft> aircraftById = new HashMap<>();

    private final JButton updateButton = new JButton("Update flight");
    private final JButton cancelButton = new JButton("Cancel flight");
    private final JButton removeButton = new JButton("Remove flight");

    public FlightManagementView(FlightManagementController flightController, AirportController airportController,
                                 AircraftController aircraftController) {
        this.flightController = flightController;
        this.airportController = airportController;
        this.aircraftController = aircraftController;

        setLayout(new BorderLayout());
        setBackground(Color.WHITE);
        setBorder(new EmptyBorder(16, 16, 16, 16));

        LinkedHashMap<String, java.util.function.Function<Flight, Object>> columns = new LinkedHashMap<>();
        columns.put("Flight", Flight::getFlightNumber);
        columns.put("Airline", Flight::getAirline);
        columns.put("Route", f -> formatAirport(f.getOrigin()) + " -> " + formatAirport(f.getDestination()));
        columns.put("Aircraft", f -> aircraftById.containsKey(f.getAircraftId()) ? aircraftById.get(f.getAircraftId()).getModel() : "—");
        columns.put("Departs", f -> f.getDepartureDateTime().format(DateTimeUtil.DISPLAY_FORMAT));
        columns.put("Arrives", f -> f.getArrivalDateTime().format(DateTimeUtil.DISPLAY_FORMAT));
        columns.put("Price", f -> String.format("$%.2f", f.getPrice()));
        columns.put("Status", Flight::getStatus);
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
        JButton addButton = new JButton("Add flight");
        for (JButton b : List.of(addButton, updateButton, cancelButton, removeButton)) {
            b.putClientProperty("JButton.buttonType", "roundRect");
            b.setFocusPainted(false);
        }
        updateButton.setEnabled(false);
        cancelButton.setEnabled(false);
        removeButton.setEnabled(false);
        addButton.addActionListener(e -> onAdd());
        updateButton.addActionListener(e -> onUpdate());
        cancelButton.addActionListener(e -> onCancelFlight());
        removeButton.addActionListener(e -> onRemove());
        buttons.add(addButton);
        buttons.add(updateButton);
        buttons.add(cancelButton);
        buttons.add(removeButton);
        add(buttons, BorderLayout.SOUTH);

        refresh();
    }

    private void updateButtonStates() {
        boolean selected = table.getSelectedRow() >= 0;
        boolean upcoming = selected && tableModel.getRow(table.getSelectedRow()).isUpcoming();
        updateButton.setEnabled(upcoming);
        cancelButton.setEnabled(upcoming);
        removeButton.setEnabled(selected);
    }

    private String formatAirport(String code) {
        Airport airport = airportsByCode.get(code);
        return airport != null ? airport.toString() : code;
    }

    @Override
    public void refresh() {
        airportsByCode.clear();
        airportController.findAll().forEach(a -> airportsByCode.put(a.getCode(), a));
        aircraftById.clear();
        aircraftController.findAll().forEach(a -> aircraftById.put(a.getId(), a));
        var flights = flightController.findAll();
        departures.track(flights);
        tableModel.setRows(flights);
        updateButtonStates();
    }

    private void onAdd() {
        FlightFormDialog dialog = new FlightFormDialog(SwingUtilities.getWindowAncestor(this), null,
                airportController.findAll(), aircraftController.findAll());
        dialog.setVisible(true);
        if (dialog.isSaved()) {
            try {
                flightController.addFlight(dialog.getFlightNumber(), dialog.getAirline(), dialog.getOrigin().getCode(),
                        dialog.getDestination().getCode(), dialog.getDeparture(), dialog.getArrival(),
                        dialog.getAircraft().getId(), dialog.getPrice());
                refresh();
            } catch (RuntimeException ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Add flight failed", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void onUpdate() {
        int row = table.getSelectedRow();
        if (row < 0) return;
        Flight selected = tableModel.getRow(row);
        FlightFormDialog dialog = new FlightFormDialog(SwingUtilities.getWindowAncestor(this), selected,
                airportController.findAll(), aircraftController.findAll());
        dialog.setVisible(true);
        if (dialog.isSaved()) {
            try {
                Flight updated = new Flight(selected.getId(), dialog.getFlightNumber(), dialog.getAirline(),
                        dialog.getOrigin().getCode(), dialog.getDestination().getCode(), dialog.getDeparture(),
                        dialog.getArrival(), dialog.getAircraft().getId(), dialog.getPrice(), selected.getStatus(),
                        selected.getSeatsAvailable());
                flightController.updateFlight(updated);
                refresh();
            } catch (RuntimeException ex) {
                JOptionPane.showMessageDialog(this, ex.getMessage(), "Update flight failed", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void onCancelFlight() {
        int row = table.getSelectedRow();
        if (row < 0) return;
        Flight selected = tableModel.getRow(row);
        int choice = JOptionPane.showConfirmDialog(this,
                "Cancel flight " + selected.getFlightNumber() + "? This affects any existing reservations.",
                "Cancel Flight", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (choice != JOptionPane.YES_OPTION) return;
        try {
            flightController.cancelFlight(selected);
            refresh();
        } catch (RuntimeException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Cancel flight failed", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void onRemove() {
        int row = table.getSelectedRow();
        if (row < 0) return;
        Flight selected = tableModel.getRow(row);
        int choice = JOptionPane.showConfirmDialog(this,
                "Permanently remove flight " + selected.getFlightNumber() + "?",
                "Remove Flight", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (choice != JOptionPane.YES_OPTION) return;
        try {
            flightController.removeFlight(selected.getId());
            refresh();
        } catch (RuntimeException ex) {
            JOptionPane.showMessageDialog(this, "Cannot remove this flight: it has existing reservations.",
                    "Remove flight failed", JOptionPane.ERROR_MESSAGE);
        }
    }
}
