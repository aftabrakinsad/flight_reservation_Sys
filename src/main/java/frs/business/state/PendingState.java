package frs.business.state;

import frs.business.domain.Reservation;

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
    public String getName() { return "PENDING"; }
}
