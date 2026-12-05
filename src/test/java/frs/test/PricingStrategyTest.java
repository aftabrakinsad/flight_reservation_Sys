package frs.test;

import frs.business.domain.Flight;
import frs.business.domain.PriceQuote;
import frs.business.domain.PricingStrategy;
import frs.business.domain.PromotionalPricing;
import frs.business.domain.Promotion;
import frs.business.domain.Seat;
import frs.business.domain.SeatClass;
import frs.business.domain.StandardPricing;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for the pricing Strategy and its Decorator.
 *
 * StandardPricing is the base strategy; PromotionalPricing is a decorator that
 * wraps another strategy and layers a percentage discount onto its fare. Both
 * are built in memory here -- no database, no controller.
 */
@DisplayName("Pricing - Strategy and its Decorator")
class PricingStrategyTest {

    private static final double CENT = 0.005;   // tolerance: half a cent

    /** A $200 scheduled flight, departing a week out. Only getPrice() matters here. */
    private static Flight flightPriced(double price) {
        LocalDateTime departure = LocalDateTime.now().plusDays(7);
        return new Flight(1, "AC101", "Air Canada", "YYC", "YVR",
                departure, departure.plusHours(2), 1, price, Flight.Status.SCHEDULED, 100);
    }

    private static Promotion promoOf(int discountPercent) {
        return new Promotion(1, "Test promo", "for unit tests", "TESTCODE", discountPercent, true);
    }

    private static Seat seatIn(SeatClass seatClass) {
        return new Seat("1A", seatClass);
    }





   //  StandardPricing  :the base strategy
    @Test
    @DisplayName("Economy pays the flight's base price, with no discount")
    void economyPaysTheBasePrice() {
        PriceQuote q = new StandardPricing().price(flightPriced(200.00), seatIn(SeatClass.ECONOMY));

        assertEquals(200.00, q.getBaseFare(), CENT, "economy multiplier is 1.0");
        assertEquals(0.00, q.getDiscount(), CENT, "no promotion applied");
        assertEquals(10.00, q.getTax(), CENT, "tax is 5% of 200");
        assertEquals(210.00, q.getTotal(), CENT, "fare + tax");
    }

    @Test
    @DisplayName("Seat class multiplies the fare: economy 1x, business 2x, first 3x")
    void seatClassMultipliesTheFare() {
        Flight flight = flightPriced(200.00);
        PricingStrategy standard = new StandardPricing();

        assertEquals(200.00, standard.price(flight, seatIn(SeatClass.ECONOMY)).getBaseFare(), CENT, "economy");
        assertEquals(400.00, standard.price(flight, seatIn(SeatClass.BUSINESS)).getBaseFare(), CENT, "business");
        assertEquals(600.00, standard.price(flight, seatIn(SeatClass.FIRST)).getBaseFare(), CENT, "first");
    }

    @Test
    @DisplayName("A first-class seat's tax tracks its multiplied fare, not the flight price")
    void taxFollowsTheMultipliedFare() {
        PriceQuote q = new StandardPricing().price(flightPriced(200.00), seatIn(SeatClass.FIRST));

        assertEquals(600.00, q.getBaseFare(), CENT, "200 x 3.0");
        assertEquals(30.00, q.getTax(), CENT, "5% of 600, not 5% of 200");
        assertEquals(630.00, q.getTotal(), CENT);
    }

    
    
    
    //PromotionalPricing - the Decorator

    @Test
    @DisplayName("A 25% promotion discounts the fare and reduces the tax with it")
    void promotionDiscountsFareAndTax() {
        PricingStrategy promoted = new PromotionalPricing(new StandardPricing(), promoOf(25));
        PriceQuote q = promoted.price(flightPriced(200.00), seatIn(SeatClass.ECONOMY));

        assertEquals(200.00, q.getBaseFare(), CENT, "base fare is still reported undiscounted");
        assertEquals(50.00, q.getDiscount(), CENT, "25% of 200");
        assertEquals(7.50, q.getTax(), CENT, "tax is 5% of 150, NOT 5% of 200");
        assertEquals(157.50, q.getTotal(), CENT, "150 + 7.50");
    }

