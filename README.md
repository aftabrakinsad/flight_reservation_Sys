# Flight Reservation System

ENSF 614 term project — a standalone, single-user, role-based Flight Reservation System built with Java (Swing) and SQLite.

## Build & run

```
mvn clean package
java -jar target/flight-reservation-system.jar
```

The SQLite database is created automatically on first run at `~/.flight-reservation-system/flightres.db`, along with a few demo accounts:

| Role      | Username | Password |
|-----------|----------|----------|
| Admin     | admin    | admin123 |
| Agent     | agent1   | agent123 |
| Agent     | agent2   | agent123 |
| Customer  | cust1    | cust123  |
| Customer  | cust2    | cust123  |
| Customer  | cust3    | cust123  |

## Architecture

Three-layer design:

- `frs.presentation` — Swing GUI (boundary classes)
- `frs.business.control` — control classes, one per major use case
- `frs.business.domain` / `frs.business.state` — entity classes and the state machines driving Reservation/Payment lifecycles
- `frs.data.dao` / `frs.data.db` — data access layer backed by SQLite

See `src/main/resources/schema.sql` for the database schema.
