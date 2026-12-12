-- btree_gist lets a GiST exclusion constraint combine equality (room) with range overlap (dates).
CREATE EXTENSION IF NOT EXISTS btree_gist;

CREATE TABLE bookings (
    id          UUID          PRIMARY KEY,
    user_id     UUID          NOT NULL,
    room_id     UUID          NOT NULL,
    check_in    DATE          NOT NULL,
    check_out   DATE          NOT NULL,
    guests      INTEGER       NOT NULL CHECK (guests >= 1),
    total_price NUMERIC(12,2) NOT NULL CHECK (total_price >= 0),
    status      VARCHAR(20)   NOT NULL,
    version     BIGINT        NOT NULL DEFAULT 0,
    created_at  TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT chk_dates CHECK (check_out > check_in),
    -- A room cannot have two CONFIRMED bookings whose [check_in, check_out) ranges overlap.
    -- Same-day turnover (one guest leaves the day another arrives) is allowed.
    CONSTRAINT no_overlapping_bookings EXCLUDE USING gist (
        room_id WITH =,
        daterange(check_in, check_out) WITH &&
    ) WHERE (status = 'CONFIRMED')
);

CREATE INDEX idx_bookings_user ON bookings (user_id, check_in DESC);

CREATE TABLE booking_events (
    id         UUID         PRIMARY KEY,
    booking_id UUID         NOT NULL REFERENCES bookings (id),
    event_type VARCHAR(40)  NOT NULL,
    details    VARCHAR(500),
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX idx_booking_events_booking ON booking_events (booking_id, created_at);