    @Test
    @DisplayName("The decorator leaves the undiscounted base fare visible")
    void decoratorPreservesTheBaseFare() {
        Flight flight = flightPriced(350.00);
        Seat seat = seatIn(SeatClass.BUSINESS);

        double undecorated = new StandardPricing().price(flight, seat).getBaseFare();
        double decorated = new PromotionalPricing(new StandardPricing(), promoOf(10))
                .price(flight, seat).getBaseFare();

        assertEquals(undecorated, decorated, CENT,
                "a decorator adds to the result, it does not rewrite what it wrapped");
    }

    @Test
    @DisplayName("A 100% promotion produces a $0 total - the auto-confirm path")
    void fullDiscountGivesAZeroTotal() {
        PricingStrategy free = new PromotionalPricing(new StandardPricing(), promoOf(100));
        PriceQuote q = free.price(flightPriced(425.00), seatIn(SeatClass.ECONOMY));

        assertEquals(425.00, q.getDiscount(), CENT, "the whole fare is discounted");
        assertEquals(0.00, q.getTax(), CENT, "5% of nothing is nothing");
        assertEquals(0.00, q.getTotal(), CENT,
                "a $0 total is what lets booking skip payment and confirm immediately");
    }

    @Test
    @DisplayName("A 0% promotion costs the same as no promotion at all")
    void zeroPercentPromotionChangesNothing() {
        Flight flight = flightPriced(180.00);
        Seat seat = seatIn(SeatClass.ECONOMY);

        PriceQuote plain = new StandardPricing().price(flight, seat);
        PriceQuote zero = new PromotionalPricing(new StandardPricing(), promoOf(0)).price(flight, seat);

        assertEquals(plain.getTotal(), zero.getTotal(), CENT, "same total");
        assertEquals(0.00, zero.getDiscount(), CENT, "no discount");
    }

    @Test
    @DisplayName("The discount is rounded to whole cents")
    void discountIsRoundedToCents() {
        // 199.99 at 10% is 19.999, which must not reach the total as a
        // fraction of a cent.
        PricingStrategy promoted = new PromotionalPricing(new StandardPricing(), promoOf(10));
        PriceQuote q = promoted.price(flightPriced(199.99), seatIn(SeatClass.ECONOMY));

        double cents = q.getDiscount() * 100.0;
        assertEquals(Math.round(cents), cents, CENT, "discount should be a whole number of cents");
        assertEquals(20.00, q.getDiscount(), CENT, "19.999 rounds to 20.00");
    }

    @Test
    @DisplayName("Every component of the quote is a whole number of cents")
    void quoteComponentsAreWholeCents() {
        PricingStrategy promoted = new PromotionalPricing(new StandardPricing(), promoOf(17));
        PriceQuote q = promoted.price(flightPriced(333.33), seatIn(SeatClass.BUSINESS));

        assertTrue(isWholeCents(q.getDiscount()), "discount: " + q.getDiscount());
        assertTrue(isWholeCents(q.getTax()), "tax: " + q.getTax());
        assertTrue(isWholeCents(q.getTotal()), "total: " + q.getTotal());
    }

    @Test
    @DisplayName("Total always equals fare minus discount plus tax")
    void totalIsInternallyConsistent() {
        int[] percentages = { 0, 5, 10, 25, 50, 99, 100 };
        Flight flight = flightPriced(275.50);

        for (SeatClass seatClass : SeatClass.values()) {
            for (int percent : percentages) {
                PriceQuote q = new PromotionalPricing(new StandardPricing(), promoOf(percent))
                        .price(flight, seatIn(seatClass));
                double expected = q.getBaseFare() - q.getDiscount() + q.getTax();
                assertEquals(expected, q.getTotal(), CENT,
                        seatClass + " at " + percent + "% should add up");
            }
        }
    }

    private static boolean isWholeCents(double value) {
        double cents = value * 100.0;
        return Math.abs(cents - Math.round(cents)) < 0.001;
    }
}