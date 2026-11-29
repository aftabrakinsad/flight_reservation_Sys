package frs.business.state;

import frs.business.domain.Payment;

public interface PaymentState {
    void refund(Payment payment, double amount);
    String getName();

    static PaymentState fromName(String name) {
        return switch (name) {
            case "PAID" -> new PaidState();
            case "FAILED" -> new FailedState();
            case "REFUNDED" -> new RefundedState();
            default -> throw new IllegalArgumentException("Unknown payment state: " + name);
        };
    }
}
