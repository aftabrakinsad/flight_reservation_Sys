package frs.business.control;

/** Totals only. A seat-only move retains the paid total without reconstructing historical tax. */
public final class ModificationQuote {
    private final double newTotal;
    private final double fareDifference;

    public ModificationQuote(double currentTotal, double newTotal) {
        this.newTotal = newTotal;
        this.fareDifference = (Math.round(newTotal * 100) - Math.round(currentTotal * 100)) / 100.0;
    }

    public double getNewTotal() { return newTotal; }
    public double getFareDifference() { return fareDifference; }
}
