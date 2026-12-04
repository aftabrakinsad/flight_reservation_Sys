package frs.data.dao;

import frs.business.domain.Airport;
import frs.data.db.DatabaseManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class SQLiteAirportDAO implements AirportDAO {
    private Connection conn() { return DatabaseManager.getInstance().getConnection(); }

    @Override
    public List<Airport> findAll() {
        String sql = "SELECT * FROM airports ORDER BY city";
        List<Airport> result = new ArrayList<>();
        try (PreparedStatement ps = conn().prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) result.add(map(rs));
            return result;
        } catch (SQLException e) {
            throw new RuntimeException("Failed to find airports", e);
        }
    }

    @Override
    public Optional<Airport> findByCode(String code) {
        String sql = "SELECT * FROM airports WHERE code = ?";
        try (PreparedStatement ps = conn().prepareStatement(sql)) {
            ps.setString(1, code);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to find airport by code", e);
        }
    }

    @Override
    public Airport insert(String code, String city) {
        String sql = "INSERT INTO airports (code, city) VALUES (?, ?)";
        try (PreparedStatement ps = conn().prepareStatement(sql)) {
            ps.setString(1, code);
            ps.setString(2, city);
            ps.executeUpdate();
            return new Airport(code, city);
        } catch (SQLException e) {
            throw new RuntimeException("Failed to insert airport", e);
        }
    }

    @Override
    public void update(Airport airport) {
        String sql = "UPDATE airports SET city = ? WHERE code = ?";
        try (PreparedStatement ps = conn().prepareStatement(sql)) {
            ps.setString(1, airport.getCity());
            ps.setString(2, airport.getCode());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to update airport", e);
        }
    }

    @Override
    public void delete(String code) {
        String sql = "DELETE FROM airports WHERE code = ?";
        try (PreparedStatement ps = conn().prepareStatement(sql)) {
            ps.setString(1, code);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Cannot delete airport: it is used by existing flights or routes", e);
        }
    }

    private Airport map(ResultSet rs) throws SQLException {
        return new Airport(rs.getString("code"), rs.getString("city"));
    }
}
