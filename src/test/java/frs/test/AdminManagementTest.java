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
import frs.data.db.DatabaseManager;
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

    private Flight scheduled(String number) {
        LocalDateTime dep = LocalDateTime.now().plusDays(10);
        return flightController.addFlight(number, "Test Air", "YYC", "YYZ", dep, dep.plusHours(3),
                aircraftController.findAll().get(0).getId(), 200);
    }

    private Flight edit(Flight f, String destination, LocalDateTime departure, double price) {
        return new Flight(f.getId(), f.getFlightNumber(), f.getAirline(), f.getOrigin(), destination,
                departure, departure.plusHours(3), f.getAircraftId(), price, f.getStatus(), f.getSeatsAvailable());
    }

    private Reservation hold(Flight f) {
        int user = new SQLiteUserDAO().findByUsername("cust1").orElseThrow().getId();
        int customer = new SQLiteCustomerDAO().findByUserId(user).orElseThrow().getId();
        return bookingController.createBooking(customer, f.getId(), "1A", "", user);
    }

    private void pay(Reservation r) {
        paymentController.pay(r.getId(), new PaymentDetails(PaymentMethod.CREDIT_CARD, "Test Customer",
                "4111111111111111", 12, LocalDateTime.now().getYear() + 2, "123"));
        assertEquals("CONFIRMED", bookingController.findByIdOrThrow(r.getId()).getStatus());
    }

    @Test
    void elapsedAndDepartedFlightsKeepPaidHistoryEvenWithStaleSelection() {
        Flight f = scheduled("HIST1");
        Reservation r = hold(f);
        pay(r);
        SQLiteFlightDAO flights = new SQLiteFlightDAO();
        flights.update(edit(f, "YYZ", LocalDateTime.now().minusDays(1), 200));
        assertThrows(IllegalStateException.class, () -> flightController.cancelFlight(f));
        assertThrows(IllegalStateException.class, () -> flightController.updateFlight(f));
        flights.markDeparted(LocalDateTime.now());
        assertThrows(IllegalStateException.class, () -> flightController.cancelFlight(f));
        assertThrows(IllegalStateException.class, () -> flightController.updateFlight(f));
        assertEquals(Flight.Status.DEPARTED, flights.findById(f.getId()).orElseThrow().getStatus());
        assertEquals("CONFIRMED", bookingController.findByIdOrThrow(r.getId()).getStatus());
        assertEquals(r.getTotalPrice(), paymentController.totalRefundableBalance(r.getId()), 0.001);
    }

    @Test
    void bookedRouteIsProtectedDuringHoldAfterPaymentAndAfterCancellation() {
        Flight f = scheduled("HIST2");
        Reservation r = hold(f);
        Flight reroute = edit(f, "YVR", f.getDepartureDateTime(), 200);
        assertThrows(IllegalStateException.class, () -> flightController.updateFlight(reroute));
        pay(r);
        assertThrows(IllegalStateException.class, () -> flightController.updateFlight(reroute));
        bookingController.cancelReservation(r.getId());
        assertThrows(IllegalStateException.class, () -> flightController.updateFlight(reroute));
        assertEquals("YYZ", new SQLiteFlightDAO().findById(f.getId()).orElseThrow().getDestination());
    }

    @Test
    void cancellationUsesLatestFlightAndCannotBeRepeatedOrUndoneByAnEdit() {
        Flight f = scheduled("HIST3");
        flightController.updateFlight(edit(f, "YYZ", f.getDepartureDateTime(), 120));
        Flight bypass = edit(f, "YYZ", f.getDepartureDateTime(), 120);
        bypass.setStatus(Flight.Status.CANCELLED);
        assertThrows(IllegalStateException.class, () -> flightController.updateFlight(bypass));
        flightController.cancelFlight(f);
        assertThrows(IllegalStateException.class, () -> flightController.cancelFlight(f));
        assertThrows(IllegalStateException.class, () -> flightController.updateFlight(f));
        Flight stored = new SQLiteFlightDAO().findById(f.getId()).orElseThrow();
        assertEquals(120, stored.getPrice());
        assertEquals(Flight.Status.CANCELLED, stored.getStatus());
    }

    @Test
    void unchangedSeatCannotRepriceAfterEitherAFareCutOrIncrease() {
        Flight f = scheduled("HIST4");
        Reservation r = hold(f);
        pay(r);
        for (double price : new double[]{100, 300}) {
            flightController.updateFlight(edit(f, "YYZ", f.getDepartureDateTime(), price));
            assertThrows(IllegalStateException.class, () -> bookingController.quoteModification(r, f.getId(), "1a"));
            assertThrows(IllegalStateException.class, () -> bookingController.applyModification(r.getId(), f.getId(), "1A"));
            assertEquals(r.getTotalPrice(), bookingController.findByIdOrThrow(r.getId()).getTotalPrice());
            assertEquals(r.getTotalPrice(), paymentController.totalRefundableBalance(r.getId()), 0.001);
            assertEquals(1, paymentController.findByReservation(r.getId()).size());
        }
    }

    @Test
    void seatRoundTripPreservesOriginalPaymentAcrossPriceChanges() {
        Flight f = scheduled("MOVE10");
        Reservation ticket = hold(f);
        pay(ticket);
        int id = ticket.getId();
        for (double price : new double[]{100, 300}) {
            flightController.updateFlight(edit(f, "YYZ", f.getDepartureDateTime(), price));
            for (String seat : new String[]{"1B", "1A"}) {
                assertEquals(0, bookingController.quoteModification(ticket, f.getId(), seat).getFareDifference());
                Reservation moved = bookingController.applyModification(id, f.getId(), seat, 0.0);
                assertEquals(seat, moved.getSeatLabel());
                assertEquals(ticket.getTotalPrice(), moved.getTotalPrice());
                assertEquals(ticket.getTotalPrice(), paymentController.totalRefundableBalance(id));
                assertEquals(1, paymentController.findByReservation(id).size());
            }
        }
    }

    @Test
    void duplicateDepartureRejectedOnAddAndEditButRecurringServiceAllowed() {
        Flight f = scheduled("DUPE1");
        LocalDateTime start = f.getDepartureDateTime().withNano(123);
        assertThrows(IllegalArgumentException.class, () -> flightController.addFlight(" dupe1 ", "TEST AIR",
                "YYC", "YYZ", start, start.plusHours(4), f.getAircraftId(), 99));
        Flight next = flightController.addFlight("DUPE1", "Test Air", "YYC", "YYZ",
                start.plusDays(1), start.plusDays(1).plusHours(3), f.getAircraftId(), 200);
        assertThrows(IllegalArgumentException.class, () -> flightController.updateFlight(edit(next, "YYZ", start, 200)));
        flightController.updateFlight(edit(f, "YYZ", start, 190));
        flightController.cancelFlight(f);
        flightController.updateFlight(edit(next, "YYZ", start, 200));
    }

    @Test
    void exactDepartureSecondCountsAndCancelledFlightsStayCancelled() throws Exception {
        Flight f = scheduled("EDGE1");
        Flight cancelled = scheduled("EDGE2");
        flightController.cancelFlight(cancelled);
        // Use an isolated past second so the explicit sweep cannot advance unrelated tickets.
        SQLiteFlightDAO dao = new SQLiteFlightDAO();
        LocalDateTime boundary = LocalDateTime.now().minusDays(1).withNano(0);
        Flight storedCancelled = dao.findById(cancelled.getId()).orElseThrow();
        dao.update(edit(storedCancelled, "YYZ", boundary, 200));
        dao.update(edit(f, "YYZ", boundary, 200));
        dao.markDeparted(boundary);
        // Read directly because normal DAO reads perform their own sweep using the real clock.
        try (var st = DatabaseManager.getInstance().getConnection().createStatement();
             var rs = st.executeQuery("SELECT status FROM flights WHERE id=" + f.getId())) {
            assertTrue(rs.next());
            assertEquals("DEPARTED", rs.getString(1));
        }
        assertEquals(Flight.Status.CANCELLED, dao.findById(cancelled.getId()).orElseThrow().getStatus());
    }

    @Test
    void missingLegacyPaymentStopsChangesAndRollsBackWholeFlightCancellation() throws Exception {
        Flight f = scheduled("LEG1");
        Reservation ticket = hold(f);
        pay(ticket);
        Reservation other = bookingController.createBooking(ticket.getCustomerId(), f.getId(), "1B", "", null);
        pay(other);
        try (var st = DatabaseManager.getInstance().getConnection().createStatement()) {
            st.executeUpdate("DELETE FROM payments WHERE reservation_id=" + other.getId());
        }
        Reservation loaded = bookingController.findByIdOrThrow(other.getId());
        assertThrows(IllegalStateException.class, () -> bookingController.previewCancellation(loaded));
        assertThrows(IllegalStateException.class, () -> bookingController.cancelReservation(other.getId()));
        assertThrows(IllegalStateException.class, () -> bookingController.applyModification(other.getId(), f.getId(), "2B"));
        assertThrows(IllegalStateException.class, () -> flightController.cancelFlight(f));
        assertEquals(Flight.Status.SCHEDULED, new SQLiteFlightDAO().findById(f.getId()).orElseThrow().getStatus());
        assertEquals("CONFIRMED", bookingController.findByIdOrThrow(ticket.getId()).getStatus());
        assertEquals(ticket.getTotalPrice(), paymentController.totalRefundableBalance(ticket.getId()));
        assertTrue(paymentController.findByReservation(other.getId()).isEmpty());
    }

    @Test
    void rejectPastSchedulesAndInvalidMoneyButAcceptOneCent() {
        Flight f = scheduled("HIST5");
        LocalDateTime dep = f.getDepartureDateTime();
        LocalDateTime past = LocalDateTime.now().minusHours(1);
        assertThrows(IllegalArgumentException.class, () -> flightController.addFlight("OLD", "Test Air",
                "YYC", "YYZ", past, dep, f.getAircraftId(), 100));
        for (double price : new double[]{0, -1, 0.001, 12.345, Double.NaN, Double.POSITIVE_INFINITY, 1_000_000}) {
            assertThrows(IllegalArgumentException.class, () -> flightController.addFlight("BAD", "Test Air",
                    "YYC", "YYZ", dep, dep.plusHours(3), f.getAircraftId(), price));
            assertThrows(IllegalArgumentException.class, () -> flightController.updateFlight(edit(f, "YYZ", dep, price)));
        }
        flightController.updateFlight(edit(f, "YYZ", dep, 0.01));
        assertEquals("PENDING_PAYMENT", hold(f).getStatus());
    }

    @Test
    void demoTicketsHaveOneMatchingPaymentEvenAfterReseeding() {
        frs.data.db.DataSeeder.seedIfEmpty();
        Flight demo = flightController.findAll().stream().filter(f -> f.getFlightNumber().equals("SB150"))
                .findFirst().orElseThrow();
        var tickets = new SQLiteReservationDAO().findByFlight(demo.getId());
        assertFalse(tickets.isEmpty());
        for (Reservation r : tickets) {
            assertEquals(1, paymentController.findByReservation(r.getId()).size());
            assertEquals(r.getTotalPrice(), paymentController.totalRefundableBalance(r.getId()), 0.001);
        }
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
        // Reading a flight now refreshes its status, even without a startup sweep.
        assertEquals(Flight.Status.DEPARTED, flight.getStatus());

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
    void editingLinkedContactDetailsAlsoUpdatesTheUserRecord() {
        User user = new SQLiteUserDAO().findByUsername("cust1").orElseThrow();
        Customer customer = new SQLiteCustomerDAO().findByUserId(user.getId()).orElseThrow();
        String originalName = customer.getFullName();
        String originalEmail = customer.getEmail();
        try {
            customer.setFullName("Renamed Customer");
            customer.setEmail("renamed@example.org");
            customerController.updateProfile(customer);

            assertEquals("renamed@example.org", new SQLiteUserDAO().findById(user.getId()).orElseThrow().getEmail());
            assertEquals("Renamed Customer", customerController.findById(customer.getId()).orElseThrow().getFullName());
            assertEquals("Renamed Customer", new SQLiteUserDAO().findById(user.getId()).orElseThrow().getFullName(),
                    "editing a linked customer's name must also update the users table, not just customers");
        } finally {
            customer.setFullName(originalName);
            customer.setEmail(originalEmail);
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
