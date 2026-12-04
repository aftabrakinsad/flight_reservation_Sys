package frs.test;

import frs.business.control.BookingController;
import frs.business.control.CustomerController;
import frs.business.control.FlightSearchController;
import frs.business.control.ModificationQuote;
import frs.business.control.PaymentController;
import frs.business.control.PaymentDetails;
import frs.business.control.PaymentResult;
import frs.business.control.PromoQuote;
import frs.business.control.PromotionController;
import frs.business.domain.Aircraft;
import frs.business.domain.AuthorizationException;
import frs.business.domain.Customer;
import frs.business.domain.Flight;
import frs.business.domain.PaymentMethod;
import frs.business.domain.Promotion;
import frs.business.domain.Reservation;
import frs.business.domain.StandardRefundPolicy;
import frs.business.domain.Seat;
import frs.business.domain.SeatClass;
import frs.business.domain.User;
import frs.data.dao.SQLiteAircraftDAO;
import frs.data.dao.SQLiteAirportDAO;
import frs.data.dao.SQLiteCustomerDAO;
import frs.data.dao.SQLiteFlightDAO;
import frs.data.dao.SQLitePaymentDAO;
import frs.data.dao.SQLitePromotionDAO;
import frs.data.dao.SQLiteReservationDAO;
import frs.data.dao.SQLiteUserDAO;
import frs.data.db.DatabaseManager;
import frs.app.SessionManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.sql.Statement;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.ZoneId;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Regression coverage for FR 3.2/3.5/3.7: seat selection, pricing/promos, payment, modify, cancel. */
class BookingFlowTest extends TestDatabaseSupport {

    private final FlightSearchController flightSearchController =
            new FlightSearchController(new SQLiteFlightDAO(), new SQLiteAirportDAO(), new SQLiteAircraftDAO());
    private final PromotionController promotionController = new PromotionController(new SQLitePromotionDAO());
    private final PaymentController paymentController =
            new PaymentController(new SQLitePaymentDAO(), new SQLiteReservationDAO(), new SQLiteFlightDAO());
    private final BookingController bookingController = new BookingController(new SQLiteReservationDAO(),
            new SQLiteFlightDAO(), new SQLiteAircraftDAO(), promotionController, paymentController);

    @BeforeEach
    void signIn() {
        User user = new SQLiteUserDAO().findByUsername("cust1").orElseThrow();
        SessionManager.getInstance().login(user, new SQLiteCustomerDAO().findByUserId(user.getId()).orElseThrow());
    }

    @AfterEach
    void signOut() {
        SessionManager.getInstance().logout();
    }

    private int custUserId() {
        return new SQLiteUserDAO().findByUsername("cust1").orElseThrow().getId();
    }

    private int custId() {
        User user = new SQLiteUserDAO().findByUsername("cust1").orElseThrow();
        return new SQLiteCustomerDAO().findByUserId(user.getId()).orElseThrow().getId();
    }

    private Flight sb101() {
        return flightSearchController.searchFlights("YYC", "YYZ", null, null).stream()
                .filter(f -> f.getFlightNumber().equals("SB101")).findFirst().orElseThrow();
    }

    private Seat freeSeatOn(Flight flight) {
        Aircraft aircraft = flightSearchController.getAircraft(flight.getAircraftId()).orElseThrow();
        List<String> taken = bookingController.findTakenSeats(flight.getId());
        return aircraft.getSeats().stream().filter(s -> !taken.contains(s.getLabel())).findFirst().orElseThrow();
    }

    @Test
    void zeroTotalPromoAutoConfirmsWithNoPaymentRow() {
        Flight flight = sb101();
        Seat seat = freeSeatOn(flight);
        PromoQuote quote = bookingController.quote(flight, seat, "FREEFLIGHT");
        assertEquals(100, quote.getAppliedPromotion().getDiscountPercent());
        assertEquals(0.0, quote.getPriceQuote().getTotal());

        Reservation reservation = bookingController.createBooking(custId(), flight.getId(), seat.getLabel(), "FREEFLIGHT", custUserId());
        assertEquals("CONFIRMED", reservation.getStatus());
        assertTrue(paymentController.findByReservation(reservation.getId()).isEmpty());
        assertTrue(bookingController.findTakenSeats(flight.getId()).contains(seat.getLabel()));
    }

