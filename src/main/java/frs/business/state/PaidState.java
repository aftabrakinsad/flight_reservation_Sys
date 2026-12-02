package frs.business.state;

import frs.business.domain.Payment;

public class PaidState implements PaymentState {
    @Override
    public void refund(Payment payment, double amount) {
        double newRefunded = payment.getRefundedAmount() + amount;
        payment.setRefundedAmount(newRefunded);
        if (newRefunded >= payment.getAmount() - 0.005) {
            payment.setState(new RefundedState());
        } else {
            payment.setState(new PartiallyRefundedState());
        }
    }

    @Override
    public String getName() { return "PAID"; }
}
