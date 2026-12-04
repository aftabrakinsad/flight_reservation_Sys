package frs.test;

import frs.business.control.AircraftController;
import frs.business.control.AirportController;
import frs.business.control.BookingController;
import frs.business.control.CustomerController;
import frs.business.control.FlightManagementController;
import frs.business.control.PaymentController;
import frs.business.control.PaymentDetails;
import frs.business.control.PromotionController;
import frs.app.SessionManager;
import frs.business.domain.Aircraft;
import frs.business.domain.Airport;
import frs.business.domain.AuthorizationException;
import frs.business.domain.Customer;
import frs.business.domain.Flight;
import frs.business.domain.PaymentMethod;
import frs.business.domain.Reservation;
import frs.business.domain.User;
import frs.data.dao.SQLiteAircraftDAO;
import frs.data.dao.SQLiteAirportDAO;
import frs.data.dao.SQLiteCustomerDAO;
import frs.data.dao.SQLiteFlightDAO;
import frs.data.dao.SQLitePaymentDAO;
import frs.data.dao.SQLitePromotionDAO;
import frs.data.dao.SQLiteReservationDAO;
import frs.data.dao.SQLiteUserDAO;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/** Regression coverage for FR 3.4: Flight/Aircraft/Airport/Customer management. */
class AdminManagementTest extends TestDatabaseSupport {

    @BeforeAll
    static void loginAsAdmin() {
        User admin = new SQLiteUserDAO().findByUsername("admin").orElseThrow();
        SessionManager.getInstance().login(admin, null);
    }

    @AfterAll
    static void logout() {
        SessionManager.getInstance().logout();
    }

    private final PromotionController promotionController = new PromotionController(new SQLitePromotionDAO());
    private final PaymentController paymentController =
            new PaymentController(new SQLitePaymentDAO(), new SQLiteReservationDAO(), new SQLiteFlightDAO());
    private final BookingController bookingController = new BookingController(new SQLiteReservationDAO(),
            new SQLiteFlightDAO(), new SQLiteAircraftDAO(), promotionController, paymentController);
    private final FlightManagementController flightController = new FlightManagementController(
            new SQLiteFlightDAO(), new SQLiteAircraftDAO(), new SQLiteReservationDAO(), bookingController);
    private final AircraftController aircraftController =
            new AircraftController(new SQLiteAircraftDAO(), new SQLiteFlightDAO(), new SQLiteReservationDAO());
    private final AirportController airportController = new AirportController(new SQLiteAirportDAO());
    private final CustomerController customerController = new CustomerController(new SQLiteCustomerDAO(), new SQLiteUserDAO());

    @Test
    void airportCrudRoundTripsAndRejectsRemovalWhenInUse() {
        int before = airportController.findAll().size();
        airportController.addAirport("zzz", "Test City");
        assertEquals(before + 1, airportController.findAll().size());

        Airport zzz = airportController.findAll().stream().filter(a -> a.getCode().equals("ZZZ")).findFirst().orElseThrow();
        airportController.updateAirport(new Airport("ZZZ", "Renamed City"));
        assertEquals("Renamed City", airportController.findAll().stream()
                .filter(a -> a.getCode().equals("ZZZ")).findFirst().orElseThrow().getCity());

        airportController.removeAirport("ZZZ");
        assertTrue(airportController.findAll().stream().noneMatch(a -> a.getCode().equals("ZZZ")));
        assertThrows(RuntimeException.class, () -> airportController.removeAirport("YYC"));
    }

    @Test
    void aircraftCrudRoundTripsAndRejectsRemovalWhenInUse() {
        int before = aircraftController.findAll().size();
        Aircraft added = aircraftController.addAircraft("Test Jet", 10, 4, 1, 2);
        assertEquals(before + 1, aircraftController.findAll().size());
        assertEquals(40, added.getCapacity());

        aircraftController.updateAircraft(new Aircraft(added.getId(), "Test Jet XL", 12, 4, 1, 2));
        Aircraft updated = aircraftController.findAll().stream().filter(a -> a.getId() == added.getId()).findFirst().orElseThrow();
        assertEquals("Test Jet XL", updated.getModel());
        assertEquals(12, updated.getRows());

        aircraftController.removeAircraft(added.getId());
        assertTrue(aircraftController.findAll().stream().noneMatch(a -> a.getId() == added.getId()));

        int inUseId = aircraftController.findAll().get(0).getId();
        assertThrows(RuntimeException.class, () -> aircraftController.removeAircraft(inUseId));
    }