    @Test
    void bookingAnAlreadyTakenSeatIsRejected() {
        Flight flight = sb101();
        Seat seat = freeSeatOn(flight);
        bookingController.createBooking(custId(), flight.getId(), seat.getLabel(), "FREEFLIGHT", custUserId());
        assertThrows(IllegalStateException.class,
                () -> bookingController.createBooking(custId(), flight.getId(), seat.getLabel(), "", custUserId()));
    }

    @Test
    void unrecognizedPromoCodeIsRejectedWithNoDiscount() {
        Flight flight = sb101();
        Seat seat = freeSeatOn(flight);
        PromoQuote quote = bookingController.quote(flight, seat, "NOTREAL");
        assertTrue(quote.isCodeRejected());
        assertEquals(0.0, quote.getPriceQuote().getDiscount());
    }

    @Test
    void approvedCardConfirmsAPendingReservation() {
        Flight flight = sb101();
        Seat seat = freeSeatOn(flight);
        Reservation reservation = bookingController.createBooking(custId(), flight.getId(), seat.getLabel(), "", custUserId());
        assertEquals("PENDING_PAYMENT", reservation.getStatus());
        assertNotNull(reservation.getHoldDeadline());

        PaymentDetails approved = new PaymentDetails(PaymentMethod.CREDIT_CARD, "Carol Customer",
                "4111 1111 1111 1111", 12, LocalDateTime.now().getYear() + 2, "123");
        PaymentResult result = paymentController.pay(reservation.getId(), approved);
        assertEquals(PaymentResult.Outcome.APPROVED, result.getOutcome());
        assertEquals("CONFIRMED", bookingController.findByIdOrThrow(reservation.getId()).getStatus());
    }

    @Test
    void threeDeclinesLockOutAndExpireTheHold() {
        Flight flight = sb101();
        Seat seat = freeSeatOn(flight);
        Reservation reservation = bookingController.createBooking(custId(), flight.getId(), seat.getLabel(), "", custUserId());
        PaymentDetails declined = new PaymentDetails(PaymentMethod.CREDIT_CARD, "Carol Customer",
                "4000 0000 0000 0002", 12, LocalDateTime.now().getYear() + 2, "123");

        PaymentResult d1 = paymentController.pay(reservation.getId(), declined);
        PaymentResult d2 = paymentController.pay(reservation.getId(), declined);
        PaymentResult d3 = paymentController.pay(reservation.getId(), declined);

        assertEquals(PaymentResult.Outcome.DECLINED_RETRYABLE, d1.getOutcome());
        assertEquals(2, d1.getRemainingAttempts());
        assertEquals(PaymentResult.Outcome.DECLINED_RETRYABLE, d2.getOutcome());
        assertEquals(1, d2.getRemainingAttempts());
        assertEquals(PaymentResult.Outcome.DECLINED_FINAL, d3.getOutcome());
        assertFalse(bookingController.findTakenSeats(flight.getId()).contains(seat.getLabel()));
    }

    @Test
    void startupSweepExpiresAStaleHold() throws Exception {
        Flight flight = sb101();
        Seat seat = freeSeatOn(flight);
        Reservation reservation = bookingController.createBooking(custId(), flight.getId(), seat.getLabel(), "", custUserId());

        try (Statement st = DatabaseManager.getInstance().getConnection().createStatement()) {
            st.execute("UPDATE reservations SET hold_deadline = '2000-01-01 00:00:00' WHERE id = " + reservation.getId());
        }
        new SQLiteReservationDAO().expireHolds(LocalDateTime.now());

        assertEquals("EXPIRED", bookingController.findByIdOrThrow(reservation.getId()).getStatus());
        assertFalse(bookingController.findTakenSeats(flight.getId()).contains(seat.getLabel()));
    }

