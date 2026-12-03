package frs.presentation.customer;

import frs.business.control.BookingController;
import frs.business.control.ModificationQuote;
import frs.business.control.PaymentController;
import frs.business.control.FlightSearchController;
import frs.business.domain.Aircraft;
import frs.business.domain.Flight;
import frs.business.domain.Reservation;
import frs.business.domain.Seat;
import frs.presentation.common.Theme;
import frs.util.DateTimeUtil;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.ItemEvent;
import java.util.List;
import java.util.Optional;

public class ModifyReservationDialog extends JDialog {
    private final BookingController bookingController;
    private final FlightSearchController flightSearchController;
    private final PaymentController paymentController;
    private final Reservation reservation;

    private final JComboBox<Flight> flightCombo;
    private final JLabel seatLabel = new JLabel();
    private final JLabel fareDifferenceLabel = new JLabel();
    private String chosenSeatLabel;
    private boolean applied = false;

    public ModifyReservationDialog(Window owner, BookingController bookingController,
                                    FlightSearchController flightSearchController,
                                    PaymentController paymentController, Reservation reservation,
                                    Flight currentFlight) {
        super(owner, "Modify Reservation", ModalityType.APPLICATION_MODAL);
        this.bookingController = bookingController;
        this.flightSearchController = flightSearchController;
        this.paymentController = paymentController;
        this.reservation = reservation;
        this.chosenSeatLabel = reservation.getSeatLabel();

        List<Flight> sameRouteFlights = flightSearchController
                .searchFlights(currentFlight.getOrigin(), currentFlight.getDestination(), null, null);

        JPanel content = new JPanel(new BorderLayout(0, 12));
        content.setBorder(new EmptyBorder(20, 24, 16, 24));
        content.setBackground(Color.WHITE);

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 4, 4, 4);
        gbc.anchor = GridBagConstraints.WEST;
        gbc.fill = GridBagConstraints.HORIZONTAL;

        flightCombo = new JComboBox<>(sameRouteFlights.toArray(new Flight[0]));
        flightCombo.setRenderer((list, value, index, isSelected, hasFocus) -> new JLabel(
                value.getAirline() + " " + value.getFlightNumber() + " ("
                        + value.getDepartureDateTime().format(DateTimeUtil.DISPLAY_FORMAT) + ")"));
        sameRouteFlights.stream().filter(f -> f.getId() == reservation.getFlightId()).findFirst()
                .ifPresent(flightCombo::setSelectedItem);
        flightCombo.addItemListener(e -> {
            if (e.getStateChange() == ItemEvent.SELECTED) {
                // switching flights clears the previously-chosen seat
                chosenSeatLabel = null;
                seatLabel.setText("(choose a seat)");
                fareDifferenceLabel.setText(" ");
            }
        });

        JButton chooseSeatButton = new JButton("Choose seat");
        chooseSeatButton.putClientProperty("JButton.buttonType", "roundRect");
        chooseSeatButton.addActionListener(e -> onChooseSeat());

        int row = 0;
        gbc.gridy = row++; gbc.gridx = 0;
        form.add(new JLabel("Flight:"), gbc);
        gbc.gridx = 1;
        form.add(flightCombo, gbc);

        gbc.gridy = row++; gbc.gridx = 0;
        form.add(new JLabel("Seat:"), gbc);
        JPanel seatRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        seatRow.setOpaque(false);
        seatLabel.setText(reservation.getSeatLabel() + " (" + reservation.getSeatClass() + ")");
        seatRow.add(seatLabel);
        seatRow.add(chooseSeatButton);
        gbc.gridx = 1;
        form.add(seatRow, gbc);

        gbc.gridy = row++; gbc.gridx = 0;
        form.add(new JLabel("Fare difference:"), gbc);
        fareDifferenceLabel.setFont(Theme.FONT_LABEL.deriveFont(Font.BOLD));
        gbc.gridx = 1;
        form.add(fareDifferenceLabel, gbc);

        content.add(form, BorderLayout.CENTER);

