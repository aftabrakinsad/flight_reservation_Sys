package frs.business.control;

import frs.business.domain.Aircraft;
import frs.business.domain.Flight;
import frs.business.domain.PriceQuote;
import frs.business.domain.Promotion;
import frs.business.domain.Reservation;
import frs.business.domain.Role;
import frs.business.domain.Seat;
import frs.business.domain.SeatAvailability;
import frs.business.domain.StandardRefundPolicy;
import frs.data.dao.AircraftDAO;
import frs.data.dao.FlightDAO;
import frs.data.dao.ReservationDAO;
import frs.data.db.TransactionManager;
import frs.util.ConfirmationCodeGenerator;
import frs.util.DateTimeUtil;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Control class for the "Book a flight" use case, plus modifying and
 * cancelling an existing reservation. Each reservation's lifecycle is driven
 * through frs.business.state.ReservationState; this controller never flips a
 * status string directly, it calls the domain object's confirm()/cancel()/expire().
 *
 * Deliberately depends on PromotionController and PaymentController (not just
 * DAOs, unlike other controllers in this codebase) because duplicating the
 * promo-code and payment/refund rules here would create a second source of
 * truth for them.
 */
public class BookingController {
    private static final int HOLD_MINUTES = 15;

    private final ReservationDAO reservationDAO;
    private final FlightDAO flightDAO;
    private final AircraftDAO aircraftDAO;
    private final PromotionController promotionController;
    private final PaymentController paymentController;

    public BookingController(ReservationDAO reservationDAO, FlightDAO flightDAO, AircraftDAO aircraftDAO,
                              PromotionController promotionController, PaymentController paymentController) {
        this.reservationDAO = reservationDAO;
        this.flightDAO = flightDAO;
        this.aircraftDAO = aircraftDAO;
        this.promotionController = promotionController;
        this.paymentController = paymentController;
    }

    /** Preview only, no writes. Must use the exact same pricing path createBooking uses at commit time. */
    public PromoQuote quote(Flight flight, Seat seat, String promoCode) {
        boolean codeTyped = promoCode != null && !promoCode.isBlank();
        Promotion promotion = promotionController.resolveCode(promoCode).orElse(null);
        boolean codeRejected = codeTyped && promotion == null;
        PriceQuote priceQuote = promotionController.pricingFor(promotion).price(flight, seat);
        return new PromoQuote(priceQuote, promotion, codeRejected);
    }

    public List<String> findTakenSeats(int flightId) {
        return reservationDAO.findTakenSeatLabels(flightId);
    }

    /** Re-validates everything fresh, inside a transaction, independent of what a preview dialog showed. */
    public Reservation createBooking(int customerId, int flightId, String seatLabel, String promoCode, Integer createdByUserId) {
        return createBooking(customerId, flightId, seatLabel, promoCode, createdByUserId, null);
    }

