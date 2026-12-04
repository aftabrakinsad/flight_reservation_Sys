package frs.business.control;

import frs.business.domain.MonthlyPromotion;
import frs.business.domain.PricingStrategy;
import frs.business.domain.Promotion;
import frs.business.domain.PromotionalPricing;
import frs.business.domain.StandardPricing;
import frs.data.dao.PromotionDAO;
import frs.util.Validation;

import java.time.Clock;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.Optional;

/**
 * Control class for the monthly-promotion mechanic. Exactly one active
 * promotion is chosen at random per calendar month and then fixed; a promo
 * code is only ever valid against that single, already-selected promotion.
 */
public class PromotionController {
    private final PromotionDAO promotionDAO;

    private final Clock clock;
    private final List<Consumer<Promotion>> listeners = new ArrayList<>();
    private YearMonth displayedMonth;

    public PromotionController(PromotionDAO promotionDAO) {
        this(promotionDAO, Clock.systemDefaultZone());
    }

    public PromotionController(PromotionDAO promotionDAO, Clock clock) {
        this.promotionDAO = promotionDAO;
        this.clock = clock;
    }

    private MonthlyPromotion selection(String month) {
        return promotionDAO.findMonthlyPromotion(month)
                .orElseGet(() -> promotionDAO.selectAndPersistMonthlyPromotion(month));
    }

    /** Draw on startup and month rollover without consuming the customer notice. */
    public boolean refreshMonth() {
        YearMonth month = YearMonth.now(clock);
        if (month.equals(displayedMonth)) return false;
        MonthlyPromotion selected = selection(month.toString());
        Promotion offer = promotionDAO.findById(selected.getPromotionId()).orElseThrow();
        displayedMonth = month;
        List.copyOf(listeners).forEach(listener -> listener.accept(offer));
        return true;
    }

    public void addOfferListener(Consumer<Promotion> listener) { listeners.add(listener); }
    public void removeOfferListener(Consumer<Promotion> listener) { listeners.remove(listener); }

    /** Only a signed-in customer should consume this once-per-database notice. */
    public Optional<Promotion> checkMonthlyPromotionForNotice() {
        String month = YearMonth.now(clock).toString();
        MonthlyPromotion monthly = selection(month);
        if (monthly.isShown()) return Optional.empty();
        Optional<Promotion> offer = promotionDAO.findById(monthly.getPromotionId());
        if (offer.isPresent()) promotionDAO.markMonthlyPromotionShown(month);
        return offer;
    }

    public Optional<Promotion> getCurrentMonthPromotion() {
        MonthlyPromotion monthly = selection(YearMonth.now(clock).toString());
        return promotionDAO.findById(monthly.getPromotionId());
    }

    /** A typed code is only ever valid if it matches this month's selected (active) promotion. */
    public Optional<Promotion> resolveCode(String code) {
        if (Validation.isBlank(code)) {
            return Optional.empty();
        }
        return getCurrentMonthPromotion()
                .filter(Promotion::isActive)
                .filter(p -> p.getCode().equalsIgnoreCase(code.trim()));
    }

    public Optional<Promotion> findById(int promotionId) {
        return promotionDAO.findById(promotionId);
    }

    public PricingStrategy pricingFor(Promotion promotionOrNull) {
        PricingStrategy base = new StandardPricing();
        return promotionOrNull == null ? base : new PromotionalPricing(base, promotionOrNull);
    }
}
