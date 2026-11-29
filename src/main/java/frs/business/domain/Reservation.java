package frs.business.domain;

import frs.business.state.ReservationState;

import java.time.LocalDateTime;

public class Reservation {
    private int id;
    private String confirmationCode;
    private int customerId;
    private int flightId;
    private String seatLabel;
    private SeatClass seatClass;
    private Integer promotionId;
    private double totalPrice;
    private ReservationState state;
    private LocalDateTime holdDeadline;
    private LocalDateTime bookingDate;
    private Integer createdByUserId;

    public Reservation(int id, String confirmationCode, int customerId, int flightId, String seatLabel,
                        SeatClass seatClass, Integer promotionId, double totalPrice, ReservationState state,
                        LocalDateTime holdDeadline, LocalDateTime bookingDate, Integer createdByUserId) {
        this.id = id;
        this.confirmationCode = confirmationCode;
        this.customerId = customerId;
        this.flightId = flightId;
        this.seatLabel = seatLabel;
        this.seatClass = seatClass;
        this.promotionId = promotionId;
        this.totalPrice = totalPrice;
        this.state = state;
        this.holdDeadline = holdDeadline;
        this.bookingDate = bookingDate;
        this.createdByUserId = createdByUserId;
    }

    public void confirm() { state.confirm(this); }
    public void cancel() { state.cancel(this); }
    public void expire() { state.expire(this); }

    public int getId() { return id; }
    public String getConfirmationCode() { return confirmationCode; }
    public int getCustomerId() { return customerId; }
    public int getFlightId() { return flightId; }
    public String getSeatLabel() { return seatLabel; }
    public SeatClass getSeatClass() { return seatClass; }
    public Integer getPromotionId() { return promotionId; }
    public double getTotalPrice() { return totalPrice; }
    public String getStatus() { return state.getName(); }
    public LocalDateTime getHoldDeadline() { return holdDeadline; }
    public LocalDateTime getBookingDate() { return bookingDate; }
    public Integer getCreatedByUserId() { return createdByUserId; }

    public void setState(ReservationState state) { this.state = state; }
}
