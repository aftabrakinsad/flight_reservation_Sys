package frs.business.state;

import frs.business.domain.Reservation;

/** A reservation awaiting payment, holding its seat until the 15-minute hold deadline. */
public class PendingState implements ReservationState {
    @Override
    public void confirm(Reservation reservation) {
        reservation.setState(new ConfirmedState());
    }

    @Override
    public void cancel(Reservation reservation) {
        reservation.setState(new CancelledState());
    }

    @Override
    public void expire(Reservation reservation) {
        reservation.setState(new ExpiredState());
    }

    @Override
    public String getName() { return "PENDING_PAYMENT"; }
}