    public Reservation createBooking(int customerId, int flightId, String seatLabel, String promoCode,
                                     Integer createdByUserId, Double reviewedTotal) {
        AccessControl.requireCustomerAccess(customerId);
        int actorId = AccessControl.requireUser().getId();
        if (createdByUserId != null && createdByUserId != actorId) {
            AccessControl.requireRole(Role.ADMIN);
        }
        return TransactionManager.inTransaction(() -> {
            Flight flight = flightDAO.findById(flightId)
                    .orElseThrow(() -> new IllegalArgumentException("Flight not found"));
            if (flight.getStatus() != Flight.Status.SCHEDULED) {
                throw new IllegalStateException("This flight is no longer available for booking");
            }
            if (!flight.getDepartureDateTime().isAfter(LocalDateTime.now())) {
                throw new IllegalStateException("This flight has already departed and can no longer be booked");
            }
            Aircraft aircraft = aircraftDAO.findById(flight.getAircraftId())
                    .orElseThrow(() -> new IllegalStateException("Aircraft not found for this flight"));
            Seat seat = SeatAvailability.findByLabel(aircraft, seatLabel)
                    .orElseThrow(() -> new IllegalArgumentException("Unknown seat: " + seatLabel));
            if (reservationDAO.findTakenSeatLabels(flightId).contains(seat.getLabel())) {
                throw new IllegalStateException("Seat " + seatLabel + " was just taken — please pick another seat");
            }

            Promotion promotion = promotionController.resolveCode(promoCode).orElse(null);
            PriceQuote freshQuote = promotionController.pricingFor(promotion).price(flight, seat);
            if (reviewedTotal != null && Double.compare(reviewedTotal, freshQuote.getTotal()) != 0) {
                throw new IllegalStateException("The fare or promotion changed. Please review the new total.");
            }
            String code = ConfirmationCodeGenerator.generate();
            Reservation reservation = reservationDAO.insert(code, customerId, flightId, seat.getLabel(), seat.getSeatClass(),
                    promotion == null ? null : promotion.getId(), freshQuote.getTotal(), actorId);

            if (freshQuote.getTotal() <= 0.0) {
                reservation.confirm();
                reservationDAO.updateStatus(reservation.getId(), reservation.getStatus());
            } else {
                reservationDAO.updateHoldDeadline(reservation.getId(), LocalDateTime.now().plusMinutes(HOLD_MINUTES));
            }
            return reservationDAO.findById(reservation.getId()).orElseThrow();
        });
    }

    /** Called when the user closes the payment dialog without paying. Safe no-op if the reservation already moved on. */
    public void abandon(int reservationId) {
        TransactionManager.inTransaction(() -> {
            Reservation reservation = requireReservation(reservationId);
            if ("PENDING_PAYMENT".equals(reservation.getStatus())) {
                reservation.expire();
                reservationDAO.updateStatus(reservationId, reservation.getStatus());
            }
        });
    }

    public boolean canModify(Reservation reservation) {
        return "CONFIRMED".equals(reservation.getStatus())
                && flightDAO.findById(reservation.getFlightId()).filter(Flight::isUpcoming).isPresent();
    }

    private record Change(Seat seat, ModificationQuote quote) {}

    public ModificationQuote quoteModification(Reservation reservation, int newFlightId, String newSeatLabel) {
        return prepareChange(requireReservation(reservation.getId()), newFlightId, newSeatLabel).quote();
    }

    private Change prepareChange(Reservation reservation, int newFlightId, String newSeatLabel) {
        if (!"CONFIRMED".equals(reservation.getStatus())) {
            throw new IllegalStateException("Only a confirmed reservation can be modified");
        }
        Flight oldFlight = flightDAO.findById(reservation.getFlightId()).orElseThrow();
        Flight newFlight = flightDAO.findById(newFlightId)
                .orElseThrow(() -> new IllegalArgumentException("Flight not found"));
        if (!oldFlight.isUpcoming() || !newFlight.isUpcoming()) {
            throw new IllegalStateException("Both flights must be scheduled and have a future departure.");
        }
        if (!oldFlight.getOrigin().equals(newFlight.getOrigin()) || !oldFlight.getDestination().equals(newFlight.getDestination())) {
            throw new IllegalArgumentException("You can only modify to another flight on the same route");
        }
        Aircraft aircraft = aircraftDAO.findById(newFlight.getAircraftId()).orElseThrow();
        Seat seat = aircraft.findSeat(newSeatLabel)
                .orElseThrow(() -> new IllegalArgumentException("Unknown seat: " + newSeatLabel));
        boolean keepingSeat = newFlightId == oldFlight.getId() && seat.getLabel().equalsIgnoreCase(reservation.getSeatLabel());
        if (keepingSeat) {
            throw new IllegalStateException("Choose a different flight or seat.");
        }
        if (reservationDAO.findTakenSeatLabels(newFlightId).contains(seat.getLabel())) {
            throw new IllegalStateException("Seat " + seat.getLabel() + " was just taken — please pick another seat");
        }
        requireMatchingPayment(reservation);
        if (newFlightId == oldFlight.getId() && seat.getSeatClass() == reservation.getSeatClass()) {
            return new Change(seat, new ModificationQuote(reservation.getTotalPrice(), reservation.getTotalPrice()));
        }
        Promotion originalPromotion = reservation.getPromotionId() == null
                ? null : promotionController.findById(reservation.getPromotionId()).orElse(null);
        PriceQuote newQuote = promotionController.pricingFor(originalPromotion).price(newFlight, seat);
        return new Change(seat, new ModificationQuote(reservation.getTotalPrice(), newQuote.getTotal()));
    }

