package frs.data.dao;

import frs.business.domain.Aircraft;
import frs.data.db.DatabaseManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class SQLiteAircraftDAO implements AircraftDAO {
    private Connection conn() { return DatabaseManager.getInstance().getConnection(); }

    @Override
    public List<Aircraft> findAll() {
        String sql = "SELECT * FROM aircraft ORDER BY model";
        List<Aircraft> result = new ArrayList<>();
        try (PreparedStatement ps = conn().prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) result.add(map(rs));
            return result;
        } catch (SQLException e) {
            throw new RuntimeException("Failed to find aircraft", e);
        }
    }

    @Override
    public Optional<Aircraft> findById(int id) {
        String sql = "SELECT * FROM aircraft WHERE id = ?";
        try (PreparedStatement ps = conn().prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to find aircraft by id", e);
        }
    }

    @Override
    public Aircraft insert(String model, int rows, int seatsPerRow, int firstRows, int businessRows) {
        String sql = "INSERT INTO aircraft (model, rows, seats_per_row, first_rows, business_rows) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = conn().prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, model);
            ps.setInt(2, rows);
            ps.setInt(3, seatsPerRow);
            ps.setInt(4, firstRows);
            ps.setInt(5, businessRows);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return new Aircraft(keys.getInt(1), model, rows, seatsPerRow, firstRows, businessRows);
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to insert aircraft", e);
        }
    }

    @Override
    public void update(Aircraft aircraft) {
        String sql = "UPDATE aircraft SET model=?, rows=?, seats_per_row=?, first_rows=?, business_rows=? WHERE id=?";
        try (PreparedStatement ps = conn().prepareStatement(sql)) {
            ps.setString(1, aircraft.getModel());
            ps.setInt(2, aircraft.getRows());
            ps.setInt(3, aircraft.getSeatsPerRow());
            ps.setInt(4, aircraft.getFirstRows());
            ps.setInt(5, aircraft.getBusinessRows());
            ps.setInt(6, aircraft.getId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to update aircraft", e);
        }
    }

    @Override
    public void delete(int id) {
        String sql = "DELETE FROM aircraft WHERE id = ?";
        try (PreparedStatement ps = conn().prepareStatement(sql)) {
            ps.setInt(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Cannot delete aircraft: it is used by existing flights", e);
        }
    }

    private Aircraft map(ResultSet rs) throws SQLException {
        return new Aircraft(
                rs.getInt("id"),
                rs.getString("model"),
                rs.getInt("rows"),
                rs.getInt("seats_per_row"),
                rs.getInt("first_rows"),
                rs.getInt("business_rows")
        );
    }
}
