package frs.business.control;

public final class GatewayResponse {
    private final boolean approved;
    private final String failureReason;
    private final String transactionRef;

    private GatewayResponse(boolean approved, String failureReason, String transactionRef) {
        this.approved = approved;
        this.failureReason = failureReason;
        this.transactionRef = transactionRef;
    }

    public static GatewayResponse approved(String transactionRef) {
        return new GatewayResponse(true, null, transactionRef);
    }

    public static GatewayResponse declined(String reason) {
        return new GatewayResponse(false, reason, null);
    }

    public boolean isApproved() { return approved; }
    public String getFailureReason() { return failureReason; }
    public String getTransactionRef() { return transactionRef; }
}
