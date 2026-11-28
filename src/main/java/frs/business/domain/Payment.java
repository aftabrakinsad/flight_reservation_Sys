package frs.business.domain;

import frs.business.state.PaymentState;

import java.time.LocalDateTime;

public class Payment {
    private int id;
    private int reservationId;
    private double amount;
    private PaymentMethod method;
    private String cardLast4;
    private PaymentState state;
    private LocalDateTime transactionDate;

    public Payment(int id, int reservationId, double amount, PaymentMethod method, String cardLast4,
                   PaymentState state, LocalDateTime transactionDate) {
        this.id = id;
        this.reservationId = reservationId;
        this.amount = amount;
        this.method = method;
        this.cardLast4 = cardLast4;
        this.state = state;
        this.transactionDate = transactionDate;
    }

    public void pay() { state.pay(this); }
    public void refund() { state.refund(this); }

    public int getId() { return id; }
    public int getReservationId() { return reservationId; }
    public double getAmount() { return amount; }
    public PaymentMethod getMethod() { return method; }
    public String getCardLast4() { return cardLast4; }
    public String getStatus() { return state.getName(); }
    public LocalDateTime getTransactionDate() { return transactionDate; }

    public void setState(PaymentState state) { this.state = state; }
    public void setTransactionDate(LocalDateTime transactionDate) { this.transactionDate = transactionDate; }
}
