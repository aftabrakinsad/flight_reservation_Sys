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
seeded with a handful of demo accounts, flights, aircraft and promotions. If the application reports an incompatible database schema, close the app and
back up the database directory. To start with fresh demo data, rename that directory and
relaunch. Keep the backup if you need the old records.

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

JUnit 5 tests (`src/test/java/frs/test/`) run against an isolated temp database created on
the fly — never the real one above. `BookingFlowTest` covers seat selection, pricing/promo
codes, payment (approve/decline/lockout), the $0 auto-confirm path, hold expiry during use and
at startup, modify (fare charge and refund) and cancellation refund tiers. `AdminManagementTest`
covers Flight/Aircraft/Airport/Customer management, including the access-control and
stranded-booking guards described below.

### Demo data and booking rules

- A fresh database includes matching simulated payments for the sample tickets on SB150.
  Existing databases keep their original payment history. For a clean demo, close the app,
  use a separate demo folder, for example
  `java "-Duser.home=./skybook-demo" -jar flight-reservation-system.jar`.
  If a confirmed ticket and its payment balance disagree, changes and cancellations
  stop for review. The app never creates a historical payment to fill a gap.
- Every airport uses the computer clock shown in the dashboard header. Keep the same
  time zone when reopening a database. Stored times have no offset. Refund cutoffs use
  24 clock hours, so daylight saving changes can affect elapsed time. For a consistent
  demonstration, use a fresh profile and launch every session with the same JVM zone
  (for example, add `-Duser.timezone=UTC` before `-jar`).
- Only future scheduled flights can be edited or
  cancelled. Once a flight has booking history, create a new flight to change the route.
  A scheduled service is unique by carrier, flight number, route and departure second.
  Aircraft entries describe reusable seating layouts. Visible schedules refresh at departure.
- Base prices range from $0.01 to $999,999.99 with at most two decimal places. Tax rounds
  to the nearest cent, with half cents rounded up. A valid full discount can still cover the fare.
- Search shows sold-out flights for reference. Refresh the results to see newly released seats.
  Overdue holds expire when the app reads availability or reservations and at startup.
- To modify a ticket, select a different flight or seat and review the fare difference.
  A seat change on the same flight in the same cabin preserves the paid fare.
  Changing flight or cabin uses the current fare and original promotion.
  A change in the quoted difference requires another review before checkout.
  Passenger cancellations receive the full remaining payment at least 24 hours before
  departure and half inside 24 hours. Half cents round up. Airline cancellations refund in full.

## Functional requirements implemented

| FR | Requirement | Where |
|----|-------------|-------|
| 3.1 | Flight search and viewing | `FlightSearchPanel`, live/debounced search by airport code or city |
| 3.2 | Booking management | Seat selection from a generated seat map → fare review → booking → payment if needed; modify and cancel an existing reservation |
| 3.3 | Customer management | Self-service profile (`CustomerProfilePanel`) and Agent-side customer management (`CustomerManagementView`), including walk-in (no-login) customers |
| 3.4 | Flight management | Admin dashboard: Flights, Aircraft, Airports (add/update/cancel/remove), plus a read-only Schedules view shared with Agent |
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

At first launch each month the app selects and stores one random active offer.
An open session also checks for a new month every 30 seconds and updates the banner.
The first customer session gets one popup per database per month. If the month changes
during checkout, the popup waits until the main window is active. Agents and admins
do not consume the notice. Only the selected code works.

The review total updates as you type or clear the code. The three demo offers are
`WINTER25` (25% off), `LOYAL10` (10% off) and `FREEFLIGHT` (100% off). A zero total
confirms the reservation without collecting payment.

When a change costs more, the app saves the simulated payment and seat change in
one SQLite transaction. A declined attempt stays in the payment history and leaves
the booking unchanged. A failed seat update rolls back the simulated charge.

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

- Stored amounts use dollar values. Tax calculations use decimal rounding.
- Booking and payment controllers restrict customers to their own reservations. Agents
  can assist other customers. Administrators retain access for flight management and refunds.
- There is no `routes` entity distinct from a flight's origin/destination airports.


### Database boundaries

Controllers use DAO interfaces and share the transaction helper for related writes.
The helper and SQLite DAOs use one desktop connection. A database port must also
review connection setup, schema, seeding and transaction behavior. A server deployment
would need separate connections per unit of work. Existing databases retain any
legacy settings table. New databases omit it.
