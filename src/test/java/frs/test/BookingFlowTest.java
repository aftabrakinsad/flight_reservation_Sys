package frs.test;

import frs.business.control.BookingController;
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
import frs.app.SessionManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.sql.Statement;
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

        try (Statement st = frs.data.db.DatabaseManager.getInstance().getConnection().createStatement()) {
            st.execute("UPDATE reservations SET hold_deadline = '2000-01-01 00:00:00' WHERE id = " + reservation.getId());
        }
        new SQLiteReservationDAO().expireHolds(LocalDateTime.now());

        assertEquals("EXPIRED", bookingController.findByIdOrThrow(reservation.getId()).getStatus());
        assertFalse(bookingController.findTakenSeats(flight.getId()).contains(seat.getLabel()));
    }

    @Test
    void modifyingAConfirmedReservationChargesOrRefundsTheFareDifference() {
        Flight flight = sb101();
        Seat seat = freeSeatOn(flight);
        Reservation reservation = bookingController.createBooking(custId(), flight.getId(), seat.getLabel(), "", custUserId());
        PaymentDetails approved = new PaymentDetails(PaymentMethod.CREDIT_CARD, "Carol Customer",
                "4111 1111 1111 1111", 12, LocalDateTime.now().getYear() + 2, "123");
        paymentController.pay(reservation.getId(), approved);

        Seat anotherSeat = flightSearchController.getAircraft(flight.getAircraftId()).orElseThrow().getSeats().stream()
                .filter(s -> !bookingController.findTakenSeats(flight.getId()).contains(s.getLabel())
                        && !s.getLabel().equals(seat.getLabel()))
                .findFirst().orElseThrow();

        ModificationQuote quote = bookingController.quoteModification(reservation, flight.getId(), anotherSeat.getLabel());
        if (quote.getFareDifference() > 0) {
            PaymentResult charge = paymentController.chargeDifference(reservation.getId(), quote.getFareDifference(), approved);
            assertEquals(PaymentResult.Outcome.APPROVED, charge.getOutcome());
        }
        double balanceBefore = paymentController.totalRefundableBalance(reservation.getId());
        Reservation modified = bookingController.applyModification(reservation.getId(), flight.getId(), anotherSeat.getLabel());
        double balanceAfter = paymentController.totalRefundableBalance(reservation.getId());

        assertEquals(anotherSeat.getLabel(), modified.getSeatLabel());
        if (quote.getFareDifference() > 0) {
            assertEquals(balanceBefore + quote.getFareDifference(), balanceAfter, 0.01);
        } else if (quote.getFareDifference() < 0) {
            // Must land on the exact expected balance, not merely "less than before" --
            // a balance that wrongly reads $0 would still satisfy a plain "<" check.
            assertEquals(balanceBefore + quote.getFareDifference(), balanceAfter, 0.01);
            assertTrue(balanceAfter > 0, "a partial refund must leave a non-zero outstanding balance");
        }
    }

    @Test
    void aFareDifferenceChargeIsRefundedIfTheModificationThenFails() {
        // Mirrors exactly what ModifyReservationDialog.onApplyChange now does: charge the
        // fare difference first, then if applyModification fails, refund that same charge.
        Flight flight = sb101();
        Aircraft aircraft = flightSearchController.getAircraft(flight.getAircraftId()).orElseThrow();
        List<String> takenBefore = bookingController.findTakenSeats(flight.getId());
        // Pick seats of different classes so the fare difference is guaranteed non-zero.
        Seat economySeat = aircraft.getSeats().stream()
                .filter(s -> s.getSeatClass() == SeatClass.ECONOMY && !takenBefore.contains(s.getLabel()))
                .findFirst().orElseThrow();
        Seat businessSeat = aircraft.getSeats().stream()
                .filter(s -> s.getSeatClass() == SeatClass.BUSINESS
                        && !takenBefore.contains(s.getLabel()) && !s.getLabel().equals(economySeat.getLabel()))
                .findFirst().orElseThrow();

        Reservation reservation = bookingController.createBooking(custId(), flight.getId(), economySeat.getLabel(), "", custUserId());
        PaymentDetails approved = new PaymentDetails(PaymentMethod.CREDIT_CARD, "Carol Customer",
                "4111 1111 1111 1111", 12, LocalDateTime.now().getYear() + 2, "123");
        paymentController.pay(reservation.getId(), approved);
        double balanceBeforeCharge = paymentController.totalRefundableBalance(reservation.getId());

        ModificationQuote quote = bookingController.quoteModification(reservation, flight.getId(), businessSeat.getLabel());
        assertTrue(quote.getFareDifference() > 0, "moving economy -> business must cost more");

        // Someone else takes the target seat between quoting and applying.
        bookingController.createBooking(custId(), flight.getId(), businessSeat.getLabel(), "FREEFLIGHT", custUserId());

        PaymentResult charge = paymentController.chargeDifference(reservation.getId(), quote.getFareDifference(), approved);
        assertEquals(PaymentResult.Outcome.APPROVED, charge.getOutcome());

        assertThrows(IllegalStateException.class,
                () -> bookingController.applyModification(reservation.getId(), flight.getId(), businessSeat.getLabel()));

        paymentController.refund(reservation.getId(), quote.getFareDifference());
        assertEquals(balanceBeforeCharge, paymentController.totalRefundableBalance(reservation.getId()), 0.01,
                "the fare-difference charge must be fully reversed once the modification fails");
    }

    @Test
    void aPartialRefundIsReportedDistinctlyFromFullyPaid() {
        Flight flight = sb101();
        Seat seat = freeSeatOn(flight);
        Reservation reservation = bookingController.createBooking(custId(), flight.getId(), seat.getLabel(), "", custUserId());
        PaymentDetails approved = new PaymentDetails(PaymentMethod.CREDIT_CARD, "Carol Customer",
                "4111 1111 1111 1111", 12, LocalDateTime.now().getYear() + 2, "123");
        paymentController.pay(reservation.getId(), approved);

        double paidAmount = paymentController.totalRefundableBalance(reservation.getId());
        double halfRefund = Math.round(paidAmount / 2.0 * 100.0) / 100.0;
        paymentController.refund(reservation.getId(), halfRefund);

        var payments = paymentController.findByReservation(reservation.getId());
        assertEquals(1, payments.size());
        assertEquals("PARTIALLY_REFUNDED", payments.get(0).getStatus(),
                "a partial refund must not still read as PAID");
        assertTrue(payments.get(0).getRefundedAmount() > 0);

        paymentController.refund(reservation.getId(), paidAmount - halfRefund);
        assertEquals("REFUNDED", paymentController.findByReservation(reservation.getId()).get(0).getStatus());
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
        assertTrue(refundOnCancel > 0);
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
        assertThrows(AuthorizationException.class, () -> paymentController.refund(id, 1));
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
