package frs.data.dao;

import frs.business.domain.Flight;
import frs.data.db.DatabaseManager;
import frs.util.DateTimeUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class SQLiteFlightDAO implements FlightDAO {
    private static final String SELECT_WITH_AVAILABILITY =
            "SELECT f.*, (a.rows * a.seats_per_row) AS capacity, " +
            "       (a.rows * a.seats_per_row) - (" +
            "           SELECT COUNT(*) FROM reservations r " +
            "           WHERE r.flight_id = f.id AND r.status IN ('PENDING_PAYMENT','CONFIRMED')" +
            "       ) AS seats_available " +
            "FROM flights f JOIN aircraft a ON f.aircraft_id = a.id";

    private Connection conn() { return DatabaseManager.getInstance().getConnection(); }

    private LocalDateTime refreshTimedStates() {
        LocalDateTime now = LocalDateTime.now();
        SQLiteReservationDAO.releaseDueHolds(conn(), now);
        markDeparted(now);
        return now;
    }

    @Override
    public List<Flight> findAll() {
        refreshTimedStates();
        String sql = SELECT_WITH_AVAILABILITY + " ORDER BY f.departure_datetime";
        List<Flight> result = new ArrayList<>();
        try (PreparedStatement ps = conn().prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) result.add(map(rs));
            return result;
        } catch (SQLException e) {
            throw new RuntimeException("Failed to find flights", e);
        }
    }

    @Override
    public Optional<Flight> findById(int id) {
        refreshTimedStates();
        String sql = SELECT_WITH_AVAILABILITY + " WHERE f.id = ?";
        try (PreparedStatement ps = conn().prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to find flight by id", e);
        }
    }

    @Override
    public List<Flight> search(String origin, String destination, LocalDate date, String airline) {
        LocalDateTime now = refreshTimedStates();
        // Joined against airports so origin/destination can be matched by either
        // IATA code ("YYC") or city name ("Calgary") — whatever the user typed.
        StringBuilder sql = new StringBuilder(
                SELECT_WITH_AVAILABILITY +
                " JOIN airports ao ON f.origin = ao.code " +
                " JOIN airports ad ON f.destination = ad.code " +
                " WHERE f.status = 'SCHEDULED' AND f.departure_datetime > ?");
        List<Object> params = new ArrayList<>();
        params.add(DateTimeUtil.toDb(now));
        if (origin != null && !origin.isBlank()) {
            sql.append(" AND (ao.code LIKE ? OR ao.city LIKE ?)");
            params.add("%" + origin + "%");
            params.add("%" + origin + "%");
        }
        if (destination != null && !destination.isBlank()) {
            sql.append(" AND (ad.code LIKE ? OR ad.city LIKE ?)");
            params.add("%" + destination + "%");
            params.add("%" + destination + "%");
        }
        if (date != null) {
            sql.append(" AND date(f.departure_datetime) = ?");
            params.add(date.toString());
        }
        if (airline != null && !airline.isBlank()) {
            sql.append(" AND f.airline LIKE ?");
            params.add("%" + airline + "%");
        }
        sql.append(" ORDER BY f.departure_datetime");
        try (PreparedStatement ps = conn().prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                List<Flight> result = new ArrayList<>();
                while (rs.next()) result.add(map(rs));
                return result;
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to search flights", e);
        }
    }

    @Override
    public List<String> distinctAirlines() {
        String sql = "SELECT DISTINCT airline FROM flights ORDER BY airline";
        List<String> result = new ArrayList<>();
        try (PreparedStatement ps = conn().prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) result.add(rs.getString("airline"));
            return result;
        } catch (SQLException e) {
            throw new RuntimeException("Failed to find distinct airlines", e);
        }
    }

    @Override
    public Flight insert(String flightNumber, String airline, String origin, String destination,
                          LocalDateTime departure, LocalDateTime arrival, int aircraftId, double price) {
        String sql = "INSERT INTO flights (flight_number, airline, origin, destination, departure_datetime, " +
                "arrival_datetime, aircraft_id, price, status) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'SCHEDULED')";
        try (PreparedStatement ps = conn().prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, flightNumber);
            ps.setString(2, airline);
            ps.setString(3, origin);
            ps.setString(4, destination);
            ps.setString(5, DateTimeUtil.toDb(departure));
            ps.setString(6, DateTimeUtil.toDb(arrival));
            ps.setInt(7, aircraftId);
            ps.setDouble(8, price);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                int id = keys.getInt(1);
                return findById(id).orElseThrow();
            }
        } catch (SQLException e) {
            throw new RuntimeException("Failed to insert flight", e);
        }
    }

    @Override
    public void update(Flight flight) {
        String sql = "UPDATE flights SET flight_number=?, airline=?, origin=?, destination=?, " +
                "departure_datetime=?, arrival_datetime=?, aircraft_id=?, price=?, status=? WHERE id=?";
        try (PreparedStatement ps = conn().prepareStatement(sql)) {
            ps.setString(1, flight.getFlightNumber());
            ps.setString(2, flight.getAirline());
            ps.setString(3, flight.getOrigin());
            ps.setString(4, flight.getDestination());
            ps.setString(5, DateTimeUtil.toDb(flight.getDepartureDateTime()));
            ps.setString(6, DateTimeUtil.toDb(flight.getArrivalDateTime()));
            ps.setInt(7, flight.getAircraftId());
            ps.setDouble(8, flight.getPrice());
            ps.setString(9, flight.getStatus().name());
            ps.setInt(10, flight.getId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to update flight", e);
        }
    }

    @Override
    public void delete(int id) {
        String sql = "DELETE FROM flights WHERE id = ?";
        try (PreparedStatement ps = conn().prepareStatement(sql)) {
            ps.setInt(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Cannot delete flight: it has existing reservations", e);
        }
    }

    @Override
    public void markDeparted(LocalDateTime now) {
        String sql = "UPDATE flights SET status = 'DEPARTED' WHERE status = 'SCHEDULED' AND departure_datetime <= ?";
        try (PreparedStatement ps = conn().prepareStatement(sql)) {
            ps.setString(1, DateTimeUtil.toDb(now));
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new RuntimeException("Failed to mark departed flights", e);
        }
    }

    private Flight map(ResultSet rs) throws SQLException {
        return new Flight(
                rs.getInt("id"),
                rs.getString("flight_number"),
                rs.getString("airline"),
                rs.getString("origin"),
                rs.getString("destination"),
                DateTimeUtil.fromDb(rs.getString("departure_datetime")),
                DateTimeUtil.fromDb(rs.getString("arrival_datetime")),
                rs.getInt("aircraft_id"),
                rs.getDouble("price"),
                Flight.Status.valueOf(rs.getString("status")),
                rs.getInt("seats_available")
        );
    }
}
