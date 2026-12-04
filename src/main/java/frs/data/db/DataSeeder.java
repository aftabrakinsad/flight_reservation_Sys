package frs.data.db;

import frs.business.domain.Aircraft;
import frs.business.domain.Customer;
import frs.business.domain.Flight;
import frs.business.domain.Reservation;
import frs.business.domain.Role;
import frs.business.domain.Seat;
import frs.data.dao.AircraftDAO;
import frs.data.dao.AirportDAO;
import frs.data.dao.CustomerDAO;
import frs.data.dao.FlightDAO;
import frs.data.dao.PromotionDAO;
import frs.data.dao.ReservationDAO;
import frs.data.dao.SQLiteAircraftDAO;
import frs.data.dao.SQLiteAirportDAO;
import frs.data.dao.SQLiteCustomerDAO;
import frs.data.dao.SQLiteFlightDAO;
import frs.data.dao.SQLitePromotionDAO;
import frs.data.dao.SQLiteReservationDAO;
import frs.data.dao.SQLiteUserDAO;
import frs.data.dao.UserDAO;
import frs.util.ConfirmationCodeGenerator;
import frs.util.PasswordUtil;

import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Seeds a handful of demo accounts, flights and promotions on first run so
 * the app is demoable without manual data entry.
 */
public final class DataSeeder {
    private DataSeeder() {}

    public static void seedIfEmpty() {
        seedUsersIfEmpty();
        seedAirportsIfEmpty();
        seedFlightsIfEmpty();
        seedRoutesIfEmpty();
        seedPromotionsIfEmpty();
    }

    /**
     * Gives every airport pair that already has flights a route. Runs on any database
     * without routes, so one created before routes existed is upgraded on its next launch.
     */
    private static void seedRoutesIfEmpty() {
        if (!isTableEmpty("routes")) {
            return;
        }
        try (Statement st = DatabaseManager.getInstance().getConnection().createStatement()) {
            st.executeUpdate("INSERT INTO routes (origin, destination) "
                    + "SELECT DISTINCT origin, destination FROM flights WHERE origin <> destination");
        } catch (SQLException e) {
            throw new RuntimeException("Failed to seed routes", e);
        }
    }

    private static void seedAirportsIfEmpty() {
        if (!isTableEmpty("airports")) {
            return;
        }
        AirportDAO airportDAO = new SQLiteAirportDAO();
        airportDAO.insert("YYC", "Calgary");
        airportDAO.insert("YYZ", "Toronto");
        airportDAO.insert("YVR", "Vancouver");
        airportDAO.insert("YEG", "Edmonton");
        airportDAO.insert("YUL", "Montreal");
    }

    private static void seedUsersIfEmpty() {
        if (!isTableEmpty("users")) {
            return;
        }
        UserDAO userDAO = new SQLiteUserDAO();
        CustomerDAO customerDAO = new SQLiteCustomerDAO();

        seedUser(userDAO, customerDAO, "admin", "admin123", Role.ADMIN, "System Administrator", "admin@flightres.local");
        seedUser(userDAO, customerDAO, "agent1", "agent123", Role.AGENT, "Alice Agent", "agent1@flightres.local");
        seedUser(userDAO, customerDAO, "agent2", "agent123", Role.AGENT, "Bob Agent", "agent2@flightres.local");
        seedUser(userDAO, customerDAO, "cust1", "cust123", Role.CUSTOMER, "Carol Customer", "cust1@flightres.local");
        seedUser(userDAO, customerDAO, "cust2", "cust123", Role.CUSTOMER, "Dave Customer", "cust2@flightres.local");
        seedUser(userDAO, customerDAO, "cust3", "cust123", Role.CUSTOMER, "Eve Customer", "cust3@flightres.local");
    }

    private static void seedUser(UserDAO userDAO, CustomerDAO customerDAO, String username, String password,
                                  Role role, String fullName, String email) {
        String salt = PasswordUtil.generateSalt();
        String hash = PasswordUtil.hash(password, salt);
        var user = userDAO.insert(username, hash, salt, role, fullName, email);
        if (role == Role.CUSTOMER) {
            customerDAO.insert(user.getId(), fullName, email, null, null, null);
        }
    }

