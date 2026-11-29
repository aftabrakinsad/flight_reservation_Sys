package frs.business.domain;

public class StandardPricing implements PricingStrategy {
    @Override
    public PriceQuote price(Flight flight, Seat seat) {
        double baseFare = flight.getPrice() * seat.getSeatClass().getFareMultiplier();
        return PriceQuote.of(baseFare, 0);
    }
}
