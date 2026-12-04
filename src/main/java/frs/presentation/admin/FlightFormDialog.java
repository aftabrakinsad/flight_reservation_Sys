package frs.presentation.admin;

import frs.business.domain.Aircraft;
import frs.business.domain.Airport;
import frs.business.domain.Flight;
import frs.presentation.common.Theme;
import frs.util.Validation;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;

/** Create/edit form for a Flight. {@code existing} is null to create, non-null to edit. */
public class FlightFormDialog extends JDialog {
    private final JTextField flightNumberField = new JTextField(10);
    private final JTextField airlineField = new JTextField(14);
    private final JComboBox<Airport> originCombo;
    private final JComboBox<Airport> destinationCombo;
    private final JSpinner departureSpinner = new JSpinner(new SpinnerDateModel());
    private final JSpinner arrivalSpinner = new JSpinner(new SpinnerDateModel());
    private final JComboBox<Aircraft> aircraftCombo;
    private final JTextField priceField = new JTextField(8);
    private final JLabel errorLabel = new JLabel(" ");

    private boolean saved = false;

    public FlightFormDialog(Window owner, Flight existing, List<Airport> airports, List<Aircraft> aircraft) {
        super(owner, existing == null ? "Add Flight" : "Update Flight", ModalityType.APPLICATION_MODAL);

        originCombo = new JComboBox<>(airports.toArray(new Airport[0]));
        destinationCombo = new JComboBox<>(airports.toArray(new Airport[0]));
        aircraftCombo = new JComboBox<>(aircraft.toArray(new Aircraft[0]));
        departureSpinner.setEditor(new JSpinner.DateEditor(departureSpinner, "yyyy-MM-dd HH:mm"));
        arrivalSpinner.setEditor(new JSpinner.DateEditor(arrivalSpinner, "yyyy-MM-dd HH:mm"));

        if (existing != null) {
            flightNumberField.setText(existing.getFlightNumber());
            airlineField.setText(existing.getAirline());
            selectByCode(originCombo, airports, existing.getOrigin());
            selectByCode(destinationCombo, airports, existing.getDestination());
            departureSpinner.setValue(toDate(existing.getDepartureDateTime()));
            arrivalSpinner.setValue(toDate(existing.getArrivalDateTime()));
            aircraft.stream().filter(a -> a.getId() == existing.getAircraftId()).findFirst().ifPresent(aircraftCombo::setSelectedItem);
            priceField.setText(String.valueOf(existing.getPrice()));
        }

        JPanel content = new JPanel(new BorderLayout(0, 12));
        content.setBorder(new EmptyBorder(20, 24, 16, 24));
        content.setBackground(Color.WHITE);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 4, 4, 4);
        gbc.anchor = GridBagConstraints.WEST;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        int row = 0;
        addRow(form, gbc, row++, "Flight number:", flightNumberField);
        addRow(form, gbc, row++, "Airline:", airlineField);
        addRow(form, gbc, row++, "Origin:", originCombo);
        addRow(form, gbc, row++, "Destination:", destinationCombo);
        addRow(form, gbc, row++, "Departure:", departureSpinner);
        addRow(form, gbc, row++, "Arrival:", arrivalSpinner);
        addRow(form, gbc, row++, "Aircraft:", aircraftCombo);
        addRow(form, gbc, row++, "Price:", priceField);
        content.add(form, BorderLayout.CENTER);

        errorLabel.setForeground(new Color(0xD64545));
        errorLabel.setFont(Theme.FONT_LABEL);

        JButton saveButton = new JButton(existing == null ? "Add flight" : "Save changes");
        saveButton.putClientProperty("JButton.buttonType", "roundRect");
        saveButton.setBackground(Theme.PRIMARY);
        saveButton.setForeground(Color.WHITE);
        saveButton.addActionListener(e -> onSave());
        JButton cancelButton = new JButton("Cancel");
        cancelButton.putClientProperty("JButton.buttonType", "roundRect");
        cancelButton.addActionListener(e -> dispose());

        JPanel south = new JPanel(new BorderLayout());
        south.setOpaque(false);
        south.add(errorLabel, BorderLayout.WEST);
        JPanel buttonRow = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttonRow.setOpaque(false);
        buttonRow.add(cancelButton);
        buttonRow.add(saveButton);
        south.add(buttonRow, BorderLayout.EAST);
        content.add(south, BorderLayout.SOUTH);

        setContentPane(content);
        pack();
        setMinimumSize(new Dimension(380, 360));
        setLocationRelativeTo(owner);
    }

    private void addRow(JPanel form, GridBagConstraints gbc, int row, String label, JComponent field) {
        gbc.gridy = row;
        gbc.gridx = 0;
        form.add(new JLabel(label), gbc);
        gbc.gridx = 1;
        form.add(field, gbc);
    }

    private void selectByCode(JComboBox<Airport> combo, List<Airport> airports, String code) {
        airports.stream().filter(a -> a.getCode().equals(code)).findFirst().ifPresent(combo::setSelectedItem);
    }

    private Date toDate(LocalDateTime dt) {
        return Date.from(dt.atZone(ZoneId.systemDefault()).toInstant());
    }

    private LocalDateTime toLocalDateTime(JSpinner spinner) {
        return ((Date) spinner.getValue()).toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime();
    }

    private void onSave() {
        Airport origin = (Airport) originCombo.getSelectedItem();
        Airport destination = (Airport) destinationCombo.getSelectedItem();
        Aircraft aircraft = (Aircraft) aircraftCombo.getSelectedItem();
        LocalDateTime departure = toLocalDateTime(departureSpinner);
        LocalDateTime arrival = toLocalDateTime(arrivalSpinner);

        if (Validation.isBlank(flightNumberField.getText())) { errorLabel.setText("Flight number is required."); return; }
        if (Validation.isBlank(airlineField.getText())) { errorLabel.setText("Airline is required."); return; }
        if (origin == null || destination == null || origin.getCode().equals(destination.getCode())) {
            errorLabel.setText("Origin and destination must be different."); return;
        }
        if (!arrival.isAfter(departure)) { errorLabel.setText("Arrival must be after departure."); return; }
        if (aircraft == null) { errorLabel.setText("An aircraft is required."); return; }
        double price;
        try {
            java.math.BigDecimal entered = new java.math.BigDecimal(priceField.getText().trim());
            if (entered.stripTrailingZeros().scale() > 2) {
                throw new IllegalArgumentException("Enter at most two decimal places.");
            }
            price = entered.doubleValue();
            Flight.requireValidPrice(price);
        } catch (NumberFormatException ex) {
            errorLabel.setText("Enter a numeric price.");
            return;
        } catch (IllegalArgumentException ex) {
            errorLabel.setText(ex.getMessage());
            return;
        }

        flightNumber = flightNumberField.getText().trim();
        airline = airlineField.getText().trim();
        this.origin = origin;
        this.destination = destination;
        this.departure = departure;
        this.arrival = arrival;
        this.aircraft = aircraft;
        this.price = price;
        saved = true;
        dispose();
    }

    private String flightNumber;
    private String airline;
    private Airport origin;
    private Airport destination;
    private LocalDateTime departure;
    private LocalDateTime arrival;
    private Aircraft aircraft;
    private double price;

    public boolean isSaved() { return saved; }
    public String getFlightNumber() { return flightNumber; }
    public String getAirline() { return airline; }
    public Airport getOrigin() { return origin; }
    public Airport getDestination() { return destination; }
    public LocalDateTime getDeparture() { return departure; }
    public LocalDateTime getArrival() { return arrival; }
    public Aircraft getAircraft() { return aircraft; }
    public double getPrice() { return price; }
}
