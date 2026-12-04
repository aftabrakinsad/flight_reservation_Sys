package frs.data.dao;

import frs.business.domain.Route;
import frs.data.db.DatabaseManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class SQLiteRouteDAO implements RouteDAO {
    private Connection conn() { return DatabaseManager.getInstance().getConnection(); }

    @Override
    public List<Route> findAll() {
        String sql = "SELECT * FROM routes ORDER BY origin, destination";
        List<Route> result = new ArrayList<>();
        try (PreparedStatement ps = conn().prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) result.add(map(rs));
            return result;
        } catch (SQLException e) {
            throw new RuntimeException("Failed to find routes", e);
        }
    }

    @Override
    public Optional<Route> findById(int id) {
        String sql = "SELECT * FROM routes WHERE id = ?";
        try (PreparedStatement ps = conn().prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to find route", e);
        }
    }

    @Override
    public Optional<Route> findByAirports(String origin, String destination) {
        String sql = "SELECT * FROM routes WHERE origin = ? AND destination = ?";
        try (PreparedStatement ps = conn().prepareStatement(sql)) {
            ps.setString(1, origin);
            ps.setString(2, destination);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to find route", e);
        }
    }

    @Override
    public Route insert(String origin, String destination) {
        String sql = "INSERT INTO routes (origin, destination) VALUES (?, ?)";
        try (PreparedStatement ps = conn().prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, origin);
            ps.setString(2, destination);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return new Route(keys.getInt(1), origin, destination);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to insert route", e);
        }
    }

    @Override
    public void delete(int id) {
        String sql = "DELETE FROM routes WHERE id = ?";
        try (PreparedStatement ps = conn().prepareStatement(sql)) {
            ps.setInt(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to delete route", e);
        }
    }

    private Route map(ResultSet rs) throws SQLException {
        return new Route(rs.getInt("id"), rs.getString("origin"), rs.getString("destination"));
    }
}