    public Reservation applyModification(int reservationId, int newFlightId, String newSeatLabel) {
        return applyModification(reservationId, newFlightId, newSeatLabel, null);
    }

    public Reservation applyModification(int reservationId, int newFlightId, String newSeatLabel, Double reviewedDifference) {
        return TransactionManager.inTransaction(() -> {
            Change change = prepareChange(requireReservation(reservationId), newFlightId, newSeatLabel);
            double difference = change.quote().getFareDifference();
            if (reviewedDifference != null && Double.compare(difference, reviewedDifference) != 0) {
                throw new IllegalStateException("The fare difference changed. Please review the change again.");
            }
            if (difference > 0) {
                throw new IllegalStateException("Payment is required before this change can be applied.");
            }
            if (difference < 0) {
                paymentController.refund(reservationId, -difference);
            }
            saveChange(reservationId, newFlightId, change);
            return requireReservation(reservationId);
        });
    }

    /** A declined attempt stays in the audit trail. A failed seat update rolls back the simulated charge. */
    public PaymentResult payAndModify(int reservationId, int newFlightId, String newSeatLabel,
                                      double reviewedDifference, PaymentDetails details) {
        return TransactionManager.inTransaction(() -> {
            Change change = prepareChange(requireReservation(reservationId), newFlightId, newSeatLabel);
            double difference = change.quote().getFareDifference();
            if (difference <= 0 || Double.compare(difference, reviewedDifference) != 0) {
                throw new IllegalStateException("The fare difference changed. Please review the change again.");
            }
            PaymentResult result = paymentController.chargeDifference(reservationId, difference, details);
            if (result.getOutcome() == PaymentResult.Outcome.APPROVED) {
                saveChange(reservationId, newFlightId, change);
            }
            return result;
        });
    }

    private void saveChange(int reservationId, int flightId, Change change) {
        Seat seat = change.seat();
        reservationDAO.updateSeatAndFlight(reservationId, flightId, seat.getLabel(),
                seat.getSeatClass(), change.quote().getNewTotal());
    }

    // Older demo databases can contain positive-price confirmations without a payment.
    // Never invent a payment or silently cancel such a ticket for a zero refund.
    private double requireMatchingPayment(Reservation reservation) {
        double balance = paymentController.totalRefundableBalance(reservation.getId());
        if (Math.round(balance * 100) != Math.round(reservation.getTotalPrice() * 100)) {
            throw new IllegalStateException("Payment records do not match ticket "
                    + reservation.getConfirmationCode() + ". Review the payment history before changing this booking.");
        }
        return balance;
    }

    public double previewCancellation(Reservation reservation) {
        reservation = requireReservation(reservation.getId());
        requireCancellable(reservation);
        Flight flight = flightDAO.findById(reservation.getFlightId()).orElseThrow();
        double paid = requireMatchingPayment(reservation);
        return new StandardRefundPolicy().refundableAmount(flight, paid, LocalDateTime.now());
    }

    public double cancelReservation(int reservationId) {
        return TransactionManager.inTransaction(() -> {
            Reservation reservation = requireReservation(reservationId);
            requireCancellable(reservation);
            double refundAmount = previewCancellation(reservation);
            double actuallyRefunded = refundAmount > 0 ? paymentController.refund(reservationId, refundAmount) : 0.0;
            reservation.cancel();
            reservationDAO.updateStatus(reservationId, reservation.getStatus());
            return actuallyRefunded;
        });
    }

