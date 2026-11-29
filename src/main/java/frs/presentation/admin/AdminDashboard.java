package frs.presentation.admin;

import frs.business.control.AircraftController;
import frs.business.control.AirportController;
import frs.business.control.AuthController;
import frs.business.control.FlightManagementController;
import frs.business.domain.User;
import frs.presentation.common.DashboardView;

/** Role-specific dashboard for Admin: manage flights, aircraft, airports; view the full schedule. */
public class AdminDashboard extends DashboardView {
    public AdminDashboard(User user, AuthController authController, FlightManagementController flightController,
                           AircraftController aircraftController, AirportController airportController, Runnable onLogout) {
        super(user, authController, onLogout);
        addTab("Flights", new FlightManagementView(flightController, airportController, aircraftController));
        addTab("Aircraft", new AircraftManagementView(aircraftController));
        addTab("Airports", new AirportManagementView(airportController));
        addTab("Schedules", new ScheduleView(flightController, airportController));
    }
}
