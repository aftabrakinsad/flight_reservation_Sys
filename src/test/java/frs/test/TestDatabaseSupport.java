package frs.test;

import frs.data.dao.SQLiteReservationDAO;
import frs.data.db.DatabaseManager;
import frs.data.db.DataSeeder;
import org.junit.jupiter.api.BeforeAll;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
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
        DataSeeder.seedIfEmpty();
    }
}
