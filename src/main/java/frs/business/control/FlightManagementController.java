package frs.business.control;

import frs.business.domain.Aircraft;
import frs.business.domain.Flight;
import frs.business.domain.Reservation;
import frs.business.domain.Role;
import frs.data.dao.AircraftDAO;
import frs.data.dao.FlightDAO;
import frs.data.dao.ReservationDAO;
import frs.data.db.TransactionManager;
import frs.util.Validation;

import java.time.LocalDateTime;
import java.util.List;

/** Control class for the Admin "manage flights" use case (FR 3.4). */
public class FlightManagementController {
    private final FlightDAO flightDAO;
    private final AircraftDAO aircraftDAO;
    private final ReservationDAO reservationDAO;
    private final BookingController bookingController;

    public FlightManagementController(FlightDAO flightDAO, AircraftDAO aircraftDAO, ReservationDAO reservationDAO,
                                       BookingController bookingController) {
        this.flightDAO = flightDAO;
        this.aircraftDAO = aircraftDAO;
        this.reservationDAO = reservationDAO;
        this.bookingController = bookingController;
    }

    public List<Flight> findAll() {
        return flightDAO.findAll();
    }

    public Flight addFlight(String flightNumber, String airline, String origin, String destination,
                             LocalDateTime departure, LocalDateTime arrival, int aircraftId, double price) {
        AccessControl.requireRole(Role.ADMIN);
        validate(flightNumber, airline, origin, destination, departure, arrival, price);
        return TransactionManager.inTransaction(() -> {
            requireUniqueDeparture(null, flightNumber, airline, origin, destination, departure);
            return flightDAO.insert(flightNumber, airline, origin, destination, departure, arrival, aircraftId, price);
        });
    }

    public void updateFlight(Flight flight) {
        AccessControl.requireRole(Role.ADMIN);
        validate(flight.getFlightNumber(), flight.getAirline(), flight.getOrigin(), flight.getDestination(),
                flight.getDepartureDateTime(), flight.getArrivalDateTime(), flight.getPrice());
        TransactionManager.inTransaction(() -> {
            Flight stored = requireUpcoming(flight.getId());
            if (flight.getStatus() != stored.getStatus()) {
                throw new IllegalStateException("Use Cancel flight to cancel a scheduled flight.");
            }
            List<Reservation> bookings = reservationDAO.findByFlight(flight.getId());
            if (!bookings.isEmpty() && (!stored.getOrigin().equals(flight.getOrigin())
                    || !stored.getDestination().equals(flight.getDestination()))) {
                throw new IllegalStateException("This flight has booking history. Create a new flight for a different route.");
            }
            requireUniqueDeparture(flight.getId(), flight.getFlightNumber(), flight.getAirline(),
                    flight.getOrigin(), flight.getDestination(), flight.getDepartureDateTime());
            requireNoStrandedBookings(flight, bookings);
            flightDAO.update(flight);
        });
    }

    // Aircraft entries describe reusable layouts. Identify a service by carrier, number,
    // route and stored departure second. A cancelled service may be replaced.
    private void requireUniqueDeparture(Integer editingId, String number, String airline,
                                        String origin, String destination, LocalDateTime departure) {
        for (Flight other : flightDAO.findAll()) {
            if (editingId != null && other.getId() == editingId) continue;
            if (other.getStatus() == Flight.Status.SCHEDULED
                    && other.getFlightNumber().trim().equalsIgnoreCase(number.trim())
                    && other.getAirline().trim().equalsIgnoreCase(airline.trim())
                    && other.getOrigin().equalsIgnoreCase(origin)
                    && other.getDestination().equalsIgnoreCase(destination)
                    && other.getDepartureDateTime().equals(departure.withNano(0))) {
                throw new IllegalArgumentException("This flight is already scheduled on that route at that time.");
            }
        }
    }

    private Flight requireUpcoming(int id) {
        Flight stored = flightDAO.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Flight not found."));
        if (!stored.isUpcoming()) {
            throw new IllegalStateException("Only future scheduled flights can be changed or cancelled.");
        }
        return stored;
    }

    /** Reassigning to a different (or reshaped) aircraft must not strand an active reservation's seat. */
    private void requireNoStrandedBookings(Flight flight, List<Reservation> bookings) {
        List<Reservation> active = bookings.stream()
                .filter(r -> "PENDING_PAYMENT".equals(r.getStatus()) || "CONFIRMED".equals(r.getStatus()))
                .toList();
        if (active.isEmpty()) {
            return;
        }
        Aircraft newAircraft = aircraftDAO.findById(flight.getAircraftId())
                .orElseThrow(() -> new IllegalArgumentException("Aircraft not found."));
        for (Reservation reservation : active) {
            newAircraft.requireCompatibleSeat(reservation);
        }
    }

    /** Enforced here, not just in FlightFormDialog, so a caller that bypasses the UI can't skip it. */
    private void validate(String flightNumber, String airline, String origin, String destination,
                           LocalDateTime departure, LocalDateTime arrival, double price) {
        // SQLite stores whole seconds. Validate the times that will survive a reload.
        if (departure != null) departure = departure.withNano(0);
        if (arrival != null) arrival = arrival.withNano(0);
        if (Validation.isBlank(flightNumber)) {
            throw new IllegalArgumentException("Flight number is required.");
        }
        if (Validation.isBlank(airline)) {
            throw new IllegalArgumentException("Airline is required.");
        }
        if (origin == null || destination == null || origin.equals(destination)) {
            throw new IllegalArgumentException("Origin and destination must be different.");
        }
        if (departure == null || arrival == null || !arrival.isAfter(departure)) {
            throw new IllegalArgumentException("Arrival must be after departure.");
        }
        if (!departure.isAfter(LocalDateTime.now())) {
            throw new IllegalArgumentException("Choose a future departure and a later arrival.");
        }
        Flight.requireValidPrice(price);
    }

    /**
     * Airline-cancelled: every affected passenger is cancelled and refunded in the same step.
     * Wrapped in one transaction so a failure partway through (e.g. a refund failing) can't
     * leave the flight marked CANCELLED with its bookings still active and unpaid-back.
     */
    public void cancelFlight(Flight flight) {
        AccessControl.requireRole(Role.ADMIN);
        TransactionManager.inTransaction(() -> {
            Flight stored = requireUpcoming(flight.getId());
            stored.setStatus(Flight.Status.CANCELLED);
            flightDAO.update(stored);
            bookingController.cancelReservationsForCancelledFlight(flight.getId());
        });
    }

    public void removeFlight(int flightId) {
        AccessControl.requireRole(Role.ADMIN);
        flightDAO.delete(flightId);
    }
}
