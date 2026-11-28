package frs.data.dao;

import frs.business.domain.Reservation;
import frs.business.state.ReservationState;
import frs.data.db.DatabaseManager;
import frs.util.DateTimeUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class SQLiteReservationDAO implements ReservationDAO {
    private Connection conn() { return DatabaseManager.getInstance().getConnection(); }

    @Override
    public List<Reservation> findAll() {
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
    public Optional<Reservation> findById(int id) {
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
    public Reservation insert(String confirmationCode, int customerId, int flightId, int seatsBooked,
                               double totalPrice, Integer createdByUserId) {
        String sql = "INSERT INTO reservations (confirmation_code, customer_id, flight_id, seats_booked, " +
                "total_price, status, created_by_user_id) VALUES (?, ?, ?, ?, ?, 'PENDING', ?)";
        try (PreparedStatement ps = conn().prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, confirmationCode);
            ps.setInt(2, customerId);
            ps.setInt(3, flightId);
            ps.setInt(4, seatsBooked);
            ps.setDouble(5, totalPrice);
            if (createdByUserId != null) ps.setInt(6, createdByUserId); else ps.setNull(6, Types.INTEGER);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return findById(keys.getInt(1)).orElseThrow();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to insert reservation", e);
        }
    }

    @Override
    public void updateStatus(int reservationId, String status) {
        String sql = "UPDATE reservations SET status = ? WHERE id = ?";
        try (PreparedStatement ps = conn().prepareStatement(sql)) {
            ps.setString(1, status);
            ps.setInt(2, reservationId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to update reservation status", e);
        }
    }

    @Override
    public void updateSeatsAndFlight(int reservationId, int flightId, int seatsBooked, double totalPrice) {
        String sql = "UPDATE reservations SET flight_id = ?, seats_booked = ?, total_price = ? WHERE id = ?";
        try (PreparedStatement ps = conn().prepareStatement(sql)) {
            ps.setInt(1, flightId);
            ps.setInt(2, seatsBooked);
            ps.setDouble(3, totalPrice);
            ps.setInt(4, reservationId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to update reservation", e);
        }
    }

    private Reservation map(ResultSet rs) throws SQLException {
        Integer createdBy = rs.getObject("created_by_user_id") != null ? rs.getInt("created_by_user_id") : null;
        return new Reservation(
                rs.getInt("id"),
                rs.getString("confirmation_code"),
                rs.getInt("customer_id"),
                rs.getInt("flight_id"),
                rs.getInt("seats_booked"),
                rs.getDouble("total_price"),
                ReservationState.fromName(rs.getString("status")),
                DateTimeUtil.fromDb(rs.getString("booking_date")),
                createdBy
        );
    }
}
