package frs.business.state;

import frs.business.domain.Reservation;

public interface ReservationState {
    void confirm(Reservation reservation);
    void cancel(Reservation reservation);
    void expire(Reservation reservation);
    String getName();

    static ReservationState fromName(String name) {
        return switch (name) {
            case "PENDING_PAYMENT" -> new PendingState();
            case "CONFIRMED" -> new ConfirmedState();
            case "CANCELLED" -> new CancelledState();
            case "EXPIRED" -> new ExpiredState();
            default -> throw new IllegalArgumentException("Unknown reservation state: " + name);
        };
    }
}
