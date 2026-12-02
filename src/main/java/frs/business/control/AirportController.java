package frs.business.control;

import frs.business.domain.Airport;
import frs.business.domain.Role;
import frs.data.dao.AirportDAO;
import frs.util.Validation;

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
        AccessControl.requireRole(Role.ADMIN);
        validate(code, city);
        return airportDAO.insert(code.toUpperCase(), city);
    }

    public void updateAirport(Airport airport) {
        AccessControl.requireRole(Role.ADMIN);
        validate(airport.getCode(), airport.getCity());
        airportDAO.update(airport);
    }

    public void removeAirport(String code) {
        AccessControl.requireRole(Role.ADMIN);
        airportDAO.delete(code);
    }

    /** Enforced here, not just in AirportFormDialog, so a caller that bypasses the UI can't skip it. */
    private void validate(String code, String city) {
        if (!Validation.isValidAirportCode(code)) {
            throw new IllegalArgumentException("Code must be exactly 3 letters.");
        }
        if (Validation.isBlank(city)) {
            throw new IllegalArgumentException("City is required.");
        }
    }
}