    @Test
    void expiredHoldReleasesInventoryAndUniqueSeatWithoutRestart() {
        Flight f = futureFlight("LIVE1");
        Reservation r = bookingController.createBooking(custId(), f.getId(), "1A", "", custUserId());
        SQLiteReservationDAO reservations = new SQLiteReservationDAO();
        SQLiteFlightDAO flights = new SQLiteFlightDAO();
        assertEquals(f.getSeatsAvailable() - 1, flights.findById(f.getId()).orElseThrow().getSeatsAvailable());
        reservations.updateHoldDeadline(r.getId(), LocalDateTime.now().minusSeconds(1));
        assertEquals(f.getSeatsAvailable(), flights.findById(f.getId()).orElseThrow().getSeatsAvailable());
        assertFalse(bookingController.findTakenSeats(f.getId()).contains("1A"));
        assertEquals(PaymentResult.Outcome.HOLD_EXPIRED,
                paymentController.pay(r.getId(), card("4111111111111111")).getOutcome());
        assertTrue(paymentController.findByReservation(r.getId()).isEmpty());
        assertNull(bookingController.findByIdOrThrow(r.getId()).getHoldDeadline());
        Reservation replacement = bookingController.createBooking(custId(), f.getId(), "1A", "", custUserId());
        paymentController.pay(replacement.getId(), card("4111111111111111"));
        assertNull(bookingController.findByIdOrThrow(replacement.getId()).getHoldDeadline());
    }

    @Test
    void holdExpiresAtTheExactDeadline() {
        Flight f = futureFlight("LIVE2");
        Reservation r = bookingController.createBooking(custId(), f.getId(), "1A", "", custUserId());
        SQLiteReservationDAO reservations = new SQLiteReservationDAO();
        LocalDateTime deadline = LocalDateTime.now().plusSeconds(10).withNano(0);
        reservations.updateHoldDeadline(r.getId(), deadline);
        reservations.expireHolds(deadline);
        assertEquals("EXPIRED", bookingController.findByIdOrThrow(r.getId()).getStatus());
    }

    private PaymentDetails card(String number) {
        return new PaymentDetails(PaymentMethod.CREDIT_CARD, "Test Customer", number,
                12, LocalDateTime.now().getYear() + 2, "123");
    }

    private Reservation paidEconomy(String flightNumber) {
        Flight flight = futureFlight(flightNumber);
        Reservation r = bookingController.createBooking(custId(), flight.getId(), "12A", "", custUserId());
        assertEquals(PaymentResult.Outcome.APPROVED,
                paymentController.pay(r.getId(), card("4111111111111111")).getOutcome());
        return bookingController.findByIdOrThrow(r.getId());
    }

    private double upgradePrice(Reservation r) {
        double amount = bookingController.quoteModification(r, r.getFlightId(), "1A").getFareDifference();
        assertTrue(amount > 0);
        return amount;
    }

    @Test
    void upgradeRequiresTheReviewedFareAndCannotChargeTwice() {
        Reservation r = paidEconomy("UP1");
        int id = r.getId();
        int flight = r.getFlightId();
        double amount = upgradePrice(r);
        PaymentDetails approved = card("4111111111111111");
        assertThrows(IllegalStateException.class, () -> bookingController.applyModification(id, flight, "1A"));
        assertThrows(IllegalStateException.class,
                () -> bookingController.payAndModify(id, flight, "1A", amount - 1, approved));
        assertEquals("12A", bookingController.findByIdOrThrow(id).getSeatLabel());
        assertEquals(1, paymentController.findByReservation(id).size());
        assertEquals(PaymentResult.Outcome.APPROVED,
                bookingController.payAndModify(id, flight, "1A", amount, approved).getOutcome());
        Reservation changed = bookingController.findByIdOrThrow(id);
        assertEquals("1A", changed.getSeatLabel());
        assertEquals(r.getTotalPrice() + amount, changed.getTotalPrice(), 0.001);
        assertEquals(changed.getTotalPrice(), paymentController.totalRefundableBalance(id), 0.001);
        assertThrows(IllegalStateException.class,
                () -> bookingController.payAndModify(id, flight, "1A", amount, approved));
        assertEquals(2, paymentController.findByReservation(id).size());
    }

