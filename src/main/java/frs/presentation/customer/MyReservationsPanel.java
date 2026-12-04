package frs.presentation.customer;

import frs.app.SessionManager;
import frs.business.control.BookingController;
import frs.business.control.FlightSearchController;
import frs.business.control.PaymentController;
import frs.business.domain.Airport;
import frs.business.domain.Flight;
import frs.business.domain.Payment;
import frs.business.domain.Reservation;
import frs.presentation.common.Refreshable;
import frs.presentation.common.Theme;
import frs.util.DateTimeUtil;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Boundary class for viewing booking history and the cancel/modify half of FR 3.2 Booking Management. */
public class MyReservationsPanel extends JPanel implements Refreshable {
    private static final String[] COLUMNS = {
            "Confirmation", "Flight", "Route", "Departure", "Seat", "Total", "Status"
    };

    private final BookingController bookingController;
    private final FlightSearchController flightSearchController;
    private final PaymentController paymentController;
    private final int customerId;
    private final Map<String, Airport> airportsByCode = new HashMap<>();

    private final DefaultTableModel tableModel;
    private final JTable table;
    private final JLabel statusLabel = new JLabel(" ");
    private final JButton confirmationButton = new JButton("Confirmation");
    private final JButton paymentsButton = new JButton("Payments");
    private final JButton modifyButton = new JButton("Modify");
    private final JButton cancelButton = new JButton("Cancel Reservation");

    private List<Reservation> currentReservations = List.of();

