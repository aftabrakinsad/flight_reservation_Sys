package frs.data.dao;

import frs.business.domain.Reservation;
import frs.business.domain.SeatClass;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ReservationDAO {
    List<Reservation> findAll();
    List<Reservation> findByCustomer(int customerId);
    List<Reservation> findByFlight(int flightId);
    Optional<Reservation> findById(int id);
    List<String> findTakenSeatLabels(int flightId);
    Reservation insert(String confirmationCode, int customerId, int flightId, String seatLabel,
                        SeatClass seatClass, Integer promotionId, double totalPrice, Integer createdByUserId);
    void updateStatus(int reservationId, String status);
    void updateHoldDeadline(int reservationId, LocalDateTime holdDeadline);
    void updateSeatAndFlight(int reservationId, int flightId, String seatLabel, SeatClass seatClass, double totalPrice);
    void expireHolds(LocalDateTime now);
}
