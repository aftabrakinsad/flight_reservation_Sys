package frs.business.domain;

import java.time.Duration;
import java.time.LocalDateTime;

/** Full refund if cancelled at least 24h before departure, otherwise half. */
public class StandardRefundPolicy implements RefundPolicy {
    @Override
    public double refundableAmount(Flight flight, double amountPaid, LocalDateTime now) {
        boolean atLeast24hOut = Duration.between(now, flight.getDepartureDateTime()).toHours() >= 24;
        double rate = atLeast24hOut ? 1.0 : 0.5;
        return Math.round(amountPaid * rate * 100.0) / 100.0;
    }
}
