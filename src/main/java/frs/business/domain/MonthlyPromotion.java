package frs.business.domain;

import java.time.LocalDateTime;

public class MonthlyPromotion {
    private final String yearMonth;
    private final int promotionId;
    private final LocalDateTime selectedAt;
    private final LocalDateTime shownAt;

    public MonthlyPromotion(String yearMonth, int promotionId, LocalDateTime selectedAt, LocalDateTime shownAt) {
        this.yearMonth = yearMonth;
        this.promotionId = promotionId;
        this.selectedAt = selectedAt;
        this.shownAt = shownAt;
    }

    public boolean isShown() { return shownAt != null; }

    public String getYearMonth() { return yearMonth; }
    public int getPromotionId() { return promotionId; }
    public LocalDateTime getSelectedAt() { return selectedAt; }
    public LocalDateTime getShownAt() { return shownAt; }
}
