package frs.business.domain;

/** Decorator: wraps a base pricing strategy and applies a promotion's percentage discount to its fare. */
public class PromotionalPricing implements PricingStrategy {
    private final PricingStrategy delegate;
    private final Promotion promotion;

    public PromotionalPricing(PricingStrategy delegate, Promotion promotion) {
        this.delegate = delegate;
        this.promotion = promotion;
    }

    @Override
    public PriceQuote price(Flight flight, Seat seat) {
        double baseFare = delegate.price(flight, seat).getBaseFare();
        double discount = Math.round(baseFare * promotion.getDiscountPercent() / 100.0 * 100.0) / 100.0;
        return PriceQuote.of(baseFare, discount);
    }
}
