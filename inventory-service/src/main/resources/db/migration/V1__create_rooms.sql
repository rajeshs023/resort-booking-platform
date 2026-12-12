CREATE TABLE rooms (
    id              UUID          PRIMARY KEY,
    room_number     VARCHAR(20)   NOT NULL UNIQUE,
    type            VARCHAR(20)   NOT NULL,
    description     VARCHAR(500),
    capacity        INTEGER       NOT NULL CHECK (capacity >= 1),
    price_per_night NUMERIC(10,2) NOT NULL CHECK (price_per_night > 0),
    active          BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at      TIMESTAMPTZ   NOT NULL DEFAULT now()
);

CREATE INDEX idx_rooms_active_type ON rooms (active, type);
