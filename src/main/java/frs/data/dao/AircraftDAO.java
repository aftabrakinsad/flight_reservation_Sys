package frs.data.dao;

import frs.business.domain.Aircraft;

import java.util.List;
import java.util.Optional;

public interface AircraftDAO {
    List<Aircraft> findAll();
    Optional<Aircraft> findById(int id);
    Aircraft insert(String model, int rows, int seatsPerRow, int firstRows, int businessRows);
    void update(Aircraft aircraft);
    void delete(int id);
}
