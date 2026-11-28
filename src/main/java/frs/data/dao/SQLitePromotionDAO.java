package frs.data.dao;

import frs.business.domain.Promotion;
import frs.data.db.DatabaseManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class SQLitePromotionDAO implements PromotionDAO {
    private Connection conn() { return DatabaseManager.getInstance().getConnection(); }

    @Override
    public List<Promotion> findAll() {
        String sql = "SELECT * FROM promotions ORDER BY title";
        List<Promotion> result = new ArrayList<>();
        try (PreparedStatement ps = conn().prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) result.add(map(rs));
            return result;
        } catch (SQLException e) {
            throw new RuntimeException("Failed to find promotions", e);
        }
    }

    @Override
    public Optional<Promotion> findRandomActive() {
        String sql = "SELECT * FROM promotions WHERE active = 1 ORDER BY RANDOM() LIMIT 1";
        try (PreparedStatement ps = conn().prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            return rs.next() ? Optional.of(map(rs)) : Optional.empty();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to find random promotion", e);
        }
    }

    @Override
    public Promotion insert(String title, String description, int discountPercent, boolean active) {
        String sql = "INSERT INTO promotions (title, description, discount_percent, active) VALUES (?, ?, ?, ?)";
        try (PreparedStatement ps = conn().prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, title);
            ps.setString(2, description);
            ps.setInt(3, discountPercent);
            ps.setInt(4, active ? 1 : 0);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return new Promotion(keys.getInt(1), title, description, discountPercent, active);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to insert promotion", e);
        }
    }

    private Promotion map(ResultSet rs) throws SQLException {
        return new Promotion(
                rs.getInt("id"),
                rs.getString("title"),
                rs.getString("description"),
                rs.getInt("discount_percent"),
                rs.getInt("active") == 1
        );
    }
}
