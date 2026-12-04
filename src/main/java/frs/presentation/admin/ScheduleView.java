package frs.presentation.admin;

import frs.business.control.AirportController;
import frs.business.control.FlightManagementController;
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
import java.util.Map;

/** Read-only full flight schedule, shared by the Admin and Agent dashboards. */
public class ScheduleView extends JPanel implements Refreshable {
    private final DepartureRefresh departures = new DepartureRefresh(this, this::refresh);
    private final FlightManagementController flightController;
    private final AirportController airportController;
    private final ObjectTableModel<Flight> tableModel;
    private final Map<String, Airport> airportsByCode = new HashMap<>();

    public ScheduleView(FlightManagementController flightController, AirportController airportController) {
        this.flightController = flightController;
        this.airportController = airportController;

        setLayout(new BorderLayout());
        setBackground(Color.WHITE);
        setBorder(new EmptyBorder(16, 16, 16, 16));

        LinkedHashMap<String, java.util.function.Function<Flight, Object>> columns = new LinkedHashMap<>();
        columns.put("Flight", Flight::getFlightNumber);
        columns.put("Airline", Flight::getAirline);
        columns.put("Route", f -> formatAirport(f.getOrigin()) + " -> " + formatAirport(f.getDestination()));
        columns.put("Departs", f -> f.getDepartureDateTime().format(DateTimeUtil.DISPLAY_FORMAT));
        columns.put("Arrives", f -> f.getArrivalDateTime().format(DateTimeUtil.DISPLAY_FORMAT));
        columns.put("Seats left", Flight::getSeatsAvailable);
        columns.put("Status", Flight::getStatus);
        tableModel = new ObjectTableModel<>(columns);
        JTable table = new JTable(tableModel);
        table.setRowHeight(26);
        table.getTableHeader().setFont(Theme.FONT_LABEL.deriveFont(Font.BOLD));
        table.setFont(Theme.FONT_LABEL);
        table.setFillsViewportHeight(true);

        add(new JScrollPane(table), BorderLayout.CENTER);
        refresh();
    }

    private String formatAirport(String code) {
        Airport airport = airportsByCode.get(code);
        return airport != null ? airport.toString() : code;
    }

    @Override
    public void refresh() {
        airportsByCode.clear();
        airportController.findAll().forEach(a -> airportsByCode.put(a.getCode(), a));
        var flights = flightController.findAll();
        departures.track(flights);
        tableModel.setRows(flights);
    }
}