    @Test
    void declinedUpgradeKeepsTheSeatAndRecordsTheAttempt() {
        Reservation r = paidEconomy("UP2");
        PaymentResult result = bookingController.payAndModify(r.getId(), r.getFlightId(), "1A",
                upgradePrice(r), card("4000000000000002"));
        assertEquals(PaymentResult.Outcome.DECLINED_FINAL, result.getOutcome());
        assertEquals("FAILED", paymentController.findByReservation(r.getId()).get(0).getStatus());
        assertEquals("12A", bookingController.findByIdOrThrow(r.getId()).getSeatLabel());
        assertEquals(r.getTotalPrice(), paymentController.totalRefundableBalance(r.getId()), 0.001);
    }

    @Test
    void occupiedUpgradeIsRejectedBeforeCharging() {
        Reservation r = paidEconomy("UP3");
        double amount = upgradePrice(r);
        bookingController.createBooking(custId(), r.getFlightId(), "1A", "FREEFLIGHT", custUserId());
        assertThrows(IllegalStateException.class, () -> bookingController.payAndModify(
                r.getId(), r.getFlightId(), "1A", amount, card("4111111111111111")));
        assertEquals(1, paymentController.findByReservation(r.getId()).size());
        assertEquals("12A", bookingController.findByIdOrThrow(r.getId()).getSeatLabel());
    }

    @Test
    void failedSeatWriteRollsBackApprovedCharge() throws Exception {
        Reservation r = paidEconomy("UP4");
        double amount = upgradePrice(r);
        try (Statement sql = DatabaseManager.getInstance().getConnection().createStatement()) {
            sql.execute("CREATE TEMP TRIGGER reject_move BEFORE UPDATE OF seat_label ON reservations "
                    + "BEGIN SELECT RAISE(ABORT, 'forced seat failure'); END");
            try {
                RuntimeException failure = assertThrows(RuntimeException.class, () -> bookingController.payAndModify(
                        r.getId(), r.getFlightId(), "1A", amount, card("4111111111111111")));
                assertTrue(failure.getCause().getMessage().contains("forced seat failure"));
            } finally {
                sql.execute("DROP TRIGGER reject_move");
            }
        }
        assertEquals(1, paymentController.findByReservation(r.getId()).size());
        assertEquals("12A", bookingController.findByIdOrThrow(r.getId()).getSeatLabel());
    }

    @Test
    void staleRefundPreviewCannotMoveSeatOrChangeBalance() {
        Reservation r = paidEconomy("STALE1");
        int id = r.getId();
        assertThrows(IllegalStateException.class,
                () -> bookingController.applyModification(id, r.getFlightId(), "12B", -10.0));
        assertEquals("12A", bookingController.findByIdOrThrow(id).getSeatLabel());
        assertEquals(r.getTotalPrice(), paymentController.totalRefundableBalance(id), 0.001);
    }

    @Test
    void samePriceMoveNeedsNoPayment() {
        Reservation r = paidEconomy("UP5");
        Reservation changed = bookingController.applyModification(r.getId(), r.getFlightId(), "12B");
        assertEquals("12B", changed.getSeatLabel());
        assertEquals(1, paymentController.findByReservation(r.getId()).size());
    }

    @Test
    void changedCheckoutTotalDoesNotCreateAHold() {
        int flight = futureFlight("REVIEW1").getId();
        assertThrows(IllegalStateException.class,
                () -> bookingController.createBooking(custId(), flight, "1A", "", custUserId(), 0.0));
        assertFalse(bookingController.findTakenSeats(flight).contains("1A"));
        assertEquals("CONFIRMED", bookingController.createBooking(custId(), flight, "1A",
                "FREEFLIGHT", custUserId(), 0.0).getStatus());
    }

