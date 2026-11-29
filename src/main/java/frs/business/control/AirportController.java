package frs.business.control;

import frs.business.domain.Airport;
import frs.data.dao.AirportDAO;

import java.util.List;

/** Control class for the Admin "manage airports" use case (FR 3.4). */
public class AirportController {
    private final AirportDAO airportDAO;

    public AirportController(AirportDAO airportDAO) {
        this.airportDAO = airportDAO;
    }

    public List<Airport> findAll() {
        return airportDAO.findAll();
    }

    public Airport addAirport(String code, String city) {
        return airportDAO.insert(code.toUpperCase(), city);
    }

    public void updateAirport(Airport airport) {
        airportDAO.update(airport);
    }

    public void removeAirport(String code) {
        airportDAO.delete(code);
    }
}
