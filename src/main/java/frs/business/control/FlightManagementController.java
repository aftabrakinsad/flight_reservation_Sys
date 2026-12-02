package frs.business.control;

import frs.business.domain.Flight;
import frs.data.dao.FlightDAO;
import frs.util.Validation;

import java.time.LocalDateTime;
import java.util.List;

/** Control class for the Admin "manage flights" use case (FR 3.4). */
public class FlightManagementController {
    private final FlightDAO flightDAO;
    private final BookingController bookingController;

    public FlightManagementController(FlightDAO flightDAO, BookingController bookingController) {
        this.flightDAO = flightDAO;
        this.bookingController = bookingController;
    }

    public List<Flight> findAll() {
        return flightDAO.findAll();
    }

    public Flight addFlight(String flightNumber, String airline, String origin, String destination,
                             LocalDateTime departure, LocalDateTime arrival, int aircraftId, double price) {
        validate(flightNumber, airline, origin, destination, departure, arrival, price);
        return flightDAO.insert(flightNumber, airline, origin, destination, departure, arrival, aircraftId, price);
    }

    public void updateFlight(Flight flight) {
        validate(flight.getFlightNumber(), flight.getAirline(), flight.getOrigin(), flight.getDestination(),
                flight.getDepartureDateTime(), flight.getArrivalDateTime(), flight.getPrice());
        flightDAO.update(flight);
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
        if (departure == null || arrival == null || !arrival.isAfter(departure)) {
            throw new IllegalArgumentException("Arrival must be after departure.");
        }
        if (price <= 0) {
            throw new IllegalArgumentException("Price must be a positive number.");
        }
    }

    /** Airline-cancelled: every affected passenger is cancelled and refunded in the same step. */
    public void cancelFlight(Flight flight) {
        flight.setStatus(Flight.Status.CANCELLED);
        flightDAO.update(flight);
        bookingController.cancelReservationsForCancelledFlight(flight.getId());
    }

    public void removeFlight(int flightId) {
        flightDAO.delete(flightId);
    }
}
