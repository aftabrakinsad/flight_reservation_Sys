package frs.business.state;

import frs.business.domain.Payment;

public class UnpaidState implements PaymentState {
    @Override
    public void pay(Payment payment) {
        payment.setState(new PaidState());
    }

    @Override
    public void refund(Payment payment) {
        throw new IllegalStateException("Cannot refund a payment that was never paid");
    }

    @Override
    public String getName() { return "UNPAID"; }
}
