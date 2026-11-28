package frs.data.dao;

import frs.data.db.DatabaseManager;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

public class SQLiteAppSettingsDAO implements AppSettingsDAO {
    private Connection conn() { return DatabaseManager.getInstance().getConnection(); }

    @Override
    public Optional<String> get(String key) {
        String sql = "SELECT value FROM app_settings WHERE key = ?";
        try (PreparedStatement ps = conn().prepareStatement(sql)) {
            ps.setString(1, key);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.ofNullable(rs.getString("value")) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to read app setting " + key, e);
        }
    }

    @Override
    public void set(String key, String value) {
        String sql = "INSERT INTO app_settings (key, value) VALUES (?, ?) " +
                "ON CONFLICT(key) DO UPDATE SET value = excluded.value";
        try (PreparedStatement ps = conn().prepareStatement(sql)) {
            ps.setString(1, key);
            ps.setString(2, value);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to write app setting " + key, e);
        }
    }
}
