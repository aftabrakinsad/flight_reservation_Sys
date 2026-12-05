package frs.test;

import frs.business.domain.StandardRefundPolicy;
import frs.data.dao.SQLiteFlightDAO;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ScheduleClockTest extends TestDatabaseSupport {
    @Test void calgaryToTorontoUsesOneClockForSearchAndRefundCutoff() {
        var flights = new SQLiteFlightDAO();
        var flight = flights.search("YYC", "YYZ", null, null).stream()
                .filter(f -> f.getFlightNumber().equals("SB150")).findFirst().orElseThrow();
        var departure = flight.getDepartureDateTime();
        var matches = flights.search("YYC", "YYZ", departure.toLocalDate(), null);
        assertTrue(matches.stream().anyMatch(f -> f.getId() == flight.getId()));
        assertTrue(flight.getArrivalDateTime().isAfter(departure));
        var policy = new StandardRefundPolicy();
        var cutoff = departure.minusHours(24);
        assertEquals(100.0, policy.refundableAmount(flight, 100.0, cutoff));
        assertEquals(50.0, policy.refundableAmount(flight, 100.0, cutoff.plusSeconds(1)));
    }
}
