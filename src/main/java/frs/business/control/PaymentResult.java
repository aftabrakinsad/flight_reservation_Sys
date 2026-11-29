package frs.business.control;

import frs.business.domain.Payment;

import java.util.Collections;
import java.util.List;

/** Typed outcome of a payment attempt, for the UI to react to without inspecting exceptions. */
public class PaymentResult {
    public enum Outcome { APPROVED, DECLINED_RETRYABLE, DECLINED_FINAL, HOLD_EXPIRED, CLIENT_ERROR }

    private final Outcome outcome;
    private final Payment payment;
    private final List<String> clientErrors;
    private final int remainingAttempts;

    private PaymentResult(Outcome outcome, Payment payment, List<String> clientErrors, int remainingAttempts) {
        this.outcome = outcome;
        this.payment = payment;
        this.clientErrors = clientErrors;
        this.remainingAttempts = remainingAttempts;
    }

    public static PaymentResult approved(Payment payment) {
        return new PaymentResult(Outcome.APPROVED, payment, Collections.emptyList(), 0);
    }

    public static PaymentResult declinedRetryable(Payment payment, int remainingAttempts) {
        return new PaymentResult(Outcome.DECLINED_RETRYABLE, payment, Collections.emptyList(), remainingAttempts);
    }

    public static PaymentResult declinedFinal(Payment payment) {
        return new PaymentResult(Outcome.DECLINED_FINAL, payment, Collections.emptyList(), 0);
    }

    public static PaymentResult holdExpired() {
        return new PaymentResult(Outcome.HOLD_EXPIRED, null, Collections.emptyList(), 0);
    }

    public static PaymentResult clientError(List<String> errors) {
        return new PaymentResult(Outcome.CLIENT_ERROR, null, errors, 0);
    }

    public Outcome getOutcome() { return outcome; }
    public Payment getPayment() { return payment; }
    public List<String> getClientErrors() { return clientErrors; }
    public int getRemainingAttempts() { return remainingAttempts; }
}
