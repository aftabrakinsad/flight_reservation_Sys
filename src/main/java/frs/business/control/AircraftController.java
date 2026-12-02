package frs.business.control;

import frs.business.domain.Aircraft;
import frs.business.domain.Flight;
import frs.business.domain.Reservation;
import frs.business.domain.Role;
import frs.data.dao.AircraftDAO;
import frs.data.dao.FlightDAO;
import frs.data.dao.ReservationDAO;
import frs.util.Validation;

import java.util.List;

/** Control class for the Admin "manage aircraft" use case (FR 3.4). */
public class AircraftController {
    private final AircraftDAO aircraftDAO;
    private final FlightDAO flightDAO;
    private final ReservationDAO reservationDAO;

    public AircraftController(AircraftDAO aircraftDAO, FlightDAO flightDAO, ReservationDAO reservationDAO) {
        this.aircraftDAO = aircraftDAO;
        this.flightDAO = flightDAO;
        this.reservationDAO = reservationDAO;
    }

    public List<Aircraft> findAll() {
        return aircraftDAO.findAll();
    }

    public Aircraft addAircraft(String model, int rows, int seatsPerRow, int firstRows, int businessRows) {
        AccessControl.requireRole(Role.ADMIN);
        validate(model, rows, seatsPerRow, firstRows, businessRows);
        return aircraftDAO.insert(model, rows, seatsPerRow, firstRows, businessRows);
    }

    public void updateAircraft(Aircraft aircraft) {
        AccessControl.requireRole(Role.ADMIN);
        validate(aircraft.getModel(), aircraft.getRows(), aircraft.getSeatsPerRow(),
                aircraft.getFirstRows(), aircraft.getBusinessRows());
        requireNoStrandedBookings(aircraft);
        aircraftDAO.update(aircraft);
    }

    /** A shrunk or reshaped layout must not leave an active reservation holding a seat that no longer exists. */
    private void requireNoStrandedBookings(Aircraft newLayout) {
        List<Integer> flightIds = flightDAO.findAll().stream()
                .filter(f -> f.getAircraftId() == newLayout.getId())
                .map(Flight::getId).toList();
        for (int flightId : flightIds) {
            for (Reservation reservation : reservationDAO.findByFlight(flightId)) {
                if (!"PENDING_PAYMENT".equals(reservation.getStatus()) && !"CONFIRMED".equals(reservation.getStatus())) {
                    continue;
                }
                if (newLayout.findSeat(reservation.getSeatLabel()).isEmpty()) {
                    throw new IllegalStateException("Cannot update this aircraft: reservation "
                            + reservation.getConfirmationCode() + " holds seat " + reservation.getSeatLabel()
                            + ", which would no longer exist.");
                }
            }
        }
    }

    public void removeAircraft(int aircraftId) {
        AccessControl.requireRole(Role.ADMIN);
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
