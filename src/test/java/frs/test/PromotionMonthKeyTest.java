package frs.test;

import frs.util.DateTimeUtil;
import org.junit.jupiter.api.Test;

import java.time.YearMonth;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertTrue;

class PromotionMonthKeyTest {
    @Test void storedMonthMatchesPromotionLookupWithLocalizedDigits() {
        Locale previous = Locale.getDefault(Locale.Category.FORMAT);
        try {
            Locale.setDefault(Locale.Category.FORMAT, Locale.forLanguageTag("ar-EG-u-nu-arab"));
            YearMonth before = YearMonth.now();
            String key = DateTimeUtil.currentYearMonth();
            YearMonth after = YearMonth.now();
            assertTrue(key.equals(before.toString()) || key.equals(after.toString()), key);
        } finally {
            Locale.setDefault(Locale.Category.FORMAT, previous);
        }
    }
}
