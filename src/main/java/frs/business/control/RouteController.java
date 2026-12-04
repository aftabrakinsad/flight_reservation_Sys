package frs.business.control;

import frs.business.domain.Role;
import frs.business.domain.Route;
import frs.data.dao.AirportDAO;
import frs.data.dao.FlightDAO;
import frs.data.dao.RouteDAO;

import java.util.List;

/**
 * Control class for the Admin "manage routes" use case (FR 3.4). A flight may only be
 * scheduled on a route defined here (see FlightManagementController.validate).
 */
public class RouteController {
    private final RouteDAO routeDAO;
    private final AirportDAO airportDAO;
    private final FlightDAO flightDAO;

    public RouteController(RouteDAO routeDAO, AirportDAO airportDAO, FlightDAO flightDAO) {
        this.routeDAO = routeDAO;
        this.airportDAO = airportDAO;
        this.flightDAO = flightDAO;
    }

    public List<Route> findAll() {
        return routeDAO.findAll();
    }

    public Route addRoute(String origin, String destination) {
        AccessControl.requireRole(Role.ADMIN);
        String from = origin == null ? "" : origin.trim().toUpperCase();
        String to = destination == null ? "" : destination.trim().toUpperCase();
        if (airportDAO.findByCode(from).isEmpty() || airportDAO.findByCode(to).isEmpty()) {
            throw new IllegalArgumentException("Both airports must already exist.");
        }
        if (from.equals(to)) {
            throw new IllegalArgumentException("Origin and destination must be different.");
        }
        if (routeDAO.findByAirports(from, to).isPresent()) {
            throw new IllegalArgumentException("The route " + from + " → " + to + " already exists.");
        }
        return routeDAO.insert(from, to);
    }

    /** A route still used by any flight, past or future, cannot be removed. */
    public void removeRoute(int routeId) {
        AccessControl.requireRole(Role.ADMIN);
        Route route = routeDAO.findById(routeId)
                .orElseThrow(() -> new IllegalArgumentException("Route not found."));
        boolean inUse = flightDAO.findAll().stream()
                .anyMatch(f -> route.connects(f.getOrigin(), f.getDestination()));
        if (inUse) {
            throw new IllegalStateException("Cannot remove " + route + ": flights are scheduled on it.");
        }
        routeDAO.delete(routeId);
    }
}