    public MyReservationsPanel(BookingController bookingController, FlightSearchController flightSearchController,
                                PaymentController paymentController, int customerId) {
        this.bookingController = bookingController;
        this.flightSearchController = flightSearchController;
        this.paymentController = paymentController;
        this.customerId = customerId;
        flightSearchController.listAirports().forEach(a -> airportsByCode.put(a.getCode(), a));

        setLayout(new BorderLayout());
        setBackground(Color.WHITE);
        setBorder(new EmptyBorder(16, 16, 16, 16));

        tableModel = new DefaultTableModel(COLUMNS, 0) {
            @Override public boolean isCellEditable(int row, int col) { return false; }
        };
        table = new JTable(tableModel);
        table.setRowHeight(26);
        table.getTableHeader().setFont(Theme.FONT_LABEL.deriveFont(Font.BOLD));
        table.setFont(Theme.FONT_LABEL);
        table.setFillsViewportHeight(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getSelectionModel().addListSelectionListener(e -> updateButtonStates());

        add(new JScrollPane(table), BorderLayout.CENTER);

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setOpaque(false);
        statusLabel.setForeground(Theme.MUTED_TEXT);
        statusLabel.setFont(Theme.FONT_LABEL);
        statusLabel.setBorder(new EmptyBorder(8, 2, 0, 0));
        bottom.add(statusLabel, BorderLayout.WEST);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.setOpaque(false);
        for (JButton b : List.of(confirmationButton, paymentsButton, modifyButton, cancelButton)) {
            styleButton(b);
            b.setEnabled(false);
        }
        confirmationButton.addActionListener(e -> onShowConfirmation());
        paymentsButton.addActionListener(e -> onShowPayments());
        modifyButton.addActionListener(e -> onModifySelected());
        cancelButton.addActionListener(e -> onCancelSelected());
        buttons.add(confirmationButton);
        buttons.add(paymentsButton);
        buttons.add(modifyButton);
        buttons.add(cancelButton);
        bottom.add(buttons, BorderLayout.EAST);

        add(bottom, BorderLayout.SOUTH);

        refresh();
    }

    private void styleButton(JButton button) {
        button.putClientProperty("JButton.buttonType", "roundRect");
        button.setFocusPainted(false);
    }

    @Override
    public void refresh() {
        currentReservations = bookingController.findByCustomer(customerId);
        tableModel.setRowCount(0);
        for (Reservation r : currentReservations) {
            Optional<Flight> flightOpt = flightSearchController.getFlightDetails(r.getFlightId());
            String flightLabel = flightOpt.map(f -> f.getAirline() + " " + f.getFlightNumber()).orElse("—");
            String route = flightOpt.map(f -> formatAirport(f.getOrigin()) + " → " + formatAirport(f.getDestination()))
                    .orElse("—");
            String departure = flightOpt.map(f -> f.getDepartureDateTime().format(DateTimeUtil.DISPLAY_FORMAT)).orElse("—");
            tableModel.addRow(new Object[]{
                    r.getConfirmationCode(), flightLabel, route, departure,
                    r.getSeatLabel() + " (" + r.getSeatClass() + ")",
                    String.format("$%.2f", r.getTotalPrice()), r.getStatus()
            });
        }
        statusLabel.setText(currentReservations.isEmpty()
                ? "You have no reservations yet."
                : currentReservations.size() + " reservation" + (currentReservations.size() == 1 ? "" : "s") + ".");
        updateButtonStates();
    }

    private void updateButtonStates() {
        int row = table.getSelectedRow();
        if (row < 0) {
            confirmationButton.setEnabled(false);
            paymentsButton.setEnabled(false);
            modifyButton.setEnabled(false);
            cancelButton.setEnabled(false);
            return;
        }
        String status = currentReservations.get(row).getStatus();
        confirmationButton.setEnabled(true);
        paymentsButton.setEnabled(true);
        modifyButton.setEnabled(bookingController.canModify(currentReservations.get(row)));
        cancelButton.setEnabled("CONFIRMED".equals(status) || "PENDING_PAYMENT".equals(status));
    }

    private String formatAirport(String code) {
        Airport airport = airportsByCode.get(code);
        return airport != null ? airport.toString() : code;
    }

    private Reservation selected() {
        int row = table.getSelectedRow();
        return row < 0 ? null : currentReservations.get(row);
    }

    private void onShowConfirmation() {
        Reservation row = selected();
        if (row == null) return;
        Reservation fresh = bookingController.findByIdOrThrow(row.getId());
        String passengerName = SessionManager.getInstance().getCurrentCustomer() != null
                ? SessionManager.getInstance().getCurrentCustomer().getFullName() : "";
        String summary = bookingController.generateConfirmationSummary(fresh, passengerName);
        new BookingConfirmationDialog(SwingUtilities.getWindowAncestor(this), fresh.getConfirmationCode(), summary).setVisible(true);
    }

    private void onShowPayments() {
        Reservation row = selected();
        if (row == null) return;
        List<Payment> payments = paymentController.findByReservation(row.getId());
        StringBuilder html = new StringBuilder("<html><body style='width:360px'>");
        if (payments.isEmpty()) {
            html.append("No payment attempts yet.");
        } else {
            html.append("<table>");
            for (Payment p : payments) {
                html.append("<tr><td>").append(p.getTransactionDate() != null
                                ? p.getTransactionDate().format(DateTimeUtil.DISPLAY_FORMAT) : "—")
                        .append("</td><td>$").append(String.format("%.2f", p.getAmount()))
                        .append("</td><td>").append(p.getMethod())
                        .append("</td><td>**** ").append(p.getCardLast4())
                        .append("</td><td>").append(p.getStatus());
                if (p.getRefundedAmount() > 0) {
                    html.append(" (refunded $").append(String.format("%.2f", p.getRefundedAmount())).append(")");
                }
                html.append("</td></tr>");
            }
            html.append("</table>");
        }
        html.append("</body></html>");
        JOptionPane.showMessageDialog(this, new JLabel(html.toString()), "Payment History", JOptionPane.PLAIN_MESSAGE);
    }

    private void onCancelSelected() {
        Reservation reservation = selected();
        if (reservation == null) return;

        if ("PENDING_PAYMENT".equals(reservation.getStatus())) {
            int choice = JOptionPane.showConfirmDialog(this,
                    "Release the hold on reservation " + reservation.getConfirmationCode() + "?",
                    "Release Hold", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (choice != JOptionPane.YES_OPTION) return;
            bookingController.abandon(reservation.getId());
            refresh();
            return;
        }

        try {
            double refundPreview = bookingController.previewCancellation(reservation);
            int choice = JOptionPane.showConfirmDialog(this,
                    "Cancel reservation " + reservation.getConfirmationCode() + "?\nRefund: $"
                            + String.format("%.2f", refundPreview),
                    "Confirm Cancellation", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (choice != JOptionPane.YES_OPTION) return;

            double refunded = bookingController.cancelReservation(reservation.getId());
            refresh();
            JOptionPane.showMessageDialog(this, "Cancelled. Refunded: $" + String.format("%.2f", refunded),
                    "Cancellation Complete", JOptionPane.INFORMATION_MESSAGE);
        } catch (IllegalArgumentException | IllegalStateException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Cancellation failed", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void onModifySelected() {
        Reservation reservation = selected();
        if (reservation == null) return;
        Optional<Flight> currentFlight = flightSearchController.getFlightDetails(reservation.getFlightId());
        if (currentFlight.isEmpty()) {
            JOptionPane.showMessageDialog(this, "The original flight no longer exists.", "Modify Reservation", JOptionPane.WARNING_MESSAGE);
            return;
        }
        ModifyReservationDialog dialog = new ModifyReservationDialog(SwingUtilities.getWindowAncestor(this),
                bookingController, flightSearchController, paymentController, reservation, currentFlight.get());
        dialog.setVisible(true);
        if (dialog.wasApplied()) {
            refresh();
        }
    }
}
