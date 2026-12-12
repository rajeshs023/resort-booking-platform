ALTER TABLE bookings ADD COLUMN user_email VARCHAR(255);

-- A room is now held from the moment a booking is created (PENDING_PAYMENT) until it is cancelled.
ALTER TABLE bookings DROP CONSTRAINT no_overlapping_bookings;

ALTER TABLE bookings ADD CONSTRAINT no_overlapping_bookings EXCLUDE USING gist (
    room_id WITH =,
    daterange(check_in, check_out) WITH &&
) WHERE (status IN ('PENDING_PAYMENT', 'CONFIRMED'));
