package frs.business.control;

import frs.business.domain.Flight;
import frs.data.dao.FlightDAO;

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
        return flightDAO.insert(flightNumber, airline, origin, destination, departure, arrival, aircraftId, price);
    }

    public void updateFlight(Flight flight) {
        flightDAO.update(flight);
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