    @Test
    void flightCrudRoundTripsThroughCancelAndRemove() {
        Aircraft aircraft = aircraftController.findAll().get(0);
        int before = flightController.findAll().size();
        LocalDateTime dep = LocalDateTime.now().plusDays(20);
        Flight added = flightController.addFlight("ZZ001", "Zzz Air", "YYC", "YYZ", dep, dep.plusHours(3), aircraft.getId(), 123.45);
        assertEquals(before + 1, flightController.findAll().size());
        assertEquals(Flight.Status.SCHEDULED, added.getStatus());

        Flight toUpdate = new Flight(added.getId(), "ZZ002", added.getAirline(), added.getOrigin(), added.getDestination(),
                added.getDepartureDateTime(), added.getArrivalDateTime(), added.getAircraftId(), 150.00, added.getStatus(), added.getSeatsAvailable());
        flightController.updateFlight(toUpdate);
        Flight afterUpdate = flightController.findAll().stream().filter(f -> f.getId() == added.getId()).findFirst().orElseThrow();
        assertEquals("ZZ002", afterUpdate.getFlightNumber());
        assertEquals(150.00, afterUpdate.getPrice());

        flightController.cancelFlight(afterUpdate);
        assertEquals(Flight.Status.CANCELLED, flightController.findAll().stream()
                .filter(f -> f.getId() == added.getId()).findFirst().orElseThrow().getStatus());

        flightController.removeFlight(added.getId());
        assertTrue(flightController.findAll().stream().noneMatch(f -> f.getId() == added.getId()));
    }

    @Test
    void cancellingAFlightCancelsAndRefundsItsBookings() {
        Aircraft aircraft = aircraftController.findAll().get(0);
        LocalDateTime dep = LocalDateTime.now().plusDays(5);
        Flight flight = flightController.addFlight("ZZ900", "Zzz Air", "YYC", "YYZ", dep, dep.plusHours(3), aircraft.getId(), 100.00);

        int userId = new SQLiteUserDAO().findByUsername("cust1").orElseThrow().getId();
        int customerId = new SQLiteCustomerDAO().findByUserId(userId).orElseThrow().getId();

        Reservation confirmed = bookingController.createBooking(customerId, flight.getId(), "1A", "", userId);
        PaymentDetails approved = new PaymentDetails(PaymentMethod.CREDIT_CARD, "Carol Customer",
                "4111 1111 1111 1111", 12, dep.getYear() + 2, "123");
        paymentController.pay(confirmed.getId(), approved);

        Reservation pending = bookingController.createBooking(customerId, flight.getId(), "1B", "", userId);
        assertEquals("PENDING_PAYMENT", pending.getStatus());

        flightController.cancelFlight(flightController.findAll().stream()
                .filter(f -> f.getId() == flight.getId()).findFirst().orElseThrow());

        assertEquals("CANCELLED", bookingController.findByIdOrThrow(confirmed.getId()).getStatus());
        assertEquals(0.0, paymentController.totalRefundableBalance(confirmed.getId()));
        assertEquals("EXPIRED", bookingController.findByIdOrThrow(pending.getId()).getStatus());
    }

