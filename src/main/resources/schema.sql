PRAGMA foreign_keys = ON;

CREATE TABLE IF NOT EXISTS users (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    username TEXT NOT NULL UNIQUE,
    password_hash TEXT NOT NULL,
    salt TEXT NOT NULL,
    role TEXT NOT NULL CHECK (role IN ('CUSTOMER', 'AGENT', 'ADMIN')),
    full_name TEXT NOT NULL,
    email TEXT,
    created_at TEXT NOT NULL DEFAULT (datetime('now'))
);

CREATE TABLE IF NOT EXISTS customers (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id INTEGER UNIQUE REFERENCES users(id),
    full_name TEXT NOT NULL,
    email TEXT,
    phone TEXT,
    address TEXT,
    date_of_birth TEXT,
    loyalty_points INTEGER NOT NULL DEFAULT 0
);

-- Seats are not stored individually: they are generated on demand from this
-- layout (see frs.business.domain.Aircraft.getSeats()). Capacity = rows * seats_per_row.
CREATE TABLE IF NOT EXISTS aircraft (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    model TEXT NOT NULL,
    rows INTEGER NOT NULL,
    seats_per_row INTEGER NOT NULL CHECK (seats_per_row BETWEEN 1 AND 8),
    first_rows INTEGER NOT NULL DEFAULT 0,
    business_rows INTEGER NOT NULL DEFAULT 0
);

CREATE TABLE IF NOT EXISTS airports (
    code TEXT PRIMARY KEY, -- 3-letter IATA code, e.g. 'YYC'
    city TEXT NOT NULL
);

-- Routes the airline operates. A flight may only be scheduled on one of these
-- (enforced in FlightManagementController), see frs.business.domain.Route.
CREATE TABLE IF NOT EXISTS routes (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    origin TEXT NOT NULL REFERENCES airports(code),
    destination TEXT NOT NULL REFERENCES airports(code),
    UNIQUE (origin, destination),
    CHECK (origin <> destination)
);

CREATE TABLE IF NOT EXISTS flights (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    flight_number TEXT NOT NULL,
    airline TEXT NOT NULL,
    origin TEXT NOT NULL REFERENCES airports(code),
    destination TEXT NOT NULL REFERENCES airports(code),
    departure_datetime TEXT NOT NULL,
    arrival_datetime TEXT NOT NULL,
    aircraft_id INTEGER NOT NULL REFERENCES aircraft(id),
    price REAL NOT NULL,
    status TEXT NOT NULL CHECK (status IN ('SCHEDULED', 'CANCELLED', 'DEPARTED')) DEFAULT 'SCHEDULED'
);

-- One reservation = one seat on one flight. seat_label/seat_class are a
-- snapshot of the seat chosen at booking time (the seat map itself is
-- generated from the flight's aircraft, not stored).
CREATE TABLE IF NOT EXISTS reservations (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    confirmation_code TEXT NOT NULL UNIQUE,
    customer_id INTEGER NOT NULL REFERENCES customers(id),
    flight_id INTEGER NOT NULL REFERENCES flights(id),
    seat_label TEXT NOT NULL,
    seat_class TEXT NOT NULL CHECK (seat_class IN ('FIRST', 'BUSINESS', 'ECONOMY')),
    promotion_id INTEGER REFERENCES promotions(id),
    total_price REAL NOT NULL,
    status TEXT NOT NULL CHECK (status IN ('PENDING_PAYMENT', 'CONFIRMED', 'CANCELLED', 'EXPIRED')) DEFAULT 'PENDING_PAYMENT',
    hold_deadline TEXT,
    booking_date TEXT NOT NULL DEFAULT (datetime('now')),
    created_by_user_id INTEGER REFERENCES users(id)
);

-- Backstop against double-booking the same seat under concurrency. The
-- application re-checks availability first, but this index is what actually
-- prevents the race if two bookings land at nearly the same time.
CREATE UNIQUE INDEX IF NOT EXISTS idx_reservations_active_seat
    ON reservations(flight_id, seat_label)
    WHERE status IN ('PENDING_PAYMENT', 'CONFIRMED');

-- One row per payment *attempt* (approved or declined), not one per
-- reservation, so every attempt is kept as an audit trail.
CREATE TABLE IF NOT EXISTS payments (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    reservation_id INTEGER NOT NULL REFERENCES reservations(id),
    amount REAL NOT NULL,
    method TEXT NOT NULL CHECK (method IN ('CREDIT_CARD', 'DEBIT_CARD', 'PAYPAL_SIM')),
    card_last4 TEXT,
    status TEXT NOT NULL CHECK (status IN ('PAID', 'FAILED', 'REFUNDED', 'PARTIALLY_REFUNDED')),
    failure_reason TEXT,
    transaction_ref TEXT,
    refunded_amount REAL NOT NULL DEFAULT 0,
    transaction_date TEXT NOT NULL DEFAULT (datetime('now'))
);

CREATE INDEX IF NOT EXISTS idx_payments_reservation ON payments(reservation_id);

CREATE TABLE IF NOT EXISTS promotions (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    title TEXT NOT NULL,
    description TEXT NOT NULL,
    code TEXT NOT NULL UNIQUE,
    discount_percent INTEGER NOT NULL,
    active INTEGER NOT NULL DEFAULT 1
);

-- Exactly one active promotion is chosen at random per calendar month, then
-- fixed for the rest of that month. shown_at is set the first time the
-- startup notice has displayed it, so it only pops up once per month.
CREATE TABLE IF NOT EXISTS monthly_promotions (
    year_month TEXT PRIMARY KEY, -- 'YYYY-MM'
    promotion_id INTEGER NOT NULL REFERENCES promotions(id),
    selected_at TEXT NOT NULL DEFAULT (datetime('now')),
    shown_at TEXT
);

CREATE TABLE IF NOT EXISTS app_settings (
    key TEXT PRIMARY KEY,
    value TEXT
);
