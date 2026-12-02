package frs.test;

import frs.data.dao.SQLiteFlightDAO;
import frs.data.dao.SQLiteReservationDAO;
import frs.data.db.DatabaseManager;
import frs.data.db.DataSeeder;
import frs.util.DateTimeUtil;
import org.junit.jupiter.api.BeforeAll;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;

/**
 * Points the app at a disposable temp database for the whole test run (never
 * the real ~/.flight-reservation-system/flightres.db), then seeds it once.
 * DatabaseManager is a singleton, so user.home must be set before anything
 * touches it; the guard below makes that happen exactly once even though
 * every test class extending this runs its own @BeforeAll.
 */
public abstract class TestDatabaseSupport {
    @BeforeAll
    static void initIsolatedDatabase() throws IOException {
        if (System.getProperty("frs.test.homeSet") == null) {
            Path tempHome = Files.createTempDirectory("frs-test-home");
            System.setProperty("user.home", tempHome.toString());
            System.setProperty("frs.test.homeSet", "true");
        }
        DatabaseManager.getInstance();
        new SQLiteReservationDAO().expireHolds(LocalDateTime.now());
        new SQLiteFlightDAO().markDeparted(LocalDateTime.now());
        DataSeeder.seedIfEmpty();
        pinThisMonthsPromotionForTests();
    }

    /**
     * Production deliberately leaves the monthly promotion to genuine random
     * selection (see DataSeeder) -- pinning it there was itself one of the
     * bugs fixed in this branch. Tests still need a known, repeatable $0-total
     * promo code to exercise the auto-confirm path, so that determinism lives
     * here instead, as test-only setup, not as a production seed-data hack.
     */
    private static void pinThisMonthsPromotionForTests() throws IOException {
        String yearMonth = DateTimeUtil.currentYearMonth();
        try (Statement st = DatabaseManager.getInstance().getConnection().createStatement()) {
            var existing = st.executeQuery("SELECT COUNT(*) c FROM monthly_promotions WHERE year_month = '" + yearMonth + "'");
            existing.next();
            if (existing.getInt("c") > 0) {
                return;
            }
            var promo = st.executeQuery("SELECT id FROM promotions WHERE code = 'FREEFLIGHT'");
            promo.next();
            int promotionId = promo.getInt("id");
            st.execute("INSERT INTO monthly_promotions (year_month, promotion_id) VALUES ('" + yearMonth + "', " + promotionId + ")");
        } catch (SQLException e) {
            throw new IOException("Failed to pin test promotion", e);
        }
    }
}
