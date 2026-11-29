package frs.business.state;

import frs.business.domain.Payment;

public class RefundedState implements PaymentState {
    @Override
    public void refund(Payment payment, double amount) {
        throw new IllegalStateException("Payment has already been fully refunded");
    }

    @Override
    public String getName() { return "REFUNDED"; }
}
