package frs.business.domain;

public final class PriceQuote {
    private final double baseFare;
    private final double discount;
    private final double tax;
    private final double total;

    private PriceQuote(double baseFare, double discount, double tax, double total) {
        this.baseFare = baseFare;
        this.discount = discount;
        this.tax = tax;
        this.total = total;
    }

    /** Tax is 5% of the fare after discount, not the full fare. */
    public static PriceQuote of(double baseFare, double discount) {
        double discounted = baseFare - discount;
        double tax = round2(discounted * 0.05);
        return new PriceQuote(baseFare, discount, tax, round2(discounted + tax));
    }

    private static double round2(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    public double getBaseFare() { return baseFare; }
    public double getDiscount() { return discount; }
    public double getTax() { return tax; }
    public double getTotal() { return total; }
}
