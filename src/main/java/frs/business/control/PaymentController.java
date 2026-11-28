package frs.business.control;

import frs.business.domain.Payment;
import frs.business.domain.PaymentMethod;
import frs.data.dao.PaymentDAO;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Control class for the "Make a payment" use case. Payment processing is
 * simulated: no real card network is contacted, but the state transitions
 * (UNPAID -> PAID -> REFUNDED) are enforced through frs.business.state.PaymentState.
 */
public class PaymentController {
    private final PaymentDAO paymentDAO;

    public PaymentController(PaymentDAO paymentDAO) {
        this.paymentDAO = paymentDAO;
    }

    public Payment processPayment(int reservationId, double amount, PaymentMethod method, String cardLast4) {
        Payment payment = paymentDAO.insert(reservationId, amount, method, cardLast4);
        payment.pay();
        paymentDAO.updateStatus(payment.getId(), payment.getStatus(), LocalDateTime.now());
        payment.setTransactionDate(LocalDateTime.now());
        return payment;
    }

    public Optional<Payment> refundPayment(int reservationId) {
        Optional<Payment> paymentOpt = paymentDAO.findByReservationId(reservationId);
        paymentOpt.ifPresent(payment -> {
            payment.refund();
            paymentDAO.updateStatus(payment.getId(), payment.getStatus(), LocalDateTime.now());
        });
        return paymentOpt;
    }

    public Optional<Payment> findByReservation(int reservationId) {
        return paymentDAO.findByReservationId(reservationId);
    }
}
