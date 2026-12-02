package frs.business.control;

import frs.business.domain.Aircraft;
import frs.data.dao.AircraftDAO;
import frs.util.Validation;

import java.util.List;

/** Control class for the Admin "manage aircraft" use case (FR 3.4). */
public class AircraftController {
    private final AircraftDAO aircraftDAO;

    public AircraftController(AircraftDAO aircraftDAO) {
        this.aircraftDAO = aircraftDAO;
    }

    public List<Aircraft> findAll() {
        return aircraftDAO.findAll();
    }

    public Aircraft addAircraft(String model, int rows, int seatsPerRow, int firstRows, int businessRows) {
        validate(model, rows, seatsPerRow, firstRows, businessRows);
        return aircraftDAO.insert(model, rows, seatsPerRow, firstRows, businessRows);
    }

    public void updateAircraft(Aircraft aircraft) {
        validate(aircraft.getModel(), aircraft.getRows(), aircraft.getSeatsPerRow(),
                aircraft.getFirstRows(), aircraft.getBusinessRows());
        aircraftDAO.update(aircraft);
    }

    public void removeAircraft(int aircraftId) {
        aircraftDAO.delete(aircraftId);
    }

    /** Enforced here, not just in AircraftFormDialog, so a caller that bypasses the UI can't skip it. */
    private void validate(String model, int rows, int seatsPerRow, int firstRows, int businessRows) {
        if (Validation.isBlank(model)) {
            throw new IllegalArgumentException("Model is required.");
        }
        if (rows <= 0) {
            throw new IllegalArgumentException("Rows must be a positive whole number.");
        }
        if (seatsPerRow < 1 || seatsPerRow > 8) {
            throw new IllegalArgumentException("Seats per row must be between 1 and 8.");
        }
        if (firstRows < 0 || businessRows < 0) {
            throw new IllegalArgumentException("First/business rows must be zero or a positive whole number.");
        }
        if (firstRows + businessRows > rows) {
            throw new IllegalArgumentException("First + business rows cannot exceed total rows.");
        }
    }
}
