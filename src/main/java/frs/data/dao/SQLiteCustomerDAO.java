package frs.data.dao;

import frs.business.domain.Customer;
import frs.data.db.DatabaseManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class SQLiteCustomerDAO implements CustomerDAO {
    private Connection conn() { return DatabaseManager.getInstance().getConnection(); }

    @Override
    public List<Customer> findAll() {
        String sql = "SELECT * FROM customers ORDER BY full_name";
        List<Customer> result = new ArrayList<>();
        try (PreparedStatement ps = conn().prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) result.add(map(rs));
            return result;
        } catch (SQLException e) {
            throw new RuntimeException("Failed to find customers", e);
        }
    }

    @Override
    public Optional<Customer> findById(int id) {
        String sql = "SELECT * FROM customers WHERE id = ?";
        try (PreparedStatement ps = conn().prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to find customer by id", e);
        }
    }

    @Override
    public Optional<Customer> findByUserId(int userId) {
        String sql = "SELECT * FROM customers WHERE user_id = ?";
        try (PreparedStatement ps = conn().prepareStatement(sql)) {
            ps.setInt(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to find customer by user id", e);
        }
    }

    @Override
    public Customer insert(Integer userId, String fullName, String email, String phone, String address, String dateOfBirth) {
        String sql = "INSERT INTO customers (user_id, full_name, email, phone, address, date_of_birth, loyalty_points) " +
                "VALUES (?, ?, ?, ?, ?, ?, 0)";
        try (PreparedStatement ps = conn().prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            if (userId != null) ps.setInt(1, userId); else ps.setNull(1, Types.INTEGER);
            ps.setString(2, fullName);
            ps.setString(3, email);
            ps.setString(4, phone);
            ps.setString(5, address);
            ps.setString(6, dateOfBirth);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return new Customer(keys.getInt(1), userId, fullName, email, phone, address, dateOfBirth, 0);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to insert customer", e);
        }
    }

    @Override
    public void update(Customer customer) {
        String sql = "UPDATE customers SET full_name=?, email=?, phone=?, address=?, date_of_birth=?, loyalty_points=? WHERE id=?";
        try (PreparedStatement ps = conn().prepareStatement(sql)) {
            ps.setString(1, customer.getFullName());
            ps.setString(2, customer.getEmail());
            ps.setString(3, customer.getPhone());
            ps.setString(4, customer.getAddress());
            ps.setString(5, customer.getDateOfBirth());
            ps.setInt(6, customer.getLoyaltyPoints());
            ps.setInt(7, customer.getId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to update customer", e);
        }
    }

    private Customer map(ResultSet rs) throws SQLException {
        Integer userId = rs.getObject("user_id") != null ? rs.getInt("user_id") : null;
        return new Customer(
                rs.getInt("id"),
                userId,
                rs.getString("full_name"),
                rs.getString("email"),
                rs.getString("phone"),
                rs.getString("address"),
                rs.getString("date_of_birth"),
                rs.getInt("loyalty_points")
        );
    }
}
