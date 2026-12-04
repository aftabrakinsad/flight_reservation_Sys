package frs.presentation.customer;

import frs.app.SessionManager;
import frs.business.control.BookingController;
import frs.business.control.FlightSearchController;
import frs.business.control.PaymentController;
import frs.business.control.PromotionController;
import frs.presentation.common.DepartureRefresh;
import frs.presentation.common.Refreshable;
import frs.business.domain.Aircraft;
import frs.business.domain.Airport;
import frs.business.domain.Flight;
import frs.business.domain.Promotion;
import frs.business.domain.Reservation;
import frs.business.domain.Seat;
import frs.presentation.common.AutoCompleteField;
import frs.presentation.common.Theme;
import frs.util.DateTimeUtil;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.event.ListSelectionListener;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Boundary class for the "Browse/select a flight" use case (FR 3.1) and the
 * entry point into booking (FR 3.2/3.5): seat selection -> review (with promo
 * code) -> create -> payment if needed -> confirmation.
 */
public class FlightSearchPanel extends JPanel implements Refreshable {
    private final DepartureRefresh departures = new DepartureRefresh(this, this::refresh);
    private static final String[] COLUMNS = {
            "Flight #", "Airline", "Origin", "Destination", "Departure", "Arrival", "Seats Left", "Price"
    };
    private static final int DEBOUNCE_MS = 200;

    private final FlightSearchController controller;
    private final BookingController bookingController;
    private final PaymentController paymentController;
    private final PromotionController promotionController;
    private final int customerId;
    private final int bookedByUserId;
    private final Map<String, Airport> airportsByCode = new HashMap<>();
    private final DefaultTableModel tableModel;
    private final JTable resultsTable;
    private final JLabel statusLabel = new JLabel(" ");
    private final JLabel banner = new JLabel();
    private final java.util.function.Consumer<Promotion> offerListener = this::showOffer;
    private final Timer debounceTimer;
    private List<Flight> currentResults = new ArrayList<>();

    private final AutoCompleteField<Airport> originField;
    private final AutoCompleteField<Airport> destinationField;
    private final AutoCompleteField<String> airlineField;
    private final JSpinner dateSpinner;
    private final JCheckBox anyDateCheckBox = new JCheckBox("Any date", true);
    private final JButton bookButton = new JButton("Book Selected Flight");
    private final java.util.function.Supplier<String> passengerNameSupplier;

    public FlightSearchPanel(FlightSearchController controller, BookingController bookingController,
                              PaymentController paymentController, PromotionController promotionController,
                              int customerId, int bookedByUserId) {
        this(controller, bookingController, paymentController, promotionController, customerId, bookedByUserId,
                () -> SessionManager.getInstance().getCurrentCustomer() != null
                        ? SessionManager.getInstance().getCurrentCustomer().getFullName() : "");
    }

