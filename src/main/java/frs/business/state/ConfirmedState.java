package frs.business.state;

import frs.business.domain.Reservation;

public class ConfirmedState implements ReservationState {
    @Override
    public void confirm(Reservation reservation) {
        throw new IllegalStateException("Reservation is already confirmed");
    }

    @Override
    public void cancel(Reservation reservation) {
        reservation.setState(new CancelledState());
    }

    @Override
    public void expire(Reservation reservation) {
        throw new IllegalStateException("A confirmed reservation cannot expire");
    }

    @Override
    public String getName() { return "CONFIRMED"; }
}
