package frs.business.state;

import frs.business.domain.Reservation;

public class CancelledState implements ReservationState {
    @Override
    public void confirm(Reservation reservation) {
        throw new IllegalStateException("A cancelled reservation cannot be confirmed");
    }

    @Override
    public void cancel(Reservation reservation) {
        throw new IllegalStateException("Reservation is already cancelled");
    }

    @Override
    public void expire(Reservation reservation) {
        throw new IllegalStateException("A cancelled reservation cannot expire");
    }

    @Override
    public String getName() { return "CANCELLED"; }
}
