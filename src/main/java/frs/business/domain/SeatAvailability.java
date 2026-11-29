package frs.business.domain;

import java.util.Optional;

public final class SeatAvailability {
    private SeatAvailability() {}

    public static Optional<Seat> findByLabel(Aircraft aircraft, String label) {
        return aircraft.findSeat(label);
    }
}
