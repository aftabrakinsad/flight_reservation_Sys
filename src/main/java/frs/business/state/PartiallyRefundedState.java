package frs.business.state;

import frs.business.domain.Payment;

/** Some but not all of this payment has been refunded; distinct from PAID so the raw status says so. */
public class PartiallyRefundedState implements PaymentState {
    @Override
    public void refund(Payment payment, double amount) {
        double newRefunded = payment.getRefundedAmount() + amount;
        payment.setRefundedAmount(newRefunded);
        if (newRefunded >= payment.getAmount() - 0.005) {
            payment.setState(new RefundedState());
        }
        // else stays PARTIALLY_REFUNDED
    }

    @Override
    public String getName() { return "PARTIALLY_REFUNDED"; }
}
