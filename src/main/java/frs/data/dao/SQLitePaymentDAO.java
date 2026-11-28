package frs.data.dao;

import frs.business.domain.Payment;
import frs.business.domain.PaymentMethod;
import frs.business.state.PaymentState;
import frs.data.db.DatabaseManager;
import frs.util.DateTimeUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.Optional;

public class SQLitePaymentDAO implements PaymentDAO {
    private Connection conn() { return DatabaseManager.getInstance().getConnection(); }

    @Override
    public Optional<Payment> findByReservationId(int reservationId) {
        String sql = "SELECT * FROM payments WHERE reservation_id = ?";
        try (PreparedStatement ps = conn().prepareStatement(sql)) {
            ps.setInt(1, reservationId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to find payment by reservation id", e);
        }
    }

    @Override
    public Payment insert(int reservationId, double amount, PaymentMethod method, String cardLast4) {
        String sql = "INSERT INTO payments (reservation_id, amount, method, card_last4, status) " +
                "VALUES (?, ?, ?, ?, 'UNPAID')";
        try (PreparedStatement ps = conn().prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, reservationId);
            ps.setDouble(2, amount);
            ps.setString(3, method.name());
            ps.setString(4, cardLast4);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return new Payment(keys.getInt(1), reservationId, amount, method, cardLast4,
                        PaymentState.fromName("UNPAID"), null);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to insert payment", e);
        }
    }

    @Override
    public void updateStatus(int paymentId, String status, LocalDateTime transactionDate) {
        String sql = "UPDATE payments SET status = ?, transaction_date = ? WHERE id = ?";
        try (PreparedStatement ps = conn().prepareStatement(sql)) {
            ps.setString(1, status);
            ps.setString(2, DateTimeUtil.toDb(transactionDate));
            ps.setInt(3, paymentId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to update payment status", e);
        }
    }

    private Payment map(ResultSet rs) throws SQLException {
        return new Payment(
                rs.getInt("id"),
                rs.getInt("reservation_id"),
                rs.getDouble("amount"),
                PaymentMethod.valueOf(rs.getString("method")),
                rs.getString("card_last4"),
                PaymentState.fromName(rs.getString("status")),
                DateTimeUtil.fromDb(rs.getString("transaction_date"))
        );
    }
}
