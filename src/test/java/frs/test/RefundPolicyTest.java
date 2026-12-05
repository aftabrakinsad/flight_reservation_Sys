package frs.test;

import frs.business.domain.Flight;
import frs.business.domain.RefundPolicy;
import frs.business.domain.StandardRefundPolicy;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Unit tests for {@link StandardRefundPolicy}: full refund at least 24 hours
 * before departure, half otherwise.
 *
 * The policy takes "now" as a parameter, so every case here is deterministic --
 * nothing depends on when the suite happens to run.
 */
@DisplayName("StandardRefundPolicy - the 24-hour boundary")
class RefundPolicyTest {

    private static final double CENT = 0.005;
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 6, 15, 12, 0);

    private static Flight departingAt(LocalDateTime departure) {
        return new Flight(1, "AC101", "Air Canada", "YYC", "YVR",
                departure, departure.plusHours(2), 1, 200.00, Flight.Status.SCHEDULED, 100);
    }

    @Test
    @DisplayName("Cancelling well ahead of departure refunds everything")
    void fullRefundWellBeforeDeparture() {
        Flight flight = departingAt(NOW.plusDays(7));
        assertEquals(300.00, new StandardRefundPolicy().refundableAmount(flight, 300.00, NOW), CENT,
                "a week out is a full refund");
    }

    @Test
    @DisplayName("Exactly 24 hours out still refunds in full")
    void theBoundaryItselfIsAFullRefund() {
        // The rule is ">= 24 hours", so the boundary belongs to the full-refund
        // side. This is the case most likely to be got wrong.
        Flight flight = departingAt(NOW.plusHours(24));
        assertEquals(300.00, new StandardRefundPolicy().refundableAmount(flight, 300.00, NOW), CENT,
                "24h exactly is still a full refund");
    }

    @Test
    @DisplayName("One minute inside 24 hours drops to half")
    void justInsideTheBoundaryIsHalf() {
        Flight flight = departingAt(NOW.plusHours(23).plusMinutes(59));
        assertEquals(150.00, new StandardRefundPolicy().refundableAmount(flight, 300.00, NOW), CENT,
                "23h59m is a half refund");
    }

    @Test
    @DisplayName("A few hours before departure refunds half")
    void halfRefundCloseToDeparture() {
        Flight flight = departingAt(NOW.plusHours(2));
        assertEquals(150.00, new StandardRefundPolicy().refundableAmount(flight, 300.00, NOW), CENT);
    }

    @Test
    @DisplayName("A flight that has already departed refunds half, not nothing and not double")
    void departedFlightStillRefundsHalf() {
        // Duration.between() goes negative here; the policy must not misread
        // that as "plenty of notice".
        Flight flight = departingAt(NOW.minusHours(3));
        assertEquals(150.00, new StandardRefundPolicy().refundableAmount(flight, 300.00, NOW), CENT,
                "a negative gap is still inside 24h");
    }

    @Test
    @DisplayName("Refunding nothing paid returns nothing")
    void zeroPaidRefundsZero() {
        RefundPolicy policy = new StandardRefundPolicy();
        assertEquals(0.00, policy.refundableAmount(departingAt(NOW.plusDays(3)), 0.00, NOW), CENT,
                "full-refund window");
        assertEquals(0.00, policy.refundableAmount(departingAt(NOW.plusHours(1)), 0.00, NOW), CENT,
                "half-refund window");
    }

    @Test
    @DisplayName("A half refund of an odd amount is rounded to whole cents")
    void halfRefundIsRoundedToCents() {
        Flight flight = departingAt(NOW.plusHours(5));
        double refund = new StandardRefundPolicy().refundableAmount(flight, 75.01, NOW);

        double cents = refund * 100.0;
        assertEquals(Math.round(cents), cents, CENT,
                "half of 75.01 is 37.505 - it must not reach the customer as a fraction of a cent");
    }

    @Test
    @DisplayName("A full refund returns exactly what was paid, to the cent")
    void fullRefundIsExact() {
        Flight flight = departingAt(NOW.plusDays(2));
        assertEquals(123.45, new StandardRefundPolicy().refundableAmount(flight, 123.45, NOW), CENT,
                "no rounding loss on a full refund");
    }
}