    @Test
    void customersCanOnlyReadAndEditTheirOwnProfile() {
        var users = new SQLiteUserDAO();
        var customers = new SQLiteCustomerDAO();
        var profiles = new CustomerController(customers, users);
        Customer own = profiles.findById(custId()).orElseThrow();
        profiles.updateProfile(own);
        User otherUser = users.findByUsername("cust2").orElseThrow();
        Customer other = customers.findByUserId(otherUser.getId()).orElseThrow();
        assertThrows(AuthorizationException.class, profiles::findAll);
        assertThrows(AuthorizationException.class, () -> profiles.findById(other.getId()));
        assertThrows(AuthorizationException.class, () -> profiles.updateProfile(other));
        assertThrows(AuthorizationException.class, () -> profiles.createWalkInProfile("Test", null, null, null, null));
        Customer forged = new Customer(own.getId(), otherUser.getId(), "Wrong name", null, null, null, null, 0);
        assertThrows(IllegalArgumentException.class, () -> profiles.updateProfile(forged));
        assertEquals(otherUser.getFullName(), users.findById(otherUser.getId()).orElseThrow().getFullName());
        assertEquals(own.getFullName(), profiles.findById(own.getId()).orElseThrow().getFullName());
    }

    @Test
    void cancellingAfterAPartialRefundStillRefundsWhatsActuallyLeft() {
        // Exactly the scenario a buggy totalRefundableBalance query hides: pay for Business,
        // downgrade to Economy (a real partial refund lands on the one payment row), then
        // cancel -- the cancellation refund must reflect what's still outstanding, not $0.
        // Uses a dedicated flight comfortably >24h out (not the shared sb101(), whose "tomorrow
        // at 8am" departure can drift under the 24h full-refund threshold depending on time of day).
        Aircraft sharedAircraft = new SQLiteAircraftDAO().findAll().get(0);
        LocalDateTime farDeparture = LocalDateTime.now().plusDays(10);
        Flight flight = new SQLiteFlightDAO().insert("TST301", "Test Air", "YYC", "YYZ",
                farDeparture, farDeparture.plusHours(3), sharedAircraft.getId(), 200.00);
        Aircraft aircraft = flightSearchController.getAircraft(flight.getAircraftId()).orElseThrow();
        List<String> takenBefore = bookingController.findTakenSeats(flight.getId());
        Seat businessSeat = aircraft.getSeats().stream()
                .filter(s -> s.getSeatClass() == SeatClass.BUSINESS && !takenBefore.contains(s.getLabel()))
                .findFirst().orElseThrow();
        Seat economySeat = aircraft.getSeats().stream()
                .filter(s -> s.getSeatClass() == SeatClass.ECONOMY && !takenBefore.contains(s.getLabel()))
                .findFirst().orElseThrow();

        Reservation reservation = bookingController.createBooking(custId(), flight.getId(), businessSeat.getLabel(), "", custUserId());
        PaymentDetails approved = new PaymentDetails(PaymentMethod.CREDIT_CARD, "Carol Customer",
                "4111 1111 1111 1111", 12, LocalDateTime.now().getYear() + 2, "123");
        paymentController.pay(reservation.getId(), approved);

        ModificationQuote downgrade = bookingController.quoteModification(reservation, flight.getId(), economySeat.getLabel());
        assertTrue(downgrade.getFareDifference() < 0, "moving business -> economy must cost less");
        Reservation afterDowngrade = bookingController.applyModification(reservation.getId(), flight.getId(), economySeat.getLabel());
        assertEquals("PARTIALLY_REFUNDED", paymentController.findByReservation(reservation.getId()).get(0).getStatus());

        double remainingBalance = paymentController.totalRefundableBalance(afterDowngrade.getId());
        assertTrue(remainingBalance > 0, "the still-outstanding balance on a PARTIALLY_REFUNDED payment must not read as $0");

        double refundOnCancel = bookingController.cancelReservation(afterDowngrade.getId());
        assertEquals(remainingBalance, refundOnCancel, 0.01,
                "cancelling after a partial refund must refund what's actually still outstanding, not $0");
        assertEquals("REFUNDED", paymentController.findByReservation(reservation.getId()).get(0).getStatus());
        assertTrue(refundOnCancel > 0);
    }

