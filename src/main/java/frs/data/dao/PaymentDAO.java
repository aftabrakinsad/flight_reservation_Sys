package frs.data.dao;

import frs.business.domain.Payment;
import frs.business.domain.PaymentMethod;

import java.util.List;

public interface PaymentDAO {
    /** Newest first; a reservation can have many attempts (approved and/or declined). */
    List<Payment> findByReservationId(int reservationId);
    int countFailedAttempts(int reservationId);
    double totalRefundableBalance(int reservationId);
    Payment insert(int reservationId, double amount, PaymentMethod method, String cardLast4,
                   String status, String failureReason, String transactionRef);
    void applyRefund(int paymentId, double refundAmount, String newStatus);
}
