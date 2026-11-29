package frs.business.domain;

import java.time.LocalDateTime;

public interface RefundPolicy {
    double refundableAmount(Flight flight, double amountPaid, LocalDateTime now);
}