    @Test
    void monthlyDrawSurvivesRestartAndChangesMonthWithoutConsumingTheNotice() {
        class TestClock extends Clock {
            Instant time = Instant.parse("2040-12-31T23:59:59Z");
            public ZoneId getZone() { return ZoneOffset.UTC; }
            public Clock withZone(ZoneId zone) { return Clock.fixed(time, zone); }
            public Instant instant() { return time; }
        }
        TestClock clock = new TestClock();
        SQLitePromotionDAO dao = new SQLitePromotionDAO();
        PromotionController offers = new PromotionController(dao, clock);
        var banners = new java.util.ArrayList<Promotion>();
        offers.addOfferListener(banners::add);
        assertTrue(offers.refreshMonth());
        assertFalse(dao.findMonthlyPromotion("2040-12").orElseThrow().isShown());
        assertFalse(offers.refreshMonth());
        PromotionController reopened = new PromotionController(dao, clock);
        reopened.refreshMonth();
        assertEquals(banners.get(0).getId(), reopened.checkMonthlyPromotionForNotice().orElseThrow().getId());
        assertTrue(offers.checkMonthlyPromotionForNotice().isEmpty());
        clock.time = clock.time.plusSeconds(1);
        assertTrue(offers.refreshMonth());
        assertEquals(2, banners.size());
        assertFalse(dao.findMonthlyPromotion("2041-01").orElseThrow().isShown());
        assertEquals(banners.get(1).getId(), offers.checkMonthlyPromotionForNotice().orElseThrow().getId());
        assertTrue(reopened.checkMonthlyPromotionForNotice().isEmpty());
    }

    @Test
    void halfCentRefundRoundsUpInPreviewAndPersistedPayment() {
        Flight template = futureFlight("CENTS1");
        LocalDateTime dep = LocalDateTime.now().plusHours(8);
        Flight f = new SQLiteFlightDAO().insert("CENTS2", "Test Air", "YYC", "YYZ", dep,
                dep.plusHours(3), template.getAircraftId(), 122.07);
        Reservation ticket = bookingController.createBooking(custId(), f.getId(), "12A", "", custUserId());
        int id = ticket.getId();
        assertEquals(128.17, ticket.getTotalPrice());
        paymentController.pay(id, card("4111111111111111"));
        assertEquals(64.09, bookingController.previewCancellation(bookingController.findByIdOrThrow(id)));
        assertEquals(64.09, bookingController.cancelReservation(id));
        assertEquals(64.09, paymentController.findByReservation(id).get(0).getRefundedAmount());
        assertEquals(64.08, paymentController.totalRefundableBalance(id));
    }

    @Test
    void refundBoundaryUsesExactTimeAndWholeCents() {
        Flight f = futureFlight("CENTS3");
        StandardRefundPolicy policy = new StandardRefundPolicy();
        LocalDateTime cutoff = f.getDepartureDateTime().minusHours(24);
        assertEquals(128.17, policy.refundableAmount(f, 128.17, cutoff));
        for (int cents = 1; cents <= 52500; cents++) {
            assertEquals(((cents + 1) / 2) / 100.0,
                    policy.refundableAmount(f, cents / 100.0, cutoff.plusSeconds(1)));
        }
    }

    @Test
    void freePromotionSurvivesSeatMoveAndCancellationWithoutPayment() {
        Flight f = futureFlight("FREE2");
        Reservation r = bookingController.createBooking(custId(), f.getId(), "12A", "FREEFLIGHT", custUserId());
        Reservation moved = bookingController.applyModification(r.getId(), f.getId(), "12B", 0.0);
        assertEquals(r.getPromotionId(), moved.getPromotionId());
        assertEquals(0, bookingController.cancelReservation(r.getId()));
        assertTrue(paymentController.findByReservation(r.getId()).isEmpty());
    }

