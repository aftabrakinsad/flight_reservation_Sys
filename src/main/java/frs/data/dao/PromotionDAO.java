package frs.data.dao;

import frs.business.domain.MonthlyPromotion;
import frs.business.domain.Promotion;

import java.util.List;
import java.util.Optional;

public interface PromotionDAO {
    List<Promotion> findAll();
    Optional<Promotion> findById(int id);
    Optional<Promotion> findByCode(String code);
    Optional<Promotion> findRandomActive();
    Promotion insert(String title, String description, String code, int discountPercent, boolean active);

    Optional<MonthlyPromotion> findMonthlyPromotion(String yearMonth);
    MonthlyPromotion selectAndPersistMonthlyPromotion(String yearMonth);
    void markMonthlyPromotionShown(String yearMonth);
}
