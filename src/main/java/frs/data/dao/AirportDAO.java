package frs.data.dao;

import frs.business.domain.Airport;

import java.util.List;
import java.util.Optional;

public interface AirportDAO {
    List<Airport> findAll();
    Optional<Airport> findByCode(String code);
    Airport insert(String code, String city);
    void update(Airport airport);
    void delete(String code);
}
