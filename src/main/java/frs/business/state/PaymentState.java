package frs.business.state;

import frs.business.domain.Payment;

public interface PaymentState {
    void pay(Payment payment);
    void refund(Payment payment);
    String getName();

    static PaymentState fromName(String name) {
        return switch (name) {
            case "UNPAID" -> new UnpaidState();
            case "PAID" -> new PaidState();
            case "REFUNDED" -> new RefundedState();
            default -> throw new IllegalArgumentException("Unknown payment state: " + name);
        };
    }
}
