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
    private String failureReason;
    private String transactionRef;
    private double refundedAmount;
    private LocalDateTime transactionDate;

    public Payment(int id, int reservationId, double amount, PaymentMethod method, String cardLast4,
                   PaymentState state, String failureReason, String transactionRef, double refundedAmount,
                   LocalDateTime transactionDate) {
        this.id = id;
        this.reservationId = reservationId;
        this.amount = amount;
        this.method = method;
        this.cardLast4 = cardLast4;
        this.state = state;
        this.failureReason = failureReason;
        this.transactionRef = transactionRef;
        this.refundedAmount = refundedAmount;
        this.transactionDate = transactionDate;
    }

    public void refund(double amount) { state.refund(this, amount); }

    public int getId() { return id; }
    public int getReservationId() { return reservationId; }
    public double getAmount() { return amount; }
    public PaymentMethod getMethod() { return method; }
    public String getCardLast4() { return cardLast4; }
    public String getStatus() { return state.getName(); }
    public String getFailureReason() { return failureReason; }
    public String getTransactionRef() { return transactionRef; }
    public double getRefundedAmount() { return refundedAmount; }
    public LocalDateTime getTransactionDate() { return transactionDate; }

    public void setState(PaymentState state) { this.state = state; }
    public void setRefundedAmount(double refundedAmount) { this.refundedAmount = refundedAmount; }
}
