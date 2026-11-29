package frs.data.dao;

import frs.business.domain.MonthlyPromotion;
import frs.business.domain.Promotion;
import frs.data.db.DatabaseManager;
import frs.util.DateTimeUtil;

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
    public Optional<Promotion> findById(int id) {
        String sql = "SELECT * FROM promotions WHERE id = ?";
        try (PreparedStatement ps = conn().prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to find promotion by id", e);
        }
    }

    @Override
    public Optional<Promotion> findByCode(String code) {
        String sql = "SELECT * FROM promotions WHERE code = ? COLLATE NOCASE";
        try (PreparedStatement ps = conn().prepareStatement(sql)) {
            ps.setString(1, code);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to find promotion by code", e);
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
    public Promotion insert(String title, String description, String code, int discountPercent, boolean active) {
        String sql = "INSERT INTO promotions (title, description, code, discount_percent, active) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn().prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, title);
            ps.setString(2, description);
            ps.setString(3, code);
            ps.setInt(4, discountPercent);
            ps.setInt(5, active ? 1 : 0);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return new Promotion(keys.getInt(1), title, description, code, discountPercent, active);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to insert promotion", e);
        }
    }

    @Override
    public Optional<MonthlyPromotion> findMonthlyPromotion(String yearMonth) {
        String sql = "SELECT * FROM monthly_promotions WHERE year_month = ?";
        try (PreparedStatement ps = conn().prepareStatement(sql)) {
            ps.setString(1, yearMonth);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapMonthly(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to find monthly promotion", e);
        }
    }

    @Override
    public MonthlyPromotion selectAndPersistMonthlyPromotion(String yearMonth) {
        Promotion chosen = findRandomActive()
                .orElseThrow(() -> new IllegalStateException("No active promotions available to select from"));
        String sql = "INSERT INTO monthly_promotions (year_month, promotion_id) VALUES (?, ?)";
        try (PreparedStatement ps = conn().prepareStatement(sql)) {
            ps.setString(1, yearMonth);
            ps.setInt(2, chosen.getId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to persist monthly promotion", e);
        }
        return findMonthlyPromotion(yearMonth).orElseThrow();
    }

    @Override
    public void markMonthlyPromotionShown(String yearMonth) {
        String sql = "UPDATE monthly_promotions SET shown_at = datetime('now') WHERE year_month = ?";
        try (PreparedStatement ps = conn().prepareStatement(sql)) {
            ps.setString(1, yearMonth);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to mark monthly promotion shown", e);
        }
    }

    private Promotion map(ResultSet rs) throws SQLException {
        return new Promotion(
                rs.getInt("id"),
                rs.getString("title"),
                rs.getString("description"),
                rs.getString("code"),
                rs.getInt("discount_percent"),
                rs.getInt("active") == 1
        );
    }

    private MonthlyPromotion mapMonthly(ResultSet rs) throws SQLException {
        String shownAt = rs.getString("shown_at");
        return new MonthlyPromotion(
                rs.getString("year_month"),
                rs.getInt("promotion_id"),
                DateTimeUtil.fromDb(rs.getString("selected_at")),
                shownAt == null ? null : DateTimeUtil.fromDb(shownAt)
        );
    }
}
