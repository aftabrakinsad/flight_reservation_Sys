package frs.business.domain;

public enum SeatClass {
    FIRST(3.00), BUSINESS(2.00), ECONOMY(1.00);

    private final double fareMultiplier;

    SeatClass(double fareMultiplier) {
        this.fareMultiplier = fareMultiplier;
    }

    public double getFareMultiplier() {
        return fareMultiplier;
    }
}
