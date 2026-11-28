package frs.data.dao;

import frs.business.domain.Promotion;

import java.util.List;
import java.util.Optional;

public interface PromotionDAO {
    List<Promotion> findAll();
    Optional<Promotion> findRandomActive();
    Promotion insert(String title, String description, int discountPercent, boolean active);
}
