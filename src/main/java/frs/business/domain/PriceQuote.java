package frs.business.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;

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
        BigDecimal net = BigDecimal.valueOf(baseFare).subtract(BigDecimal.valueOf(discount));
        BigDecimal tax = net.multiply(new BigDecimal("0.05")).setScale(2, RoundingMode.HALF_UP);
        return new PriceQuote(baseFare, discount, tax.doubleValue(), net.add(tax).doubleValue());
    }

    public double getBaseFare() { return baseFare; }
    public double getDiscount() { return discount; }
    public double getTax() { return tax; }
    public double getTotal() { return total; }
}
