package frs.business.control;

import frs.business.domain.Flight;
import frs.business.domain.Payment;
import frs.business.domain.Reservation;
import frs.data.dao.FlightDAO;
import frs.data.dao.PaymentDAO;
import frs.data.dao.ReservationDAO;
import frs.data.db.TransactionManager;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Control class for the "Make a payment" use case. Payment processing is
 * simulated via SimulatedGateway: no real card network is contacted, but
 * every attempt (approved or declined) is persisted as its own Payment row
 * for a full audit trail, and three declines on the same reservation force
 * the hold to expire.
 */
public class PaymentController {
    public static final int MAX_DECLINES = 3;

    private final PaymentDAO paymentDAO;
    private final ReservationDAO reservationDAO;
    private final FlightDAO flightDAO;

    public PaymentController(PaymentDAO paymentDAO, ReservationDAO reservationDAO, FlightDAO flightDAO) {
        this.paymentDAO = paymentDAO;
        this.reservationDAO = reservationDAO;
        this.flightDAO = flightDAO;
    }

    private Reservation requireReservation(int reservationId) {
        Reservation reservation = reservationDAO.findById(reservationId)
                .orElseThrow(() -> new IllegalArgumentException("Reservation not found"));
        AccessControl.requireCustomerAccess(reservation.getCustomerId());
        return reservation;
    }

    public PaymentResult pay(int reservationId, PaymentDetails details) {
        List<String> errors = details.validate();
        if (!errors.isEmpty()) {
            return PaymentResult.clientError(errors);
        }
        return TransactionManager.inTransaction(() -> {
            Reservation reservation = requireReservation(reservationId);
            if (!"PENDING_PAYMENT".equals(reservation.getStatus())) {
                throw new IllegalStateException("This reservation is no longer awaiting payment");
            }
            LocalDateTime now = LocalDateTime.now();
            Flight flight = flightDAO.findById(reservation.getFlightId())
                    .orElseThrow(() -> new IllegalStateException("Flight no longer exists"));
            boolean holdExpired = reservation.getHoldDeadline() == null || !reservation.getHoldDeadline().isAfter(now);
            boolean flightGone = flight.getStatus() != Flight.Status.SCHEDULED || !flight.getDepartureDateTime().isAfter(now);
            if (holdExpired || flightGone) {
                reservation.expire();
                reservationDAO.updateStatus(reservationId, reservation.getStatus());
                return PaymentResult.holdExpired();
            }

            GatewayResponse gateway = SimulatedGateway.charge(details, reservation.getTotalPrice());
            Payment payment = paymentDAO.insert(reservationId, reservation.getTotalPrice(), details.getMethod(),
                    details.maskedLast4(), gateway.isApproved() ? "PAID" : "FAILED",
                    gateway.getFailureReason(), gateway.getTransactionRef());

            if (gateway.isApproved()) {
                reservation.confirm();
                reservationDAO.updateStatus(reservationId, reservation.getStatus());
                return PaymentResult.approved(payment);
            }

            int declines = paymentDAO.countFailedAttempts(reservationId);
            if (declines >= MAX_DECLINES) {
                reservation.expire();
                reservationDAO.updateStatus(reservationId, reservation.getStatus());
                return PaymentResult.declinedFinal(payment);
            }
            return PaymentResult.declinedRetryable(payment, MAX_DECLINES - declines);
        });
    }

    /**
     * Called by the UI before attempting a modification that costs more, not from within
     * BookingController.applyModification's own transaction -- the two are separate calls, so
     * if applyModification subsequently fails (e.g. the seat was taken in the meantime), the
     * caller is responsible for refunding this charge (see ModifyReservationDialog.onApplyChange).
     */
    public PaymentResult chargeDifference(int reservationId, double amount, PaymentDetails details) {
        requireReservation(reservationId);
        List<String> errors = details.validate();
        if (!errors.isEmpty()) {
            return PaymentResult.clientError(errors);
        }
        return TransactionManager.inTransaction(() -> {
            GatewayResponse gateway = SimulatedGateway.charge(details, amount);
            Payment payment = paymentDAO.insert(reservationId, amount, details.getMethod(), details.maskedLast4(),
                    gateway.isApproved() ? "PAID" : "FAILED", gateway.getFailureReason(), gateway.getTransactionRef());
            return gateway.isApproved() ? PaymentResult.approved(payment) : PaymentResult.declinedFinal(payment);
        });
    }

    /** Refunds the newest PAID/PARTIALLY_REFUNDED payment(s) first, capping each at its own remaining balance. */
    public double refund(int reservationId, double requestedAmount) {
        requireReservation(reservationId);
        List<Payment> payments = paymentDAO.findByReservationId(reservationId);
        double remaining = requestedAmount;
        double totalRefunded = 0;
        for (Payment payment : payments) {
            if (remaining <= 0) break;
            if (!"PAID".equals(payment.getStatus()) && !"PARTIALLY_REFUNDED".equals(payment.getStatus())) continue;
            double available = payment.getAmount() - payment.getRefundedAmount();
            double chunk = Math.min(available, remaining);
            if (chunk <= 0) continue;
            payment.refund(chunk);
            paymentDAO.applyRefund(payment.getId(), chunk, payment.getStatus());
            remaining -= chunk;
            totalRefunded += chunk;
        }
        return Math.round(totalRefunded * 100.0) / 100.0;
    }

    public List<Payment> findByReservation(int reservationId) {
        requireReservation(reservationId);
        return paymentDAO.findByReservationId(reservationId);
    }

    public double totalRefundableBalance(int reservationId) {
        requireReservation(reservationId);
        return paymentDAO.totalRefundableBalance(reservationId);
    }
}
