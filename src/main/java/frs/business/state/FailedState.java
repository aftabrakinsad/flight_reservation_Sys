package frs.business.state;

import frs.business.domain.Payment;

/** A declined payment attempt. Terminal: nothing was ever charged, so nothing can be refunded. */
public class FailedState implements PaymentState {
    @Override
    public void refund(Payment payment, double amount) {
        throw new IllegalStateException("Cannot refund a declined payment attempt");
    }

    @Override
    public String getName() { return "FAILED"; }
}
