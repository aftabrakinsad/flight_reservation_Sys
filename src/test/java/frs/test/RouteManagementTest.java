package frs.test;

import frs.app.SessionManager;
import frs.business.control.BookingController;
import frs.business.control.FlightManagementController;
import frs.business.control.PaymentController;
import frs.business.control.PromotionController;
import frs.business.control.RouteController;
import frs.business.domain.Aircraft;
import frs.business.domain.AuthorizationException;
import frs.business.domain.Route;
import frs.business.domain.User;
import frs.data.dao.SQLiteAircraftDAO;
import frs.data.dao.SQLiteAirportDAO;
import frs.data.dao.SQLiteFlightDAO;
import frs.data.dao.SQLitePaymentDAO;
import frs.data.dao.SQLitePromotionDAO;
import frs.data.dao.SQLiteReservationDAO;
import frs.data.dao.SQLiteRouteDAO;
import frs.data.dao.SQLiteUserDAO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/** Regression coverage for FR 3.4: the Admin "manage routes" use case. */
class RouteManagementTest extends TestDatabaseSupport {
    private final RouteController routeController =
            new RouteController(new SQLiteRouteDAO(), new SQLiteAirportDAO(), new SQLiteFlightDAO());
    private final PromotionController promotionController = new PromotionController(new SQLitePromotionDAO());
    private final PaymentController paymentController =
            new PaymentController(new SQLitePaymentDAO(), new SQLiteReservationDAO(), new SQLiteFlightDAO());
    private final BookingController bookingController = new BookingController(new SQLiteReservationDAO(),
            new SQLiteFlightDAO(), new SQLiteAircraftDAO(), promotionController, paymentController);
    private final FlightManagementController flightController = new FlightManagementController(
            new SQLiteFlightDAO(), new SQLiteAircraftDAO(), new SQLiteReservationDAO(), new SQLiteRouteDAO(),
            bookingController);

    @BeforeEach
    void loginAsAdmin() {
        User admin = new SQLiteUserDAO().findByUsername("admin").orElseThrow();
        SessionManager.getInstance().login(admin, null);
    }

    @AfterEach
    void logout() {
        SessionManager.getInstance().logout();
    }

    @Test
    void seededFlightsAllHaveRoutes() {
        new SQLiteFlightDAO().findAll().forEach(f -> assertTrue(
                routeController.findAll().stream().anyMatch(r -> r.connects(f.getOrigin(), f.getDestination())),
                "missing route for " + f.getOrigin() + " → " + f.getDestination()));
    }

    @Test
    void routeCanBeAddedThenRemovedWhenUnused() {
        int before = routeController.findAll().size();
        Route added = routeController.addRoute("yeg", "yul");
        assertEquals("YEG", added.getOrigin());
        assertEquals(before + 1, routeController.findAll().size());
        routeController.removeRoute(added.getId());
        assertEquals(before, routeController.findAll().size());
    }

    @Test
    void invalidRoutesAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> routeController.addRoute("YYC", "YYC"));
        assertThrows(IllegalArgumentException.class, () -> routeController.addRoute("YYC", "QQQ"));
        assertThrows(IllegalArgumentException.class, () -> routeController.addRoute("YYC", "YYZ"));
    }

    @Test
    void routeUsedByFlightsCannotBeRemoved() {
        Route used = routeController.findAll().stream().filter(r -> r.connects("YYC", "YYZ")).findFirst().orElseThrow();
        assertThrows(IllegalStateException.class, () -> routeController.removeRoute(used.getId()));
    }

    @Test
    void flightsCanOnlyBeScheduledOnAnExistingRoute() {
        Aircraft aircraft = new SQLiteAircraftDAO().findAll().get(0);
        LocalDateTime dep = LocalDateTime.now().plusDays(20);
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () ->
                flightController.addFlight("ZZ500", "Zzz Air", "YEG", "YVR", dep, dep.plusHours(2), aircraft.getId(), 150.0));
        assertTrue(e.getMessage().contains("Routes tab"), e.getMessage());

        Route route = routeController.addRoute("YEG", "YVR");
        assertNotNull(flightController.addFlight("ZZ500", "Zzz Air", "YEG", "YVR", dep, dep.plusHours(2), aircraft.getId(), 150.0));
        assertThrows(IllegalStateException.class, () -> routeController.removeRoute(route.getId()));
    }

    @Test
    void onlyAnAdminCanManageRoutes() {
        SessionManager.getInstance().login(new SQLiteUserDAO().findByUsername("agent1").orElseThrow(), null);
        assertThrows(AuthorizationException.class, () -> routeController.addRoute("YEG", "YYZ"));
        int anyRoute = routeController.findAll().get(0).getId();
        assertThrows(AuthorizationException.class, () -> routeController.removeRoute(anyRoute));
    }
}