    @Test
    void monthlyPromotionSelectionIsStableAndOnlyItsOwnCodeResolves() {
        Promotion first = promotionController.getCurrentMonthPromotion().orElseThrow();
        Promotion second = promotionController.getCurrentMonthPromotion().orElseThrow();
        assertEquals(first.getId(), second.getId(), "the month's selection must not be re-rolled on every call");

        assertTrue(promotionController.resolveCode(first.getCode()).isPresent());
        String otherRealCode = List.of("WINTER25", "LOYAL10", "FREEFLIGHT").stream()
                .filter(c -> !c.equalsIgnoreCase(first.getCode())).findFirst().orElseThrow();
        assertTrue(promotionController.resolveCode(otherRealCode).isEmpty(),
                "a code other than this month's selection must not resolve, even though it names a real promotion");
    }

    @Test
    void pastDepartureFlightsAreExcludedFromSearchAndBooking() {
        Aircraft aircraft = new SQLiteAircraftDAO().findAll().get(0);
        LocalDateTime past = LocalDateTime.now().minusDays(1);
        Flight pastFlight = new SQLiteFlightDAO().insert("TST201", "Test Air", "YYC", "YYZ",
                past, past.plusHours(3), aircraft.getId(), 150.00);

        boolean stillAppearsInSearch = flightSearchController.searchFlights("YYC", "YYZ", null, null).stream()
                .anyMatch(f -> f.getId() == pastFlight.getId());
        assertFalse(stillAppearsInSearch, "a flight that already departed must not appear in search results");

        assertThrows(IllegalStateException.class,
                () -> bookingController.createBooking(custId(), pastFlight.getId(), "1A", "", custUserId()));
    }

    @Test
    void cancellingRefundsInFullAtLeast24hOutAndHalfOtherwise() {
        Aircraft aircraft = new SQLiteAircraftDAO().findAll().get(0);
        LocalDateTime now = LocalDateTime.now();
        Flight farFlight = new SQLiteFlightDAO().insert("TST101", "Test Air", "YYC", "YYZ",
                now.plusDays(10), now.plusDays(10).plusHours(3), aircraft.getId(), 200.00);
        Flight nearFlight = new SQLiteFlightDAO().insert("TST102", "Test Air", "YYC", "YYZ",
                now.plusHours(2), now.plusHours(5), aircraft.getId(), 200.00);
        PaymentDetails approved = new PaymentDetails(PaymentMethod.CREDIT_CARD, "Carol Customer",
                "4111 1111 1111 1111", 12, now.getYear() + 2, "123");

        Reservation farRes = bookingController.createBooking(custId(), farFlight.getId(), "1A", "", custUserId());
        paymentController.pay(farRes.getId(), approved);
        double farRefund = bookingController.previewCancellation(bookingController.findByIdOrThrow(farRes.getId()));
        assertEquals(paymentController.totalRefundableBalance(farRes.getId()), farRefund, 0.01);

        Reservation nearRes = bookingController.createBooking(custId(), nearFlight.getId(), "1A", "", custUserId());
        paymentController.pay(nearRes.getId(), approved);
        double nearPaid = paymentController.totalRefundableBalance(nearRes.getId());
        double nearRefund = bookingController.previewCancellation(bookingController.findByIdOrThrow(nearRes.getId()));
        assertEquals(nearPaid * 0.5, nearRefund, 0.01);

        double refunded = bookingController.cancelReservation(farRes.getId());
        assertTrue(refunded >= 0);
        assertEquals("CANCELLED", bookingController.findByIdOrThrow(farRes.getId()).getStatus());
        assertThrows(IllegalStateException.class, () -> bookingController.cancelReservation(farRes.getId()));
    }

    private Flight futureFlight(String number) {
        LocalDateTime departure = LocalDateTime.now().plusDays(5);
        return new SQLiteFlightDAO().insert(number, "Test Air", "YYC", "YYZ", departure,
                departure.plusHours(3), sb101().getAircraftId(), 200);
    }

