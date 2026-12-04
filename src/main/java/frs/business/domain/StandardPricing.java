package frs.business.domain;

public class StandardPricing implements PricingStrategy {
    @Override
    public PriceQuote price(Flight flight, Seat seat) {
        Flight.requireValidPrice(flight.getPrice());
        double baseFare = Math.round(flight.getPrice() * seat.getSeatClass().getFareMultiplier() * 100) / 100.0;
        return PriceQuote.of(baseFare, 0);
    }
}