    private static void seedFlightsIfEmpty() {
        if (!isTableEmpty("flights")) {
            return;
        }
        AircraftDAO aircraftDAO = new SQLiteAircraftDAO();
        FlightDAO flightDAO = new SQLiteFlightDAO();

        // rows, seatsPerRow, firstRows, businessRows
        Aircraft a320 = aircraftDAO.insert("Airbus A320", 25, 6, 0, 3);   // capacity 150
        Aircraft b737 = aircraftDAO.insert("Boeing 737", 27, 6, 2, 4);    // capacity 162
        Aircraft e190 = aircraftDAO.insert("Embraer E190", 25, 4, 0, 2);  // capacity 100

        LocalDateTime now = LocalDateTime.now();

        seedFlight(flightDAO, "SB101", "SkyBook Air", "YYC", "YYZ", now.plusDays(1).withHour(8).withMinute(0), a320, 249.99, 190);
        seedFlight(flightDAO, "SB102", "SkyBook Air", "YYZ", "YYC", now.plusDays(1).withHour(14).withMinute(30), a320, 259.99, 190);
        seedFlight(flightDAO, "SB201", "SkyBook Air", "YYC", "YVR", now.plusDays(2).withHour(9).withMinute(15), b737, 189.99, 95);
        seedFlight(flightDAO, "SB202", "SkyBook Air", "YVR", "YYC", now.plusDays(2).withHour(17).withMinute(45), b737, 199.99, 95);
        seedFlight(flightDAO, "NW305", "Northwind Airlines", "YYC", "YEG", now.plusDays(1).withHour(11).withMinute(0), e190, 99.99, 55);
        seedFlight(flightDAO, "NW306", "Northwind Airlines", "YEG", "YYC", now.plusDays(1).withHour(19).withMinute(20), e190, 109.99, 55);
        seedFlight(flightDAO, "NW410", "Northwind Airlines", "YYC", "YUL", now.plusDays(3).withHour(7).withMinute(30), b737, 349.99, 210);
        seedFlight(flightDAO, "NW411", "Northwind Airlines", "YUL", "YYC", now.plusDays(4).withHour(20).withMinute(0), b737, 359.99, 210);
        seedFlight(flightDAO, "AV550", "Aurora Vista", "YYZ", "YVR", now.plusDays(5).withHour(6).withMinute(45), a320, 279.99, 300);
        seedFlight(flightDAO, "AV551", "Aurora Vista", "YVR", "YYZ", now.plusDays(6).withHour(22).withMinute(10), a320, 289.99, 300);
        seedFlight(flightDAO, "AV620", "Aurora Vista", "YYC", "YYZ", now.plusDays(7).withHour(13).withMinute(0), e190, 229.99, 190);

        // Near-full flight: seed real confirmed reservations across classes to exercise the low-availability path.
        Flight nearFull = seedFlight(flightDAO, "SB150", "SkyBook Air", "YYC", "YYZ", now.plusDays(2).withHour(6).withMinute(0), a320, 219.99, 190);
        seedConfirmedReservations(nearFull, a320);

        // Cancelled flight: should never show up in search results.
        Flight cancelled = seedFlight(flightDAO, "NW999", "Northwind Airlines", "YYC", "YVR", now.plusDays(3).withHour(10).withMinute(0), b737, 189.99, 95);
        cancelled.setStatus(Flight.Status.CANCELLED);
        flightDAO.update(cancelled);
    }

    private static Flight seedFlight(FlightDAO flightDAO, String flightNumber, String airline, String origin,
                                      String destination, LocalDateTime departure, Aircraft aircraft,
                                      double price, int durationMinutes) {
        LocalDateTime arrival = departure.plusMinutes(durationMinutes);
        return flightDAO.insert(flightNumber, airline, origin, destination, departure, arrival, aircraft.getId(), price);
    }

    /** Fills most of a flight's seats with real CONFIRMED reservations, spread across all three classes. */
    private static void seedConfirmedReservations(Flight flight, Aircraft aircraft) {
        ReservationDAO reservationDAO = new SQLiteReservationDAO();
        List<Customer> customers = new SQLiteCustomerDAO().findAll();
        if (customers.isEmpty()) return;

        List<Seat> seats = aircraft.getSeats();
        int seatsToFill = Math.min(seats.size() - 2, 14); // leave a couple of free seats
        for (int i = 0; i < seatsToFill; i++) {
            Seat seat = seats.get(i);
            Customer customer = customers.get(i % customers.size());
            String code = ConfirmationCodeGenerator.generate();
            double price = flight.getPrice() * seat.getSeatClass().getFareMultiplier();
            Reservation reservation = reservationDAO.insert(code, customer.getId(), flight.getId(), seat.getLabel(),
                    seat.getSeatClass(), null, Math.round(price * 100.0) / 100.0, null);
            reservation.confirm();
            reservationDAO.updateStatus(reservation.getId(), reservation.getStatus());
        }
    }

    private static void seedPromotionsIfEmpty() {
        if (!isTableEmpty("promotions")) {
            return;
        }
        PromotionDAO promotionDAO = new SQLitePromotionDAO();
        promotionDAO.insert("Winter Getaway", "Save on winter travel across the network.", "WINTER25", 25, true);
        promotionDAO.insert("Loyalty Bonus", "A thank-you discount for returning customers.", "LOYAL10", 10, true);
        promotionDAO.insert("Founders Freebie", "A limited-time full-fare giveaway.", "FREEFLIGHT", 100, true);
        // Which one is actually in effect this month is left to genuine random
        // selection the first time PromotionController asks (see
        // SQLitePromotionDAO.selectAndPersistMonthlyPromotion) -- it must not be
        // pinned here, or the "random" promotion is never actually random, and
        // anyone who knows the pinned code gets free flights all month.
    }

    private static boolean isTableEmpty(String tableName) {
        try (Statement st = DatabaseManager.getInstance().getConnection().createStatement()) {
            var rs = st.executeQuery("SELECT COUNT(*) AS c FROM " + tableName);
            rs.next();
            return rs.getInt("c") == 0;
        } catch (SQLException e) {
            throw new RuntimeException("Failed to check table " + tableName, e);
        }
    }
}
