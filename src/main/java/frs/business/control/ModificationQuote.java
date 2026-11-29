package frs.business.control;

import frs.business.domain.PriceQuote;

/** Fare difference (new total minus current total) for an in-progress reservation modification. */
public class ModificationQuote {
    private final PriceQuote newQuote;
    private final double fareDifference;

    public ModificationQuote(PriceQuote newQuote, double fareDifference) {
        this.newQuote = newQuote;
        this.fareDifference = fareDifference;
    }

    public PriceQuote getNewQuote() { return newQuote; }
    public double getFareDifference() { return fareDifference; }
}
