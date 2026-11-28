package frs.business.domain;

import frs.business.state.ReservationState;

import java.time.LocalDateTime;

public class Reservation {
    private int id;
    private String confirmationCode;
    private int customerId;
    private int flightId;
    private int seatsBooked;
    private double totalPrice;
    private ReservationState state;
    private LocalDateTime bookingDate;
    private Integer createdByUserId;

    public Reservation(int id, String confirmationCode, int customerId, int flightId, int seatsBooked,
                        double totalPrice, ReservationState state, LocalDateTime bookingDate, Integer createdByUserId) {
        this.id = id;
        this.confirmationCode = confirmationCode;
        this.customerId = customerId;
        this.flightId = flightId;
        this.seatsBooked = seatsBooked;
        this.totalPrice = totalPrice;
        this.state = state;
        this.bookingDate = bookingDate;
        this.createdByUserId = createdByUserId;
    }

    public void confirm() { state.confirm(this); }
    public void cancel() { state.cancel(this); }

    public int getId() { return id; }
    public String getConfirmationCode() { return confirmationCode; }
    public int getCustomerId() { return customerId; }
    public int getFlightId() { return flightId; }
    public int getSeatsBooked() { return seatsBooked; }
    public double getTotalPrice() { return totalPrice; }
    public String getStatus() { return state.getName(); }
    public LocalDateTime getBookingDate() { return bookingDate; }
    public Integer getCreatedByUserId() { return createdByUserId; }

    public void setState(ReservationState state) { this.state = state; }
}
