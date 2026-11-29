package frs.business.control;

import frs.business.domain.Aircraft;
import frs.data.dao.AircraftDAO;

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
        return aircraftDAO.insert(model, rows, seatsPerRow, firstRows, businessRows);
    }

    public void updateAircraft(Aircraft aircraft) {
        aircraftDAO.update(aircraft);
    }

    public void removeAircraft(int aircraftId) {
        aircraftDAO.delete(aircraftId);
    }
}