        JButton applyButton = new JButton("Apply change");
        applyButton.putClientProperty("JButton.buttonType", "roundRect");
        applyButton.setBackground(Theme.PRIMARY);
        applyButton.setForeground(Color.WHITE);
        applyButton.addActionListener(e -> onApplyChange());
        JButton closeButton = new JButton("Close");
        closeButton.putClientProperty("JButton.buttonType", "roundRect");
        closeButton.addActionListener(e -> dispose());

        JPanel buttonRow = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttonRow.setOpaque(false);
        buttonRow.add(closeButton);
        buttonRow.add(applyButton);
        content.add(buttonRow, BorderLayout.SOUTH);

        setContentPane(content);
        refreshFareDifference();
        pack();
        setMinimumSize(new Dimension(420, 220));
        setLocationRelativeTo(owner);
    }

    private Flight selectedFlight() { return (Flight) flightCombo.getSelectedItem(); }

    private void onChooseSeat() {
        Flight selected = selectedFlight();
        if (selected == null) return;
        Optional<Aircraft> aircraftOpt = flightSearchController.getAircraft(selected.getAircraftId());
        if (aircraftOpt.isEmpty()) return;
        List<String> taken = bookingController.findTakenSeats(selected.getId());
        boolean sameFlight = selected.getId() == reservation.getFlightId();
        String exempt = sameFlight ? reservation.getSeatLabel() : null;
        SeatSelectionDialog dialog = new SeatSelectionDialog(this, aircraftOpt.get(), taken, exempt);
        dialog.setVisible(true);
        dialog.getSelectedSeat().ifPresent(seat -> {
            chosenSeatLabel = seat.getLabel();
            seatLabel.setText(seat.getLabel() + " (" + seat.getSeatClass() + ")");
            refreshFareDifference();
        });
    }

    private void refreshFareDifference() {
        Flight selected = selectedFlight();
        if (selected == null || chosenSeatLabel == null) {
            fareDifferenceLabel.setText("—");
            return;
        }
        try {
            ModificationQuote quote = bookingController.quoteModification(reservation, selected.getId(), chosenSeatLabel);
            double diff = quote.getFareDifference();
            if (Math.abs(diff) < 0.005) {
                fareDifferenceLabel.setText("No change");
            } else if (diff > 0) {
                fareDifferenceLabel.setText(String.format("$%.2f to pay", diff));
            } else {
                fareDifferenceLabel.setText(String.format("$%.2f to refund", -diff));
            }
        } catch (IllegalArgumentException | IllegalStateException ex) {
            fareDifferenceLabel.setText(ex.getMessage());
        }
    }

    private void onApplyChange() {
        Flight selected = selectedFlight();
        if (selected == null || chosenSeatLabel == null) {
            JOptionPane.showMessageDialog(this, "Choose a flight and seat first.", "Modify Reservation", JOptionPane.WARNING_MESSAGE);
            return;
        }
        double chargedAmount = 0;
        try {
            ModificationQuote quote = bookingController.quoteModification(reservation, selected.getId(), chosenSeatLabel);
            if (quote.getFareDifference() > 0) {
                PaymentDialog paymentDialog = PaymentDialog.forFareDifference(this, paymentController,
                        reservation.getId(), quote.getFareDifference());
                paymentDialog.setVisible(true);
                if (!paymentDialog.wasApproved()) {
                    return;
                }
                chargedAmount = quote.getFareDifference();
            }
            bookingController.applyModification(reservation.getId(), selected.getId(), chosenSeatLabel);
            applied = true;
            JOptionPane.showMessageDialog(this, "Reservation updated.", "Modify Reservation", JOptionPane.INFORMATION_MESSAGE);
            dispose();
        } catch (RuntimeException ex) {
            // The fare-difference charge above already went through (e.g. the seat was taken
            // by someone else in the meantime, or an unexpected error struck after charging) --
            // refund it so the customer isn't charged for a change that never actually happened.
            if (chargedAmount > 0) {
                paymentController.refund(reservation.getId(), chargedAmount);
            }
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Modification failed", JOptionPane.ERROR_MESSAGE);
        }
    }

    public boolean wasApplied() { return applied; }
}
