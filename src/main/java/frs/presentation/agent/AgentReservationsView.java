package frs.presentation.agent;

import frs.business.control.BookingController;
import frs.business.control.CustomerController;
import frs.business.control.FlightSearchController;
import frs.business.control.PaymentController;
import frs.business.domain.Airport;
import frs.business.domain.Customer;
import frs.business.domain.Flight;
import frs.business.domain.Payment;
import frs.business.domain.Reservation;
import frs.presentation.common.ObjectTableModel;
import frs.presentation.common.FlightTable;
import frs.presentation.common.Refreshable;
import frs.presentation.common.Theme;
import frs.presentation.customer.BookingConfirmationDialog;
import frs.presentation.customer.ModifyReservationDialog;
import frs.util.DateTimeUtil;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Agent tab: every reservation across all customers, searchable, with the same actions as "My Reservations". */
public class AgentReservationsView extends JPanel implements Refreshable {
    private final BookingController bookingController;
    private final FlightSearchController flightSearchController;
    private final PaymentController paymentController;
    private final CustomerController customerController;
    private final Map<String, Airport> airportsByCode = new HashMap<>();
    private final Map<Integer, Flight> flightsById = new HashMap<>();
    private final Map<Integer, String> customerNames = new HashMap<>();

    private final JTextField searchField = new JTextField(20);
    private final ObjectTableModel<Reservation> tableModel;
    private final FlightTable table;
    private final JButton confirmationButton = new JButton("Confirmation");
    private final JButton paymentsButton = new JButton("Payments");
    private final JButton modifyButton = new JButton("Modify");
    private final JButton cancelButton = new JButton("Cancel Reservation");

    private List<Reservation> allReservations = List.of();

    public AgentReservationsView(BookingController bookingController, FlightSearchController flightSearchController,
                                  PaymentController paymentController, CustomerController customerController) {
        this.bookingController = bookingController;
        this.flightSearchController = flightSearchController;
        this.paymentController = paymentController;
        this.customerController = customerController;

        setLayout(new BorderLayout(0, 8));
        setBackground(Color.WHITE);
        setBorder(new EmptyBorder(16, 16, 16, 16));

        JPanel searchRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        searchRow.setOpaque(false);
        searchRow.add(new JLabel("Search (confirmation code or passenger):"));
        searchRow.add(searchField);
        searchField.getDocument().addDocumentListener((SimpleDocListener) e -> applyFilter());
        add(searchRow, BorderLayout.NORTH);

        LinkedHashMap<String, java.util.function.Function<Reservation, Object>> columns = new LinkedHashMap<>();
        columns.put("Confirmation", Reservation::getConfirmationCode);
        columns.put("Passenger", r -> customerNames.getOrDefault(r.getCustomerId(), "—"));
        columns.put("Flight", this::flightLabel);
        columns.put("Route", this::routeLabel);
        columns.put("Departure", this::departureLabel);
        columns.put("Seat", r -> r.getSeatLabel() + " (" + r.getSeatClass() + ")");
        columns.put("Total", r -> String.format("$%.2f", r.getTotalPrice()));
        columns.put("Status", Reservation::getStatus);
        tableModel = new ObjectTableModel<>(columns);
        table = new FlightTable(tableModel);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getSelectionModel().addListSelectionListener(e -> updateButtonStates());
        add(new JScrollPane(table), BorderLayout.CENTER);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.setOpaque(false);
        for (JButton b : List.of(confirmationButton, paymentsButton, modifyButton, cancelButton)) {
            b.putClientProperty("JButton.buttonType", "roundRect");
            b.setFocusPainted(false);
            b.setEnabled(false);
        }
        confirmationButton.addActionListener(e -> onShowConfirmation());
        paymentsButton.addActionListener(e -> onShowPayments());
        modifyButton.addActionListener(e -> onModify());
        cancelButton.addActionListener(e -> onCancel());
        buttons.add(confirmationButton);
        buttons.add(paymentsButton);
        buttons.add(modifyButton);
        buttons.add(cancelButton);
        add(buttons, BorderLayout.SOUTH);

        refresh();
    }

