package frs.business.control;

import frs.business.domain.Flight;
import frs.data.dao.FlightDAO;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public class FlightSearchController {
    private final FlightDAO flightDAO;

    public FlightSearchController(FlightDAO flightDAO) {
        this.flightDAO = flightDAO;
    }

    public List<Flight> searchFlights(String origin, String destination, LocalDate date, String airline) {
        return flightDAO.search(origin, destination, date, airline);
    }

    public List<Flight> allFlights() {
        return flightDAO.findAll();
    }

    public Optional<Flight> getFlightDetails(int flightId) {
        return flightDAO.findById(flightId);
    }
}
