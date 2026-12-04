package frs.data.dao;

import frs.business.domain.Route;

import java.util.List;
import java.util.Optional;

public interface RouteDAO {
    List<Route> findAll();
    Optional<Route> findById(int id);
    Optional<Route> findByAirports(String origin, String destination);
    Route insert(String origin, String destination);
    void delete(int id);
}