    @Test
    void controllersRejectInvalidInputEvenWhenNoDialogIsInvolved() {
        // These are the exact checks FlightFormDialog/AircraftFormDialog/AirportFormDialog
        // already made -- the point of this fix is that the controller enforces them too,
        // for any caller that doesn't go through those dialogs.
        LocalDateTime dep = LocalDateTime.now().plusDays(1);
        int aircraftId = aircraftController.findAll().get(0).getId();

        assertThrows(IllegalArgumentException.class, () ->
                flightController.addFlight("", "Zzz Air", "YYC", "YYZ", dep, dep.plusHours(1), aircraftId, 100.0));
        assertThrows(IllegalArgumentException.class, () ->
                flightController.addFlight("ZZ999", "Zzz Air", "YYC", "YYC", dep, dep.plusHours(1), aircraftId, 100.0));
        assertThrows(IllegalArgumentException.class, () ->
                flightController.addFlight("ZZ999", "Zzz Air", "YYC", "YYZ", dep, dep.minusHours(1), aircraftId, 100.0));
        assertThrows(IllegalArgumentException.class, () ->
                flightController.addFlight("ZZ999", "Zzz Air", "YYC", "YYZ", dep, dep.plusHours(1), aircraftId, -5.0));

        assertThrows(IllegalArgumentException.class, () -> aircraftController.addAircraft("", 10, 4, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> aircraftController.addAircraft("Bad Jet", 0, 4, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> aircraftController.addAircraft("Bad Jet", 10, 9, 0, 0));
        assertThrows(IllegalArgumentException.class, () -> aircraftController.addAircraft("Bad Jet", 5, 4, 3, 3));

        assertThrows(IllegalArgumentException.class, () -> airportController.addAirport("ZZ", "Too Short"));
        assertThrows(IllegalArgumentException.class, () -> airportController.addAirport("ZZZ", ""));
    }

    @Test
    void shrinkingAnAircraftThatWouldStrandABookingIsRejected() {
        Aircraft aircraft = aircraftController.addAircraft("Strand Test Jet", 10, 4, 0, 0); // seats 1A..10D
        LocalDateTime dep = LocalDateTime.now().plusDays(5);
        Flight flight = flightController.addFlight("ZZ910", "Zzz Air", "YYC", "YYZ", dep, dep.plusHours(3), aircraft.getId(), 100.0);

        int userId = new SQLiteUserDAO().findByUsername("cust1").orElseThrow().getId();
        int customerId = new SQLiteCustomerDAO().findByUserId(userId).orElseThrow().getId();
        bookingController.createBooking(customerId, flight.getId(), "10A", "FREEFLIGHT", userId); // only exists while rows=10

        Aircraft shrunk = new Aircraft(aircraft.getId(), aircraft.getModel(), 5, 4, 0, 0); // would drop row 10 entirely
        assertThrows(IllegalStateException.class, () -> aircraftController.updateAircraft(shrunk));
    }

    @Test
    void reassigningAFlightToAnIncompatibleAircraftIsRejected() {
        Aircraft small = aircraftController.addAircraft("Small Jet", 3, 4, 0, 0); // seats 1A..3D only
        Aircraft big = aircraftController.addAircraft("Big Jet", 10, 4, 0, 0);
        LocalDateTime dep = LocalDateTime.now().plusDays(5);
        Flight flight = flightController.addFlight("ZZ920", "Zzz Air", "YYC", "YYZ", dep, dep.plusHours(3), big.getId(), 100.0);

        int userId = new SQLiteUserDAO().findByUsername("cust1").orElseThrow().getId();
        int customerId = new SQLiteCustomerDAO().findByUserId(userId).orElseThrow().getId();
        bookingController.createBooking(customerId, flight.getId(), "10A", "FREEFLIGHT", userId); // doesn't exist on "small"

        Flight reassigned = new Flight(flight.getId(), flight.getFlightNumber(), flight.getAirline(), flight.getOrigin(),
                flight.getDestination(), flight.getDepartureDateTime(), flight.getArrivalDateTime(), small.getId(),
                flight.getPrice(), flight.getStatus(), flight.getSeatsAvailable());
        assertThrows(IllegalStateException.class, () -> flightController.updateFlight(reassigned));
    }

    @Test
    void flightsAreMarkedDepartedOnceTheirDepartureTimePasses() {
        Aircraft aircraft = aircraftController.findAll().get(0);
        LocalDateTime justPassed = LocalDateTime.now().minusMinutes(5);
        Flight flight = new SQLiteFlightDAO().insert("ZZ930", "Zzz Air", "YYC", "YYZ",
                justPassed, justPassed.plusHours(3), aircraft.getId(), 100.0);
        assertEquals(Flight.Status.SCHEDULED, flight.getStatus());

        new SQLiteFlightDAO().markDeparted(LocalDateTime.now());

        Flight afterSweep = flightController.findAll().stream().filter(f -> f.getId() == flight.getId()).findFirst().orElseThrow();
        assertEquals(Flight.Status.DEPARTED, afterSweep.getStatus());
    }

    @Test
    void adminOnlyActionsRejectAnyoneWhoIsNotSignedInAsAdmin() {
        User customerUser = new SQLiteUserDAO().findByUsername("cust1").orElseThrow();
        LocalDateTime dep = LocalDateTime.now().plusDays(1);
        int aircraftId = aircraftController.findAll().get(0).getId();
        try {
            SessionManager.getInstance().login(customerUser, null);
            assertThrows(AuthorizationException.class, () ->
                    flightController.addFlight("ZZ940", "Zzz Air", "YYC", "YYZ", dep, dep.plusHours(1), aircraftId, 100.0));
            assertThrows(AuthorizationException.class, () -> aircraftController.addAircraft("Nope Jet", 10, 4, 0, 0));
            assertThrows(AuthorizationException.class, () -> airportController.addAirport("QQQ", "Nowhere"));

            SessionManager.getInstance().logout();
            assertThrows(AuthorizationException.class, () -> aircraftController.addAircraft("Nope Jet", 10, 4, 0, 0));
        } finally {
            loginAsAdmin();
        }
    }

    @Test
    void editingALinkedCustomersNameAlsoUpdatesTheUserRecord() {
        User user = new SQLiteUserDAO().findByUsername("cust1").orElseThrow();
        Customer customer = new SQLiteCustomerDAO().findByUserId(user.getId()).orElseThrow();
        String originalName = customer.getFullName();
        try {
            customer.setFullName("Renamed Customer");
            customerController.updateProfile(customer);

            assertEquals("Renamed Customer", customerController.findById(customer.getId()).orElseThrow().getFullName());
            assertEquals("Renamed Customer", new SQLiteUserDAO().findById(user.getId()).orElseThrow().getFullName(),
                    "editing a linked customer's name must also update the users table, not just customers");
        } finally {
            customer.setFullName(originalName);
            customerController.updateProfile(customer);
        }
    }

    @Test
    void walkInCustomerCanBeCreatedAndEdited() {
        int before = customerController.findAll().size();
        Customer walkIn = customerController.createWalkInProfile("Walk In Person", "walkin@test.local",
                "403-555-0000", "123 Test St", null);
        assertNull(walkIn.getUserId());
        assertEquals(before + 1, customerController.findAll().size());

        walkIn.setPhone("403-555-9999");
        customerController.updateProfile(walkIn);
        assertEquals("403-555-9999", customerController.findById(walkIn.getId()).orElseThrow().getPhone());
    }

    @Test
    void layoutAndAircraftChangesMustPreserveTheBookedCabin() {
        Aircraft original = aircraftController.addAircraft("Two cabins", 5, 4, 0, 1);
        Aircraft replacement = aircraftController.addAircraft("Economy only", 5, 4, 0, 0);
        LocalDateTime dep = LocalDateTime.now().plusDays(4);
        Flight flight = flightController.addFlight("CAB1", "Test Air", "YYC", "YYZ", dep,
                dep.plusHours(3), original.getId(), 100);
        int userId = new SQLiteUserDAO().findByUsername("cust1").orElseThrow().getId();
        int customerId = new SQLiteCustomerDAO().findByUserId(userId).orElseThrow().getId();
        bookingController.createBooking(customerId, flight.getId(), "1A", "FREEFLIGHT", null);
        Aircraft edited = new Aircraft(original.getId(), original.getModel(), 5, 4, 0, 0);
        assertThrows(IllegalStateException.class, () -> aircraftController.updateAircraft(edited));
        Flight reassigned = new Flight(flight.getId(), flight.getFlightNumber(), flight.getAirline(),
                flight.getOrigin(), flight.getDestination(), dep, dep.plusHours(3), replacement.getId(),
                flight.getPrice(), flight.getStatus(), flight.getSeatsAvailable());
        assertThrows(IllegalStateException.class, () -> flightController.updateFlight(reassigned));
    }
}
