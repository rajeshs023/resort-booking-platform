CREATE TABLE payments (
    id             UUID PRIMARY KEY,
    booking_id     UUID           NOT NULL,
    user_id        UUID           NOT NULL,
    amount         NUMERIC(12, 2) NOT NULL,
    status         VARCHAR(20)    NOT NULL,
    card_last4     VARCHAR(4)     NOT NULL,
    failure_reason VARCHAR(255),
    created_at     TIMESTAMPTZ    NOT NULL
);

CREATE INDEX idx_payments_booking ON payments (booking_id);
CREATE INDEX idx_payments_user ON payments (user_id);

-- A booking can be paid only once, however many times the request is retried.
CREATE UNIQUE INDEX uq_payments_one_success_per_booking
    ON payments (booking_id) WHERE status = 'SUCCEEDED';
