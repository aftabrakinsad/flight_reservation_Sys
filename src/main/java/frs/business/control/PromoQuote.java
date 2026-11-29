package frs.business.control;

import frs.business.domain.PriceQuote;
import frs.business.domain.Promotion;

/** A price quote plus whether a typed promo code was recognized, for the booking-review screen. */
public class PromoQuote {
    private final PriceQuote priceQuote;
    private final Promotion appliedPromotion;
    private final boolean codeRejected;

    public PromoQuote(PriceQuote priceQuote, Promotion appliedPromotion, boolean codeRejected) {
        this.priceQuote = priceQuote;
        this.appliedPromotion = appliedPromotion;
        this.codeRejected = codeRejected;
    }

    public PriceQuote getPriceQuote() { return priceQuote; }
    public Promotion getAppliedPromotion() { return appliedPromotion; }
    public boolean isCodeRejected() { return codeRejected; }
}
