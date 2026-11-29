package frs.business.domain;

public interface PricingStrategy {
    PriceQuote price(Flight flight, Seat seat);
}