    @Test
    void seatIdentityIsConsistentAcrossBookingAndModification() {
        int flight = futureFlight("CASE1").getId();
        Reservation first = bookingController.createBooking(custId(), flight, "1a", "FREEFLIGHT", custUserId());
        assertEquals("1A", first.getSeatLabel());
        assertThrows(IllegalStateException.class,
                () -> bookingController.createBooking(custId(), flight, "1A", "", custUserId()));
        Reservation second = bookingController.createBooking(custId(), flight, "1B", "FREEFLIGHT", custUserId());
        assertThrows(IllegalStateException.class,
                () -> bookingController.applyModification(second.getId(), flight, "1a"));
        assertEquals("2A", bookingController.applyModification(second.getId(), flight, "2a").getSeatLabel());
    }

    @Test
    void customerAccessFollowsTheSessionAndAgentsCanStillAssist() {
        int owner = custId();
        int id = bookingController.createBooking(owner, futureFlight("AUTH1").getId(), "1A",
                "FREEFLIGHT", custUserId()).getId();
        User other = new SQLiteUserDAO().findByUsername("cust2").orElseThrow();
        SessionManager.getInstance().login(other, new SQLiteCustomerDAO().findByUserId(other.getId()).orElseThrow());
        assertThrows(AuthorizationException.class, () -> bookingController.cancelReservation(id));
        assertThrows(AuthorizationException.class, () -> bookingController.findByCustomer(owner));
        assertThrows(AuthorizationException.class, bookingController::findAll);
        assertThrows(AuthorizationException.class, () -> paymentController.findByReservation(id));
        assertThrows(AuthorizationException.class, () -> paymentController.totalRefundableBalance(id));
        SessionManager.getInstance().logout();
        assertThrows(AuthorizationException.class, () -> bookingController.findByIdOrThrow(id));
        SessionManager.getInstance().login(new SQLiteUserDAO().findByUsername("agent1").orElseThrow(), null);
        assertEquals("CONFIRMED", bookingController.findByIdOrThrow(id).getStatus());
        bookingController.cancelReservation(id);
        assertEquals("CANCELLED", bookingController.findByIdOrThrow(id).getStatus());
    }

    @Test
    void cancelledTargetInvalidatesAnEarlierQuote() {
        Flight source = futureFlight("MOVE1");
        Flight target = futureFlight("MOVE2");
        Reservation r = bookingController.createBooking(custId(), source.getId(), "1A", "FREEFLIGHT", custUserId());
        bookingController.quoteModification(r, target.getId(), "1A");
        target.setStatus(Flight.Status.CANCELLED);
        new SQLiteFlightDAO().update(target);
        assertThrows(IllegalStateException.class, () -> bookingController.quoteModification(r, target.getId(), "1A"));
        assertThrows(IllegalStateException.class, () -> bookingController.applyModification(r.getId(), target.getId(), "1A"));
        assertEquals(source.getId(), bookingController.findByIdOrThrow(r.getId()).getFlightId());
    }

    @Test
    void elapsedDepartureBlocksChangesEvenBeforeStatusRefresh() {
        Flight source = futureFlight("PAST1");
        Flight target = futureFlight("PAST2");
        Reservation r = bookingController.createBooking(custId(), source.getId(), "1A", "FREEFLIGHT", custUserId());
        assertTrue(bookingController.canModify(r));
        LocalDateTime past = LocalDateTime.now().minusDays(1);
        new SQLiteFlightDAO().update(new Flight(source.getId(), source.getFlightNumber(), source.getAirline(),
                source.getOrigin(), source.getDestination(), past, past.plusHours(3), source.getAircraftId(),
                source.getPrice(), Flight.Status.SCHEDULED, source.getSeatsAvailable()));
        assertFalse(bookingController.canModify(r));
        assertThrows(IllegalStateException.class, () -> bookingController.applyModification(r.getId(), target.getId(), "1A"));
    }
}
