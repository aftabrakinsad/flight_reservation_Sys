package frs.data.dao;

import frs.business.domain.Reservation;

import java.util.List;
import java.util.Optional;

public interface ReservationDAO {
    List<Reservation> findAll();
    List<Reservation> findByCustomer(int customerId);
    Optional<Reservation> findById(int id);
    Reservation insert(String confirmationCode, int customerId, int flightId, int seatsBooked,
                        double totalPrice, Integer createdByUserId);
    void updateStatus(int reservationId, String status);
    void updateSeatsAndFlight(int reservationId, int flightId, int seatsBooked, double totalPrice);
}