    /**
     * Called when Admin cancels a flight: the airline is at fault, not the passenger, so every
     * affected reservation is cancelled and refunded in full regardless of the normal 24h tier,
     * and any reservation still awaiting payment has its hold released immediately.
     */
    List<Reservation> cancelReservationsForCancelledFlight(int flightId) {
        AccessControl.requireRole(Role.ADMIN);
        return TransactionManager.inTransaction(() -> {
            if (flightDAO.findById(flightId).orElseThrow().getStatus() != Flight.Status.CANCELLED) {
                throw new IllegalStateException("The flight must be cancelled before refunding its bookings.");
            }
            List<Reservation> affected = reservationDAO.findByFlight(flightId).stream()
                    .filter(r -> "PENDING_PAYMENT".equals(r.getStatus()) || "CONFIRMED".equals(r.getStatus()))
                    .toList();
            for (Reservation reservation : affected) {
                if ("PENDING_PAYMENT".equals(reservation.getStatus())) {
                    reservation.expire();
                    reservationDAO.updateStatus(reservation.getId(), reservation.getStatus());
                } else {
                    double paid = requireMatchingPayment(reservation);
                    if (paid > 0) {
                        paymentController.refund(reservation.getId(), paid);
                    }
                    reservation.cancel();
                    reservationDAO.updateStatus(reservation.getId(), reservation.getStatus());
                }
            }
            return affected;
        });
    }

    private void requireCancellable(Reservation reservation) {
        if (!"CONFIRMED".equals(reservation.getStatus())) {
            throw new IllegalStateException("Only a confirmed reservation can be cancelled this way");
        }
        Flight flight = flightDAO.findById(reservation.getFlightId())
                .orElseThrow(() -> new IllegalStateException("Flight no longer exists"));
        if (flight.getStatus() == Flight.Status.DEPARTED || !flight.getDepartureDateTime().isAfter(LocalDateTime.now())) {
            throw new IllegalStateException("This flight has already departed and can no longer be cancelled");
        }
    }

    public List<Reservation> findByCustomer(int customerId) {
        AccessControl.requireCustomerAccess(customerId);
        return reservationDAO.findByCustomer(customerId);
    }

    public List<Reservation> findAll() {
        AccessControl.requireStaff();
        return reservationDAO.findAll();
    }

    public Reservation findByIdOrThrow(int reservationId) {
        return requireReservation(reservationId);
    }

    public String generateConfirmationSummary(Reservation reservation, String passengerName) {
        reservation = requireReservation(reservation.getId());
        Flight flight = flightDAO.findById(reservation.getFlightId()).orElse(null);
        StringBuilder sb = new StringBuilder();
        sb.append("Confirmation code: ").append(reservation.getConfirmationCode()).append('\n');
        sb.append("Passenger: ").append(passengerName).append('\n');
        sb.append("Status: ").append(reservation.getStatus()).append('\n');
        if (flight != null) {
            sb.append(flight.getAirline()).append(' ').append(flight.getFlightNumber())
                    .append(": ").append(flight.getOrigin()).append(" -> ").append(flight.getDestination()).append('\n')
                    .append("Departure: ").append(flight.getDepartureDateTime().format(DateTimeUtil.DISPLAY_FORMAT)).append('\n');
        }
        sb.append("Seat: ").append(reservation.getSeatLabel()).append(" (").append(reservation.getSeatClass()).append(")\n");
        sb.append("Total: $").append(String.format("%.2f", reservation.getTotalPrice()));
        return sb.toString();
    }

    private Reservation requireReservation(int reservationId) {
        Reservation reservation = reservationDAO.findById(reservationId)
                .orElseThrow(() -> new IllegalArgumentException("Reservation not found"));
        AccessControl.requireCustomerAccess(reservation.getCustomerId());
        return reservation;
    }
}
