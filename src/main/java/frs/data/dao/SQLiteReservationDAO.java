package frs.data.dao;

import frs.business.domain.Reservation;
import frs.business.domain.SeatClass;
import frs.business.state.ReservationState;
import frs.data.db.DatabaseManager;
import frs.util.DateTimeUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class SQLiteReservationDAO implements ReservationDAO {
    private Connection conn() { return DatabaseManager.getInstance().getConnection(); }

    @Override
    public List<Reservation> findAll() {
        expireHolds(LocalDateTime.now());
        String sql = "SELECT * FROM reservations ORDER BY booking_date DESC";
        List<Reservation> result = new ArrayList<>();
        try (PreparedStatement ps = conn().prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) result.add(map(rs));
            return result;
        } catch (SQLException e) {
            throw new RuntimeException("Failed to find reservations", e);
        }
    }

    @Override
    public List<Reservation> findByCustomer(int customerId) {
        expireHolds(LocalDateTime.now());
        String sql = "SELECT * FROM reservations WHERE customer_id = ? ORDER BY booking_date DESC";
        try (PreparedStatement ps = conn().prepareStatement(sql)) {
            ps.setInt(1, customerId);
            try (ResultSet rs = ps.executeQuery()) {
                List<Reservation> result = new ArrayList<>();
                while (rs.next()) result.add(map(rs));
                return result;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to find reservations by customer", e);
        }
    }

    @Override
    public List<Reservation> findByFlight(int flightId) {
        expireHolds(LocalDateTime.now());
        String sql = "SELECT * FROM reservations WHERE flight_id = ? ORDER BY booking_date DESC";
        try (PreparedStatement ps = conn().prepareStatement(sql)) {
            ps.setInt(1, flightId);
            try (ResultSet rs = ps.executeQuery()) {
                List<Reservation> result = new ArrayList<>();
                while (rs.next()) result.add(map(rs));
                return result;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to find reservations by flight", e);
        }
    }

    @Override
    public Optional<Reservation> findById(int id) {
        expireHolds(LocalDateTime.now());
        String sql = "SELECT * FROM reservations WHERE id = ?";
        try (PreparedStatement ps = conn().prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to find reservation by id", e);
        }
    }

    @Override
    public List<String> findTakenSeatLabels(int flightId) {
        expireHolds(LocalDateTime.now());
        String sql = "SELECT upper(seat_label) AS seat_label FROM reservations WHERE flight_id = ? AND status IN ('PENDING_PAYMENT','CONFIRMED')";
        try (PreparedStatement ps = conn().prepareStatement(sql)) {
            ps.setInt(1, flightId);
            try (ResultSet rs = ps.executeQuery()) {
                List<String> result = new ArrayList<>();
                while (rs.next()) result.add(rs.getString("seat_label"));
                return result;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to find taken seats", e);
        }
    }

    @Override
    public Reservation insert(String confirmationCode, int customerId, int flightId, String seatLabel,
                               SeatClass seatClass, Integer promotionId, double totalPrice, Integer createdByUserId) {
        String sql = "INSERT INTO reservations (confirmation_code, customer_id, flight_id, seat_label, seat_class, " +
                "promotion_id, total_price, status, created_by_user_id) VALUES (?, ?, ?, ?, ?, ?, ?, 'PENDING_PAYMENT', ?)";
        try (PreparedStatement ps = conn().prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, confirmationCode);
            ps.setInt(2, customerId);
            ps.setInt(3, flightId);
            ps.setString(4, seatLabel);
            ps.setString(5, seatClass.name());
            if (promotionId != null) ps.setInt(6, promotionId); else ps.setNull(6, Types.INTEGER);
            ps.setDouble(7, totalPrice);
            if (createdByUserId != null) ps.setInt(8, createdByUserId); else ps.setNull(8, Types.INTEGER);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return findById(keys.getInt(1)).orElseThrow();
            }
        } catch (SQLException e) {
            if (e.getMessage() != null && e.getMessage().contains("UNIQUE constraint failed")) {
                throw new IllegalStateException("Seat " + seatLabel + " was just taken — please pick another seat");
            }
            throw new RuntimeException("Failed to insert reservation", e);
        }
    }

    @Override
    public void updateStatus(int reservationId, String status) {
        String sql = "UPDATE reservations SET status = ?, hold_deadline = NULL WHERE id = ?";
        try (PreparedStatement ps = conn().prepareStatement(sql)) {
            ps.setString(1, status);
            ps.setInt(2, reservationId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to update reservation status", e);
        }
    }

    @Override
    public void updateHoldDeadline(int reservationId, LocalDateTime holdDeadline) {
        String sql = "UPDATE reservations SET hold_deadline = ? WHERE id = ?";
        try (PreparedStatement ps = conn().prepareStatement(sql)) {
            ps.setString(1, DateTimeUtil.toDb(holdDeadline));
            ps.setInt(2, reservationId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to update hold deadline", e);
        }
    }

    @Override
    public void updateSeatAndFlight(int reservationId, int flightId, String seatLabel, SeatClass seatClass, double totalPrice) {
        String sql = "UPDATE reservations SET flight_id = ?, seat_label = ?, seat_class = ?, total_price = ? WHERE id = ?";
        try (PreparedStatement ps = conn().prepareStatement(sql)) {
            ps.setInt(1, flightId);
            ps.setString(2, seatLabel);
            ps.setString(3, seatClass.name());
            ps.setDouble(4, totalPrice);
            ps.setInt(5, reservationId);
            ps.executeUpdate();
        } catch (SQLException e) {
            if (e.getMessage() != null && e.getMessage().contains("UNIQUE constraint failed")) {
                throw new IllegalStateException("Seat " + seatLabel + " was just taken — please pick another seat");
            }
            throw new RuntimeException("Failed to update reservation", e);
        }
    }

    @Override
    public void expireHolds(LocalDateTime now) {
        releaseDueHolds(conn(), now);
    }

    // Release the unique active-seat claim as well as the displayed inventory.
    // Use the caller's connection so checkout and expiry share a transaction.
    static void releaseDueHolds(Connection connection, LocalDateTime now) {
        String sql = "UPDATE reservations SET status = 'EXPIRED', hold_deadline = NULL " +
                "WHERE status = 'PENDING_PAYMENT' AND hold_deadline <= ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, DateTimeUtil.toDb(now));
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to expire stale holds", e);
        }
    }

    private Reservation map(ResultSet rs) throws SQLException {
        Integer createdBy = rs.getObject("created_by_user_id") != null ? rs.getInt("created_by_user_id") : null;
        Integer promotionId = rs.getObject("promotion_id") != null ? rs.getInt("promotion_id") : null;
        String holdDeadlineStr = rs.getString("hold_deadline");
        return new Reservation(
                rs.getInt("id"),
                rs.getString("confirmation_code"),
                rs.getInt("customer_id"),
                rs.getInt("flight_id"),
                rs.getString("seat_label"),
                SeatClass.valueOf(rs.getString("seat_class")),
                promotionId,
                rs.getDouble("total_price"),
                ReservationState.fromName(rs.getString("status")),
                holdDeadlineStr == null ? null : DateTimeUtil.fromDb(holdDeadlineStr),
                DateTimeUtil.fromDb(rs.getString("booking_date")),
                createdBy
        );
    }
}
