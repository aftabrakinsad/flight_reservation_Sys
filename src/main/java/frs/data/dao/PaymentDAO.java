package frs.data.dao;

import frs.business.domain.Payment;
import frs.business.domain.PaymentMethod;

import java.util.Optional;

public interface PaymentDAO {
    Optional<Payment> findByReservationId(int reservationId);
    Payment insert(int reservationId, double amount, PaymentMethod method, String cardLast4);
    void updateStatus(int paymentId, String status, java.time.LocalDateTime transactionDate);
}
