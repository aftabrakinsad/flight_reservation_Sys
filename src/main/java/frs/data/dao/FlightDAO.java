package frs.data.dao;

import frs.business.domain.Flight;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface FlightDAO {
    List<Flight> findAll();
    Optional<Flight> findById(int id);
    List<Flight> search(String origin, String destination, LocalDate date, String airline);
    Flight insert(String flightNumber, String airline, String origin, String destination,
                  java.time.LocalDateTime departure, java.time.LocalDateTime arrival,
                  Integer aircraftId, int totalSeats, double price);
    void update(Flight flight);
    void updateAvailableSeats(int flightId, int newAvailableSeats);
    void delete(int id);
}
