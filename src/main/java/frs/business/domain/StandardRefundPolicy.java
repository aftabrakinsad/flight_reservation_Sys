package frs.business.domain;

import java.time.LocalDateTime;

/** Full refund if cancelled at least 24h before departure, otherwise half. */
public class StandardRefundPolicy implements RefundPolicy {
    @Override
    public double refundableAmount(Flight flight, double amountPaid, LocalDateTime now) {
        long cents = Math.round(amountPaid * 100);
        boolean full = !flight.getDepartureDateTime().isBefore(now.plusHours(24));
        // Round a half cent up, including amounts that doubles represent just below the tie.
        return (full ? cents : (cents + 1) / 2) / 100.0;
    }
}
