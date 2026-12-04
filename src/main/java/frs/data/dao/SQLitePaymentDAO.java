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
import java.util.ArrayList;
import java.util.List;

public class SQLitePaymentDAO implements PaymentDAO {
    private Connection conn() { return DatabaseManager.getInstance().getConnection(); }

    @Override
    public List<Payment> findByReservationId(int reservationId) {
        String sql = "SELECT * FROM payments WHERE reservation_id = ? ORDER BY transaction_date DESC, id DESC";
        try (PreparedStatement ps = conn().prepareStatement(sql)) {
            ps.setInt(1, reservationId);
            try (ResultSet rs = ps.executeQuery()) {
                List<Payment> result = new ArrayList<>();
                while (rs.next()) result.add(map(rs));
                return result;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to find payments by reservation id", e);
        }
    }

    @Override
    public int countFailedAttempts(int reservationId) {
        String sql = "SELECT COUNT(*) FROM payments WHERE reservation_id = ? AND status = 'FAILED'";
        try (PreparedStatement ps = conn().prepareStatement(sql)) {
            ps.setInt(1, reservationId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to count failed payment attempts", e);
        }
    }

    @Override
    public double totalRefundableBalance(int reservationId) {
        String sql = "SELECT ROUND(COALESCE(SUM(amount - refunded_amount), 0), 2) FROM payments " +
                "WHERE reservation_id = ? AND status IN ('PAID', 'PARTIALLY_REFUNDED')";
        try (PreparedStatement ps = conn().prepareStatement(sql)) {
            ps.setInt(1, reservationId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getDouble(1);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to compute refundable balance", e);
        }
    }

    @Override
    public Payment insert(int reservationId, double amount, PaymentMethod method, String cardLast4,
                           String status, String failureReason, String transactionRef) {
        String sql = "INSERT INTO payments (reservation_id, amount, method, card_last4, status, " +
                "failure_reason, transaction_ref) VALUES (?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn().prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, reservationId);
            ps.setDouble(2, amount);
            ps.setString(3, method.name());
            ps.setString(4, cardLast4);
            ps.setString(5, status);
            ps.setString(6, failureReason);
            ps.setString(7, transactionRef);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return new Payment(keys.getInt(1), reservationId, amount, method, cardLast4,
                        PaymentState.fromName(status), failureReason, transactionRef, 0, java.time.LocalDateTime.now());
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to insert payment", e);
        }
    }

    @Override
    public void applyRefund(int paymentId, double refundAmount, String newStatus) {
        String sql = "UPDATE payments SET refunded_amount = ROUND(refunded_amount + ?, 2), status = ? WHERE id = ?";
        try (PreparedStatement ps = conn().prepareStatement(sql)) {
            ps.setDouble(1, refundAmount);
            ps.setString(2, newStatus);
            ps.setInt(3, paymentId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to apply refund", e);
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
                rs.getString("failure_reason"),
                rs.getString("transaction_ref"),
                rs.getDouble("refunded_amount"),
                DateTimeUtil.fromDb(rs.getString("transaction_date"))
        );
    }
}
