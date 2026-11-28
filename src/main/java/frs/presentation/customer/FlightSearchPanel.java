package frs.presentation.customer;

import frs.business.control.FlightSearchController;
import frs.business.domain.Flight;
import frs.presentation.common.Theme;
import frs.util.DateTimeUtil;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;

/**
 * Boundary class for the "Browse/select a flight" use case (FR 3.1 Flight
 * Search and Viewing). Lets the user filter by origin, destination, date and
 * airline, and lists available seats/times/prices for matching flights.
 */
public class FlightSearchPanel extends JPanel {
    private static final String[] COLUMNS = {
            "Flight #", "Airline", "Origin", "Destination", "Departure", "Arrival", "Seats Left", "Price"
    };

    private final FlightSearchController controller;
    private final DefaultTableModel tableModel;
    private final JTable resultsTable;
    private final JLabel statusLabel = new JLabel(" ");

    private final JTextField originField = new JTextField(10);
    private final JTextField destinationField = new JTextField(10);
    private final JTextField airlineField = new JTextField(12);
    private final JSpinner dateSpinner;
    private final JCheckBox anyDateCheckBox = new JCheckBox("Any date", true);

    public FlightSearchPanel(FlightSearchController controller) {
        this.controller = controller;
        setLayout(new BorderLayout());
        setBackground(Color.WHITE);
        setBorder(new EmptyBorder(16, 16, 16, 16));

        dateSpinner = new JSpinner(new SpinnerDateModel());
        dateSpinner.setEditor(new JSpinner.DateEditor(dateSpinner, "yyyy-MM-dd"));
        dateSpinner.setEnabled(false);
        anyDateCheckBox.setOpaque(false);
        anyDateCheckBox.addActionListener(e -> dateSpinner.setEnabled(!anyDateCheckBox.isSelected()));

        add(buildSearchForm(), BorderLayout.NORTH);

        tableModel = new DefaultTableModel(COLUMNS, 0) {
            @Override
            public boolean isCellEditable(int row, int column) { return false; }
        };
        resultsTable = new JTable(tableModel);
        resultsTable.setRowHeight(26);
        resultsTable.getTableHeader().setFont(Theme.FONT_LABEL.deriveFont(Font.BOLD));
        resultsTable.setFont(Theme.FONT_LABEL);
        resultsTable.setFillsViewportHeight(true);

        JPanel centerPanel = new JPanel(new BorderLayout());
        centerPanel.setOpaque(false);
        centerPanel.add(new JScrollPane(resultsTable), BorderLayout.CENTER);

        statusLabel.setForeground(Theme.MUTED_TEXT);
        statusLabel.setFont(Theme.FONT_LABEL);
        statusLabel.setBorder(new EmptyBorder(8, 2, 0, 0));
        centerPanel.add(statusLabel, BorderLayout.SOUTH);

        add(centerPanel, BorderLayout.CENTER);

        runSearch(); // show all upcoming flights by default
    }

    private JPanel buildSearchForm() {
        JPanel form = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 8));
        form.setOpaque(false);

        form.add(labeled("Origin", originField));
        form.add(labeled("Destination", destinationField));
        form.add(labeled("Airline", airlineField));
        form.add(labeled("Date", dateSpinner));
        form.add(anyDateCheckBox);

        JButton searchButton = new JButton("Search");
        searchButton.putClientProperty("JButton.buttonType", "roundRect");
        searchButton.setBackground(Theme.PRIMARY);
        searchButton.setForeground(Color.WHITE);
        searchButton.setFocusPainted(false);
        searchButton.addActionListener(e -> runSearch());

        JButton resetButton = new JButton("Reset");
        resetButton.putClientProperty("JButton.buttonType", "roundRect");
        resetButton.setFocusPainted(false);
        resetButton.addActionListener(e -> resetForm());

        form.add(searchButton);
        form.add(resetButton);
        return form;
    }

    private JPanel labeled(String label, JComponent field) {
        JPanel panel = new JPanel(new BorderLayout(0, 2));
        panel.setOpaque(false);
        JLabel l = new JLabel(label);
        l.setFont(Theme.FONT_LABEL);
        panel.add(l, BorderLayout.NORTH);
        panel.add(field, BorderLayout.CENTER);
        return panel;
    }

    private void resetForm() {
        originField.setText("");
        destinationField.setText("");
        airlineField.setText("");
        anyDateCheckBox.setSelected(true);
        dateSpinner.setEnabled(false);
        runSearch();
    }

    private void runSearch() {
        String origin = originField.getText().trim();
        String destination = destinationField.getText().trim();
        String airline = airlineField.getText().trim();
        LocalDate date = null;
        if (!anyDateCheckBox.isSelected()) {
            Date spinnerDate = (Date) dateSpinner.getValue();
            date = spinnerDate.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
        }

        List<Flight> flights = controller.searchFlights(origin, destination, date, airline);
        populateTable(flights);
    }

    private void populateTable(List<Flight> flights) {
        tableModel.setRowCount(0);
        for (Flight flight : flights) {
            tableModel.addRow(new Object[]{
                    flight.getFlightNumber(),
                    flight.getAirline(),
                    flight.getOrigin(),
                    flight.getDestination(),
                    flight.getDepartureDateTime().format(DateTimeUtil.DISPLAY_FORMAT),
                    flight.getArrivalDateTime().format(DateTimeUtil.DISPLAY_FORMAT),
                    flight.getAvailableSeats(),
                    String.format("$%.2f", flight.getPrice())
            });
        }
        statusLabel.setText(flights.isEmpty()
                ? "No flights match your search."
                : "Showing " + flights.size() + " flight" + (flights.size() == 1 ? "" : "s") + ".");
    }
}
