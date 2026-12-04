package frs.business.control;

import frs.business.domain.Aircraft;
import frs.business.domain.Flight;
import frs.business.domain.Reservation;
import frs.business.domain.Role;
import frs.data.dao.AircraftDAO;
import frs.data.dao.FlightDAO;
import frs.data.dao.ReservationDAO;
import frs.data.dao.RouteDAO;
import frs.data.db.TransactionManager;
import frs.util.Validation;

import java.time.LocalDateTime;
import java.util.List;

/** Control class for the Admin "manage flights" use case (FR 3.4). */
public class FlightManagementController {
    private final FlightDAO flightDAO;
    private final AircraftDAO aircraftDAO;
    private final ReservationDAO reservationDAO;
    private final RouteDAO routeDAO;
    private final BookingController bookingController;

    public FlightManagementController(FlightDAO flightDAO, AircraftDAO aircraftDAO, ReservationDAO reservationDAO,
                                       RouteDAO routeDAO, BookingController bookingController) {
        this.flightDAO = flightDAO;
        this.aircraftDAO = aircraftDAO;
        this.reservationDAO = reservationDAO;
        this.routeDAO = routeDAO;
        this.bookingController = bookingController;
    }

    public List<Flight> findAll() {
        return flightDAO.findAll();
    }

    public Flight addFlight(String flightNumber, String airline, String origin, String destination,
                             LocalDateTime departure, LocalDateTime arrival, int aircraftId, double price) {
        AccessControl.requireRole(Role.ADMIN);
        validate(flightNumber, airline, origin, destination, departure, arrival, price);
        return flightDAO.insert(flightNumber, airline, origin, destination, departure, arrival, aircraftId, price);
    }

    public void updateFlight(Flight flight) {
        AccessControl.requireRole(Role.ADMIN);
        validate(flight.getFlightNumber(), flight.getAirline(), flight.getOrigin(), flight.getDestination(),
                flight.getDepartureDateTime(), flight.getArrivalDateTime(), flight.getPrice());
        requireNoStrandedBookings(flight);
        flightDAO.update(flight);
    }

    /** Reassigning to a different (or reshaped) aircraft must not strand an active reservation's seat. */
    private void requireNoStrandedBookings(Flight flight) {
        List<Reservation> active = reservationDAO.findByFlight(flight.getId()).stream()
                .filter(r -> "PENDING_PAYMENT".equals(r.getStatus()) || "CONFIRMED".equals(r.getStatus()))
                .toList();
        if (active.isEmpty()) {
            return;
        }
        Aircraft newAircraft = aircraftDAO.findById(flight.getAircraftId())
                .orElseThrow(() -> new IllegalArgumentException("Aircraft not found."));
        for (Reservation reservation : active) {
            if (newAircraft.findSeat(reservation.getSeatLabel()).isEmpty()) {
                throw new IllegalStateException("Cannot reassign this flight: reservation "
                        + reservation.getConfirmationCode() + " holds seat " + reservation.getSeatLabel()
                        + ", which doesn't exist on " + newAircraft.getModel() + ".");
            }
        }
    }

    /** Enforced here, not just in FlightFormDialog, so a caller that bypasses the UI can't skip it. */
    private void validate(String flightNumber, String airline, String origin, String destination,
                           LocalDateTime departure, LocalDateTime arrival, double price) {
        if (Validation.isBlank(flightNumber)) {
            throw new IllegalArgumentException("Flight number is required.");
        }
        if (Validation.isBlank(airline)) {
            throw new IllegalArgumentException("Airline is required.");
        }
        if (origin == null || destination == null || origin.equals(destination)) {
            throw new IllegalArgumentException("Origin and destination must be different.");
        }
        if (routeDAO.findByAirports(origin, destination).isEmpty()) {
            throw new IllegalArgumentException("There is no route from " + origin + " to " + destination
                    + ". Add it on the Routes tab first.");
        }
        if (departure == null || arrival == null || !arrival.isAfter(departure)) {
            throw new IllegalArgumentException("Arrival must be after departure.");
        }
        if (price <= 0) {
            throw new IllegalArgumentException("Price must be a positive number.");
        }
    }

    /**
     * Airline-cancelled: every affected passenger is cancelled and refunded in the same step.
     * Wrapped in one transaction so a failure partway through (e.g. a refund failing) can't
     * leave the flight marked CANCELLED with its bookings still active and unpaid-back.
     */
    public void cancelFlight(Flight flight) {
        AccessControl.requireRole(Role.ADMIN);
        TransactionManager.inTransaction(() -> {
            flight.setStatus(Flight.Status.CANCELLED);
            flightDAO.update(flight);
            bookingController.cancelReservationsForCancelledFlight(flight.getId());
        });
    }

    public void removeFlight(int flightId) {
        AccessControl.requireRole(Role.ADMIN);
        flightDAO.delete(flightId);
    }
}