    /** passengerNameSupplier lets an Agent booking on a customer's behalf supply that customer's name,
     *  instead of the logged-in session's own (the agent's) customer record, which would be wrong/absent. */
    public FlightSearchPanel(FlightSearchController controller, BookingController bookingController,
                              PaymentController paymentController, PromotionController promotionController,
                              int customerId, int bookedByUserId, java.util.function.Supplier<String> passengerNameSupplier) {
        this.controller = controller;
        this.bookingController = bookingController;
        this.paymentController = paymentController;
        this.promotionController = promotionController;
        this.customerId = customerId;
        this.bookedByUserId = bookedByUserId;
        this.passengerNameSupplier = passengerNameSupplier;
        setLayout(new BorderLayout());
        setBackground(Color.WHITE);
        setBorder(new EmptyBorder(16, 16, 16, 16));

        List<Airport> airports = controller.listAirports();
        airports.forEach(a -> airportsByCode.put(a.getCode(), a));
        List<String> airlines = controller.listAirlines();

        debounceTimer = new Timer(DEBOUNCE_MS, e -> runSearch());
        debounceTimer.setRepeats(false);
        Runnable scheduleSearch = debounceTimer::restart;

        originField = new AutoCompleteField<>(airports, Airport::toString, a -> a.getCode() + " " + a.getCity());
        originField.setOnChange(scheduleSearch);
        destinationField = new AutoCompleteField<>(airports, Airport::toString, a -> a.getCode() + " " + a.getCity());
        destinationField.setOnChange(scheduleSearch);
        airlineField = new AutoCompleteField<>(airlines, s -> s, s -> s);
        airlineField.setOnChange(scheduleSearch);

        dateSpinner = new JSpinner(new SpinnerDateModel());
        dateSpinner.setEditor(new JSpinner.DateEditor(dateSpinner, "yyyy-MM-dd"));
        dateSpinner.setEnabled(false);
        dateSpinner.addChangeListener(e -> scheduleSearch.run());
        anyDateCheckBox.setOpaque(false);
        anyDateCheckBox.addActionListener(e -> {
            dateSpinner.setEnabled(!anyDateCheckBox.isSelected());
            scheduleSearch.run();
        });

        JPanel north = new JPanel(new BorderLayout());
        north.setOpaque(false);
        north.add(buildPromoBanner(), BorderLayout.NORTH);
        north.add(buildSearchForm(), BorderLayout.SOUTH);
        add(north, BorderLayout.NORTH);

        tableModel = new DefaultTableModel(COLUMNS, 0) {
            @Override
            public boolean isCellEditable(int row, int column) { return false; }
        };
        resultsTable = new JTable(tableModel);
        resultsTable.setRowHeight(26);
        resultsTable.getTableHeader().setFont(Theme.FONT_LABEL.deriveFont(Font.BOLD));
        resultsTable.setFont(Theme.FONT_LABEL);
        resultsTable.setFillsViewportHeight(true);
        resultsTable.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        ListSelectionListener updateBookButtonState = e -> {
            int row = resultsTable.getSelectedRow();
            bookButton.setEnabled(row >= 0 && row < currentResults.size() && currentResults.get(row).hasAnySeatsAvailable());
        };
        resultsTable.getSelectionModel().addListSelectionListener(updateBookButtonState);

        JPanel centerPanel = new JPanel(new BorderLayout());
        centerPanel.setOpaque(false);
        centerPanel.add(new JScrollPane(resultsTable), BorderLayout.CENTER);

        JPanel bottomPanel = new JPanel(new BorderLayout());
        bottomPanel.setOpaque(false);
        statusLabel.setForeground(Theme.MUTED_TEXT);
        statusLabel.setFont(Theme.FONT_LABEL);
        statusLabel.setBorder(new EmptyBorder(8, 2, 0, 0));
        bottomPanel.add(statusLabel, BorderLayout.WEST);

        bookButton.putClientProperty("JButton.buttonType", "roundRect");
        bookButton.setBackground(Theme.PRIMARY);
        bookButton.setForeground(Color.WHITE);
        bookButton.setFocusPainted(false);
        bookButton.setEnabled(false);
        bookButton.addActionListener(e -> onBookSelectedFlight());
        JPanel bookButtonRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        bookButtonRow.setOpaque(false);
        bookButtonRow.add(bookButton);
        bottomPanel.add(bookButtonRow, BorderLayout.EAST);

        centerPanel.add(bottomPanel, BorderLayout.SOUTH);

        add(centerPanel, BorderLayout.CENTER);

        runSearch(); // show all upcoming flights by default
    }

    @Override
    public void addNotify() {
        super.addNotify();
        promotionController.addOfferListener(offerListener);
        promotionController.getCurrentMonthPromotion().ifPresent(this::showOffer);
    }

    @Override
    public void removeNotify() {
        promotionController.removeOfferListener(offerListener);
        super.removeNotify();
    }

    private void showOffer(Promotion p) {
        banner.setText("This month: " + p.getTitle() + " — use code " + p.getCode()
                + " for " + p.getDiscountPercent() + "% off!");
    }

    private JComponent buildPromoBanner() {
        banner.setOpaque(true);
        banner.setBackground(new Color(0xFFF3CD));
        banner.setForeground(new Color(0x7A5A00));
        banner.setFont(Theme.FONT_LABEL.deriveFont(Font.BOLD));
        banner.setBorder(new EmptyBorder(8, 10, 8, 10));
        return banner;
    }

