package frs.business.state;

import frs.business.domain.Payment;

public class PaidState implements PaymentState {
    @Override
    public void pay(Payment payment) {
        throw new IllegalStateException("Payment has already been made");
    }

    @Override
    public void refund(Payment payment) {
        payment.setState(new RefundedState());
    }

    @Override
    public String getName() { return "PAID"; }
}
