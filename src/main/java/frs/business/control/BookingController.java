package frs.business.control;

import frs.business.domain.Flight;
import frs.business.domain.Payment;
import frs.business.domain.Reservation;
import frs.data.dao.FlightDAO;
import frs.data.dao.PaymentDAO;
import frs.data.dao.ReservationDAO;
import frs.util.ConfirmationCodeGenerator;

import java.util.List;
import java.util.Optional;

/**
 * Control class for the "Book a flight" use case. Each reservation's lifecycle
 * is driven through frs.business.state.ReservationState; this controller never
 * flips a status string directly, it calls the domain object's confirm()/cancel().
 */
public class BookingController {
    private final ReservationDAO reservationDAO;
    private final FlightDAO flightDAO;
    private final PaymentDAO paymentDAO;

    public BookingController(ReservationDAO reservationDAO, FlightDAO flightDAO, PaymentDAO paymentDAO) {
        this.reservationDAO = reservationDAO;
        this.flightDAO = flightDAO;
        this.paymentDAO = paymentDAO;
    }

    public Reservation createReservation(int customerId, int flightId, int seats, Integer createdByUserId) {
        Flight flight = flightDAO.findById(flightId)
                .orElseThrow(() -> new IllegalArgumentException("Flight not found"));
        if (!flight.hasAvailability(seats)) {
            throw new IllegalStateException("Not enough available seats on this flight");
        }
        double totalPrice = flight.getPrice() * seats;
        String code = ConfirmationCodeGenerator.generate();
        Reservation reservation = reservationDAO.insert(code, customerId, flightId, seats, totalPrice, createdByUserId);
        flightDAO.updateAvailableSeats(flightId, flight.getAvailableSeats() - seats);
        return reservation;
    }

    public Reservation confirmReservation(int reservationId) {
        Reservation reservation = requireReservation(reservationId);
        reservation.confirm();
        reservationDAO.updateStatus(reservationId, reservation.getStatus());
        return reservation;
    }

    public Reservation cancelReservation(int reservationId) {
        Reservation reservation = requireReservation(reservationId);
        reservation.cancel();
        reservationDAO.updateStatus(reservationId, reservation.getStatus());
        flightDAO.findById(reservation.getFlightId()).ifPresent(flight ->
                flightDAO.updateAvailableSeats(flight.getId(), flight.getAvailableSeats() + reservation.getSeatsBooked()));
        return reservation;
    }

    public Reservation modifyReservation(int reservationId, int newFlightId, int newSeats) {
        Reservation reservation = requireReservation(reservationId);
        Optional<Payment> payment = paymentDAO.findByReservationId(reservationId);
        if (payment.isPresent() && !"UNPAID".equals(payment.get().getStatus())) {
            throw new IllegalStateException("Reservation can no longer be modified once it has been paid");
        }
        Flight oldFlight = flightDAO.findById(reservation.getFlightId())
                .orElseThrow(() -> new IllegalStateException("Original flight no longer exists"));
        Flight newFlight = flightDAO.findById(newFlightId)
                .orElseThrow(() -> new IllegalArgumentException("Flight not found"));
        if (newFlightId != oldFlight.getId() && !newFlight.hasAvailability(newSeats)) {
            throw new IllegalStateException("Not enough available seats on the selected flight");
        } else if (newFlightId == oldFlight.getId()
                && newSeats > oldFlight.getAvailableSeats() + reservation.getSeatsBooked()) {
            throw new IllegalStateException("Not enough available seats on the selected flight");
        }

        flightDAO.updateAvailableSeats(oldFlight.getId(), oldFlight.getAvailableSeats() + reservation.getSeatsBooked());
        Flight refreshedNewFlight = flightDAO.findById(newFlightId).orElseThrow();
        flightDAO.updateAvailableSeats(newFlightId, refreshedNewFlight.getAvailableSeats() - newSeats);

        double newTotalPrice = refreshedNewFlight.getPrice() * newSeats;
        reservationDAO.updateSeatsAndFlight(reservationId, newFlightId, newSeats, newTotalPrice);
        return requireReservation(reservationId);
    }

    public String generateConfirmationSummary(Reservation reservation) {
        Flight flight = flightDAO.findById(reservation.getFlightId()).orElse(null);
        StringBuilder sb = new StringBuilder();
        sb.append("Confirmation code: ").append(reservation.getConfirmationCode()).append('\n');
        if (flight != null) {
            sb.append(flight.getAirline()).append(' ').append(flight.getFlightNumber())
                    .append(": ").append(flight.getOrigin()).append(" -> ").append(flight.getDestination()).append('\n')
                    .append("Departure: ").append(flight.getDepartureDateTime()).append('\n');
        }
        sb.append("Seats: ").append(reservation.getSeatsBooked()).append('\n');
        sb.append("Total: $").append(String.format("%.2f", reservation.getTotalPrice())).append('\n');
        sb.append("Status: ").append(reservation.getStatus());
        return sb.toString();
    }

    public List<Reservation> findByCustomer(int customerId) {
        return reservationDAO.findByCustomer(customerId);
    }

    public List<Reservation> findAll() {
        return reservationDAO.findAll();
    }

    private Reservation requireReservation(int reservationId) {
        return reservationDAO.findById(reservationId)
                .orElseThrow(() -> new IllegalArgumentException("Reservation not found"));
    }
}