    private String flightLabel(Reservation r) {
        return Optional.ofNullable(flightsById.get(r.getFlightId()))
                .map(f -> f.getAirline() + " " + f.getFlightNumber()).orElse("—");
    }

    private String routeLabel(Reservation r) {
        return Optional.ofNullable(flightsById.get(r.getFlightId()))
                .map(f -> formatAirport(f.getOrigin()) + " -> " + formatAirport(f.getDestination())).orElse("—");
    }

    private String departureLabel(Reservation r) {
        return Optional.ofNullable(flightsById.get(r.getFlightId()))
                .map(f -> f.getDepartureDateTime().format(DateTimeUtil.DISPLAY_FORMAT)).orElse("—");
    }

    private String formatAirport(String code) {
        Airport airport = airportsByCode.get(code);
        return airport != null ? airport.toString() : code;
    }

    @Override
    public void refresh() {
        airportsByCode.clear();
        flightSearchController.listAirports().forEach(a -> airportsByCode.put(a.getCode(), a));
        flightsById.clear();
        flightSearchController.allFlights().forEach(f -> flightsById.put(f.getId(), f));
        customerNames.clear();
        for (Customer c : customerController.findAll()) {
            customerNames.put(c.getId(), c.getFullName());
        }
        allReservations = bookingController.findAll();
        applyFilter();
    }

    private void applyFilter() {
        String query = searchField.getText().trim().toLowerCase();
        List<Reservation> filtered = query.isEmpty() ? allReservations : allReservations.stream()
                .filter(r -> r.getConfirmationCode().toLowerCase().contains(query)
                        || customerNames.getOrDefault(r.getCustomerId(), "").toLowerCase().contains(query))
                .toList();
        tableModel.setRows(filtered);
        table.fitColumns();
        updateButtonStates();
    }

    private Reservation selected() {
        int row = table.getSelectedRow();
        return row < 0 ? null : tableModel.getRow(row);
    }

    private void updateButtonStates() {
        Reservation reservation = selected();
        if (reservation == null) {
            confirmationButton.setEnabled(false);
            paymentsButton.setEnabled(false);
            modifyButton.setEnabled(false);
            cancelButton.setEnabled(false);
            return;
        }
        confirmationButton.setEnabled(true);
        paymentsButton.setEnabled(true);
        modifyButton.setEnabled(bookingController.canModify(reservation));
        cancelButton.setEnabled("CONFIRMED".equals(reservation.getStatus()) || "PENDING_PAYMENT".equals(reservation.getStatus()));
    }

    private void onShowConfirmation() {
        Reservation row = selected();
        if (row == null) return;
        Reservation fresh = bookingController.findByIdOrThrow(row.getId());
        String passengerName = customerNames.getOrDefault(fresh.getCustomerId(), "");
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
                        .append("</td><td>").append(p.getStatus()).append("</td></tr>");
            }
            html.append("</table>");
        }
        html.append("</body></html>");
        JOptionPane.showMessageDialog(this, new JLabel(html.toString()), "Payment History", JOptionPane.PLAIN_MESSAGE);
    }

    private void onModify() {
        Reservation reservation = selected();
        if (reservation == null) return;
        Optional<Flight> currentFlight = flightSearchController.getFlightDetails(reservation.getFlightId());
        if (currentFlight.isEmpty()) return;
        ModifyReservationDialog dialog = new ModifyReservationDialog(SwingUtilities.getWindowAncestor(this),
                bookingController, flightSearchController, reservation, currentFlight.get());
        dialog.setVisible(true);
        if (dialog.wasApplied()) refresh();
    }

    private void onCancel() {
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

    @FunctionalInterface
    private interface SimpleDocListener extends DocumentListener {
        void onChange(DocumentEvent e);
        @Override default void insertUpdate(DocumentEvent e) { onChange(e); }
        @Override default void removeUpdate(DocumentEvent e) { onChange(e); }
        @Override default void changedUpdate(DocumentEvent e) { onChange(e); }
    }
}
