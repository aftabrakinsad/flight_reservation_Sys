package frs.business.state;

import frs.business.domain.Payment;

public class RefundedState implements PaymentState {
    @Override
    public void pay(Payment payment) {
        throw new IllegalStateException("A refunded payment cannot be paid again");
    }

    @Override
    public void refund(Payment payment) {
        throw new IllegalStateException("Payment has already been refunded");
    }

    @Override
    public String getName() { return "REFUNDED"; }
}
