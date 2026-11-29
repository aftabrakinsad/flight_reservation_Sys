package frs.business.control;

import frs.business.domain.MonthlyPromotion;
import frs.business.domain.PricingStrategy;
import frs.business.domain.Promotion;
import frs.business.domain.PromotionalPricing;
import frs.business.domain.StandardPricing;
import frs.data.dao.PromotionDAO;
import frs.util.DateTimeUtil;
import frs.util.Validation;

import java.util.Optional;

/**
 * Control class for the monthly-promotion mechanic. Exactly one active
 * promotion is chosen at random per calendar month and then fixed; a promo
 * code is only ever valid against that single, already-selected promotion.
 */
public class PromotionController {
    private final PromotionDAO promotionDAO;

    public PromotionController(PromotionDAO promotionDAO) {
        this.promotionDAO = promotionDAO;
    }

    /** Returns the promotion to show in the startup popup only the first time this is called in a given month. */
    public Optional<Promotion> checkMonthlyPromotionForNotice() {
        String yearMonth = DateTimeUtil.currentYearMonth();
        MonthlyPromotion monthly = promotionDAO.findMonthlyPromotion(yearMonth)
                .orElseGet(() -> promotionDAO.selectAndPersistMonthlyPromotion(yearMonth));
        if (monthly.isShown()) {
            return Optional.empty();
        }
        promotionDAO.markMonthlyPromotionShown(yearMonth);
        return promotionDAO.findById(monthly.getPromotionId());
    }

    /** Always returns this month's chosen promotion, for the permanent search-screen banner. */
    public Optional<Promotion> getCurrentMonthPromotion() {
        String yearMonth = DateTimeUtil.currentYearMonth();
        MonthlyPromotion monthly = promotionDAO.findMonthlyPromotion(yearMonth)
                .orElseGet(() -> promotionDAO.selectAndPersistMonthlyPromotion(yearMonth));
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
