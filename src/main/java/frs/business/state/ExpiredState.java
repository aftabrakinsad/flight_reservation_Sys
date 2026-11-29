package frs.business.state;

import frs.business.domain.Reservation;

/** Terminal: the payment hold timed out, or the payment was abandoned/locked out. */
public class ExpiredState implements ReservationState {
    @Override
    public void confirm(Reservation reservation) {
        throw new IllegalStateException("An expired reservation cannot be confirmed");
    }

    @Override
    public void cancel(Reservation reservation) {
        throw new IllegalStateException("An expired reservation cannot be cancelled");
    }

    @Override
    public void expire(Reservation reservation) {
        throw new IllegalStateException("Reservation has already expired");
    }

    @Override
    public String getName() { return "EXPIRED"; }
}
