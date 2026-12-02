package frs.data.dao;

import frs.business.domain.Flight;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface FlightDAO {
    List<Flight> findAll();
    Optional<Flight> findById(int id);

    /**
     * origin/destination may be an exact airport code ("YYC") or a free-text
     * fragment matched against either the airport code or city name.
     */
    List<Flight> search(String origin, String destination, LocalDate date, String airline);

    List<String> distinctAirlines();
    Flight insert(String flightNumber, String airline, String origin, String destination,
                  java.time.LocalDateTime departure, java.time.LocalDateTime arrival,
                  int aircraftId, double price);
    void update(Flight flight);
    void delete(int id);

    /** Transitions every SCHEDULED flight whose departure has already passed to DEPARTED. */
    void markDeparted(LocalDateTime now);
}
