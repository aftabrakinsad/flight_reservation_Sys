# Flight Reservation System

ENSF 614 (Advanced System Analysis and Software Design) term project — a standalone,
single-user, role-based Flight Reservation System built with Java (Swing) and SQLite.

Three roles share one application: a **Customer** searches, books, pays for, modifies and
cancels their own flights; an **Agent** manages customers, books on a customer's behalf, and
can act on any reservation; an **Admin** manages the flight schedule, aircraft and airport
network.

## Build & run

```
mvn clean package
java -jar target/flight-reservation-system.jar
```

The SQLite database is created automatically on first run at `~/.flight-reservation-system/flightres.db`,
seeded with a handful of demo accounts, flights, aircraft and promotions. **If you've pulled a
change that touched `src/main/resources/schema.sql`, delete that file before relaunching** — there's
no migration path, and the app fails with a clear message telling you to do this if it detects
an out-of-date schema.

| Role     | Username | Password |
|----------|----------|----------|
| Admin    | admin    | admin123 |
| Agent    | agent1   | agent123 |
| Agent    | agent2   | agent123 |
| Customer | cust1    | cust123  |
| Customer | cust2    | cust123  |
| Customer | cust3    | cust123  |

### Run the automated tests

```
mvn test
```

34 JUnit 5 tests (`src/test/java/frs/test/`) run against an isolated temp database created on
the fly — never the real one above. `CustomerSignUpTest` covers self-service sign-up, including
its validation and duplicate-username guard, and `RouteManagementTest` covers route management and the
rule that a flight can only be scheduled on an existing route. `BookingFlowTest` covers seat selection, pricing/promo
codes, payment (approve/decline/lockout), the $0 auto-confirm path, the startup hold-expiry
sweep, modify (fare charge and refund) and cancellation refund tiers. `AdminManagementTest`
covers Flight/Aircraft/Airport/Customer management, including the access-control and
stranded-booking guards described below.

## Functional requirements implemented

| FR | Requirement | Where |
|----|-------------|-------|
| 3.1 | Flight search and viewing | `FlightSearchPanel`, live/debounced search by airport code or city |
| 3.2 | Booking management | Seat selection from a generated seat map → fare review → booking → payment if needed; modify and cancel an existing reservation |
| 3.3 | Customer management | Self-service sign-up from the login screen (`SignUpDialog`, `AuthController.registerCustomer`), self-service profile (`CustomerProfilePanel`) and Agent-side customer management (`CustomerManagementView`), including walk-in (no-login) customers |
| 3.4 | Flight management | Admin dashboard: Flights, Aircraft, Airports and Routes (add/update/cancel/remove), plus a read-only Schedules view shared with Agent. A flight can only be scheduled on an existing route. |
| 3.5 | Payment processing | Simulated card gateway, Luhn-validated card details, a 15-minute seat hold, a 3-declined-card lockout, a full per-attempt payment audit trail |
| 3.6 | Database connectivity | SQLite via `sqlite-jdbc`, schema in `src/main/resources/schema.sql` |
| 3.7 | Monthly promotion | One active promotion chosen genuinely at random per calendar month, shown once to a signed-in Customer and as a standing banner on the search screen |

## Demoing payment and promotions

Payment is simulated — no real card network is contacted.

| Card number            | Result |
|-------------------------|--------|
| `4111 1111 1111 1111`  | Approved |
| `4000 0000 0000 0002`  | Declined (every time — 3 declines on the same booking expires its seat hold) |

Any future expiry date and any 3–4 digit CVV are accepted.

Three promotions are seeded (`WINTER25` 25% off, `LOYAL10` 10% off, `FREEFLIGHT` 100% off), but
**only one of them is "this month's" promotion** at any time, chosen at random the first time
the app asks — a code only resolves if it matches that selection, so which code actually works
varies run to run. The one in effect is shown once at login (Customer role only) and as a banner
on the Search Flights screen; booking with it at 100% off skips payment entirely and confirms
immediately.

## Architecture

Three layers, with dependencies only ever pointing downward (presentation → control →
domain/state → data; domain and state depend on nothing above them):

- `frs.presentation` — Swing boundary classes, one subpackage per role (`customer`, `agent`,
  `admin`, `auth`) plus `common` (shared header, the `DashboardView` base every role's dashboard
  extends, a generic `ObjectTableModel` for the management screens' tables)
- `frs.business.control` — one controller per major use case (`BookingController`,
  `PaymentController`, `PromotionController`, `FlightManagementController`, etc.)
- `frs.business.domain` / `frs.business.state` — entities and value objects, plus the State
  machines driving `Reservation` (`PENDING_PAYMENT`/`CONFIRMED`/`CANCELLED`/`EXPIRED`) and
  `Payment` (`PAID`/`FAILED`/`PARTIALLY_REFUNDED`/`REFUNDED`)
- `frs.data.dao` / `frs.data.db` — SQLite access; see `src/main/resources/schema.sql` for the
  schema

Three design patterns carry the booking/payment/promotion design: **State** (above), **Strategy**
(`PricingStrategy` — `StandardPricing` vs. the promo-aware decorator below), and **Decorator**
(`PromotionalPricing` wraps another `PricingStrategy` to layer a promotion's discount onto the
base fare, so booking and quoting can never compute a price two different ways).

A seat is never stored: `Aircraft.getSeats()` generates the full seat map on demand from the
aircraft's layout (rows, seats per row, how many rows are First/Business), and "which seats are
taken" is a live query against active reservations rather than a cached counter.

## Scope notes

A few deliberate simplifications, worth knowing about before reading too much into their absence:

- Money is kept as `double` dollars throughout (not integer cents) to match the rest of the
  codebase's conventions.
- Role-based access control is enforced in the Admin-only controllers (`FlightManagementController`,
  `AircraftController`, `AirportController`); the booking/payment controllers, shared by Customer
  self-service and Agent-assisted booking, are not role-gated by reservation ownership — that
  would need a separate authorization pass beyond this project's scope.
- A route is an airport pair (`Route`, managed on the Admin Routes tab). Flights still store their own
  origin and destination, and `FlightManagementController` checks the pair is a defined route. A database
  created before routes existed gets a route for every pair its flights already use on its next launch.