    private JPanel buildSearchForm() {
        JPanel form = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 8));
        form.setOpaque(false);

        form.add(labeled("Origin", originField));
        form.add(labeled("Destination", destinationField));
        form.add(labeled("Airline", airlineField));
        form.add(labeled("Date", dateSpinner));
        form.add(anyDateCheckBox);

        JButton resetButton = new JButton("Reset");
        resetButton.putClientProperty("JButton.buttonType", "roundRect");
        resetButton.setFocusPainted(false);
        resetButton.addActionListener(e -> resetForm());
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
        originField.clear();
        destinationField.clear();
        airlineField.clear();
        anyDateCheckBox.setSelected(true);
        dateSpinner.setEnabled(false);
        runSearch();
    }

    @Override
    public void refresh() { runSearch(); }

    void runSearch() {
        String origin = originField.getSelected() != null ? originField.getSelected().getCode() : originField.getText();
        String destination = destinationField.getSelected() != null ? destinationField.getSelected().getCode() : destinationField.getText();
        String airline = airlineField.getSelected() != null ? airlineField.getSelected() : airlineField.getText();

        LocalDate date = null;
        if (!anyDateCheckBox.isSelected()) {
            Date spinnerDate = (Date) dateSpinner.getValue();
            date = spinnerDate.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
        }

        List<Flight> flights = controller.searchFlights(origin, destination, date, airline);
        populateTable(flights);
    }

    private void populateTable(List<Flight> flights) {
        departures.track(flights);
        currentResults = flights;
        tableModel.setRowCount(0);
        bookButton.setEnabled(false);
        for (Flight flight : flights) {
            tableModel.addRow(new Object[]{
                    flight.getFlightNumber(),
                    flight.getAirline(),
                    formatAirport(flight.getOrigin()),
                    formatAirport(flight.getDestination()),
                    flight.getDepartureDateTime().format(DateTimeUtil.DISPLAY_FORMAT),
                    flight.getArrivalDateTime().format(DateTimeUtil.DISPLAY_FORMAT),
                    flight.hasAnySeatsAvailable() ? flight.getSeatsAvailable() : "Sold out",
                    String.format("$%.2f", flight.getPrice())
            });
        }
        statusLabel.setText(flights.isEmpty()
                ? "No flights match your search."
                : "Showing " + flights.size() + " flight" + (flights.size() == 1 ? "" : "s") + ".");
    }

    private String formatAirport(String code) {
        Airport airport = airportsByCode.get(code);
        return airport != null ? airport.toString() : code;
    }

    private void onBookSelectedFlight() {
        int row = resultsTable.getSelectedRow();
        if (row < 0 || row >= currentResults.size()) {
            return;
        }
        Flight flight = currentResults.get(row);
        if (!flight.hasAnySeatsAvailable()) {
            JOptionPane.showMessageDialog(this, "This flight is fully booked.", "No seats available",
                    JOptionPane.WARNING_MESSAGE);
            return;
        }
        Optional<Aircraft> aircraftOpt = controller.getAircraft(flight.getAircraftId());
        if (aircraftOpt.isEmpty()) {
            JOptionPane.showMessageDialog(this, "No aircraft is assigned to this flight.", "Booking failed", JOptionPane.ERROR_MESSAGE);
            return;
        }

        Window owner = SwingUtilities.getWindowAncestor(this);
        List<String> taken = bookingController.findTakenSeats(flight.getId());
        SeatSelectionDialog seatDialog = new SeatSelectionDialog(owner, aircraftOpt.get(), taken, null);
        seatDialog.setVisible(true);
        Optional<Seat> seatOpt = seatDialog.getSelectedSeat();
        if (seatOpt.isEmpty()) return;
        Seat seat = seatOpt.get();

        BookingReviewDialog reviewDialog = new BookingReviewDialog(owner, bookingController, flight, seat);
        reviewDialog.setVisible(true);
        if (!reviewDialog.isConfirmed()) return;

        try {
            Reservation reservation = bookingController.createBooking(customerId, flight.getId(), seat.getLabel(),
                    reviewDialog.getAppliedPromoCode(), bookedByUserId, reviewDialog.getReviewedTotal());

            if (!"CONFIRMED".equals(reservation.getStatus())) {
                PaymentDialog paymentDialog = PaymentDialog.forNewReservation(owner, paymentController,
                        reservation.getId(), reservation.getTotalPrice());
                paymentDialog.setVisible(true);
                if (!paymentDialog.wasApproved()) {
                    bookingController.abandon(reservation.getId());
                    runSearch();
                    return;
                }
                reservation = bookingController.findByIdOrThrow(reservation.getId());
            }

            String summary = bookingController.generateConfirmationSummary(reservation, passengerNameSupplier.get());
            new BookingConfirmationDialog(owner, reservation.getConfirmationCode(), summary).setVisible(true);
            runSearch(); // refresh so the updated seat count shows immediately
        } catch (IllegalArgumentException | IllegalStateException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Booking failed", JOptionPane.ERROR_MESSAGE);
        }
    }
}
