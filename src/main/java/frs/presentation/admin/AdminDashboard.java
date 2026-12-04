package frs.presentation.admin;

import frs.business.control.AircraftController;
import frs.business.control.AirportController;
import frs.business.control.AuthController;
import frs.business.control.FlightManagementController;
import frs.business.control.RouteController;
import frs.business.domain.User;
import frs.presentation.common.DashboardView;

/** Role-specific dashboard for Admin: manage flights, aircraft, airports and routes; view the full schedule. */
public class AdminDashboard extends DashboardView {
    public AdminDashboard(User user, AuthController authController, FlightManagementController flightController,
                           AircraftController aircraftController, AirportController airportController,
                           RouteController routeController, Runnable onLogout) {
        super(user, authController, onLogout);
        addTab("Flights", new FlightManagementView(flightController, airportController, aircraftController));
        addTab("Aircraft", new AircraftManagementView(aircraftController));
        addTab("Airports", new AirportManagementView(airportController));
        addTab("Routes", new RouteManagementView(routeController, airportController));
        addTab("Schedules", new ScheduleView(flightController, airportController));
    }
}
