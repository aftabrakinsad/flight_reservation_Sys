package frs.test;

import frs.business.control.AircraftController;
import frs.business.control.AirportController;
import frs.business.control.CustomerController;
import frs.business.control.FlightManagementController;
import frs.business.domain.Aircraft;
import frs.business.domain.Airport;
import frs.business.domain.Customer;
import frs.business.domain.Flight;
import frs.data.dao.SQLiteAircraftDAO;
import frs.data.dao.SQLiteAirportDAO;
import frs.data.dao.SQLiteCustomerDAO;
import frs.data.dao.SQLiteFlightDAO;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/** Regression coverage for FR 3.4: Flight/Aircraft/Airport/Customer management. */
class AdminManagementTest extends TestDatabaseSupport {

    private final FlightManagementController flightController = new FlightManagementController(new SQLiteFlightDAO());
    private final AircraftController aircraftController = new AircraftController(new SQLiteAircraftDAO());
    private final AirportController airportController = new AirportController(new SQLiteAirportDAO());
    private final CustomerController customerController = new CustomerController(new SQLiteCustomerDAO());

    @Test
    void airportCrudRoundTripsAndRejectsRemovalWhenInUse() {
        int before = airportController.findAll().size();
        airportController.addAirport("zzz", "Test City");
        assertEquals(before + 1, airportController.findAll().size());

        Airport zzz = airportController.findAll().stream().filter(a -> a.getCode().equals("ZZZ")).findFirst().orElseThrow();
        airportController.updateAirport(new Airport("ZZZ", "Renamed City"));
        assertEquals("Renamed City", airportController.findAll().stream()
                .filter(a -> a.getCode().equals("ZZZ")).findFirst().orElseThrow().getCity());

        airportController.removeAirport("ZZZ");
        assertTrue(airportController.findAll().stream().noneMatch(a -> a.getCode().equals("ZZZ")));
        assertThrows(RuntimeException.class, () -> airportController.removeAirport("YYC"));
    }

    @Test
    void aircraftCrudRoundTripsAndRejectsRemovalWhenInUse() {
        int before = aircraftController.findAll().size();
        Aircraft added = aircraftController.addAircraft("Test Jet", 10, 4, 1, 2);
        assertEquals(before + 1, aircraftController.findAll().size());
        assertEquals(40, added.getCapacity());

        aircraftController.updateAircraft(new Aircraft(added.getId(), "Test Jet XL", 12, 4, 1, 2));
        Aircraft updated = aircraftController.findAll().stream().filter(a -> a.getId() == added.getId()).findFirst().orElseThrow();
        assertEquals("Test Jet XL", updated.getModel());
        assertEquals(12, updated.getRows());

        aircraftController.removeAircraft(added.getId());
        assertTrue(aircraftController.findAll().stream().noneMatch(a -> a.getId() == added.getId()));

        int inUseId = aircraftController.findAll().get(0).getId();
        assertThrows(RuntimeException.class, () -> aircraftController.removeAircraft(inUseId));
    }

    @Test
    void flightCrudRoundTripsThroughCancelAndRemove() {
        Aircraft aircraft = aircraftController.findAll().get(0);
        int before = flightController.findAll().size();
        LocalDateTime dep = LocalDateTime.now().plusDays(20);
        Flight added = flightController.addFlight("ZZ001", "Zzz Air", "YYC", "YYZ", dep, dep.plusHours(3), aircraft.getId(), 123.45);
        assertEquals(before + 1, flightController.findAll().size());
        assertEquals(Flight.Status.SCHEDULED, added.getStatus());

        Flight toUpdate = new Flight(added.getId(), "ZZ002", added.getAirline(), added.getOrigin(), added.getDestination(),
                added.getDepartureDateTime(), added.getArrivalDateTime(), added.getAircraftId(), 150.00, added.getStatus(), added.getSeatsAvailable());
        flightController.updateFlight(toUpdate);
        Flight afterUpdate = flightController.findAll().stream().filter(f -> f.getId() == added.getId()).findFirst().orElseThrow();
        assertEquals("ZZ002", afterUpdate.getFlightNumber());
        assertEquals(150.00, afterUpdate.getPrice());

        flightController.cancelFlight(afterUpdate);
        assertEquals(Flight.Status.CANCELLED, flightController.findAll().stream()
                .filter(f -> f.getId() == added.getId()).findFirst().orElseThrow().getStatus());

        flightController.removeFlight(added.getId());
        assertTrue(flightController.findAll().stream().noneMatch(f -> f.getId() == added.getId()));
    }

    @Test
    void walkInCustomerCanBeCreatedAndEdited() {
        int before = customerController.findAll().size();
        Customer walkIn = customerController.createWalkInProfile("Walk In Person", "walkin@test.local",
                "403-555-0000", "123 Test St", null);
        assertNull(walkIn.getUserId());
        assertEquals(before + 1, customerController.findAll().size());

        walkIn.setPhone("403-555-9999");
        customerController.updateProfile(walkIn);
        assertEquals("403-555-9999", customerController.findById(walkIn.getId()).orElseThrow().getPhone());
    }
}
