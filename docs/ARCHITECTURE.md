# Architecture

```mermaid
flowchart LR
  Web["Angular web app (nginx)"] --> GW["API gateway :8080\nJWT check, role rules"]
  GW --> Auth["auth-service :8081"]
  GW --> Inv["inventory-service :8082"]
  GW --> Book["booking-service :8083"]
  GW --> Pay["payment-service :8084"]
  Auth --> AuthDB[(authdb)]
  Inv --> InvDB[(inventorydb)]
  Book --> BookDB[(bookingdb)]
  Pay --> PayDB[(paymentdb)]
  Book <-->|resort.events| MQ{{RabbitMQ}}
  Pay <-->|resort.events| MQ
  Auth -->|sign-in codes| MQ
  MQ --> Notif["notification-service :8085"] --> Mail["SMTP (Mailpit in dev)"]
  GW -.-> Eureka["Eureka :8761"]
```

## Services

| Service | Responsibility |
|---|---|
| `discovery-server` | Eureka service registry |
| `api-gateway` | Single entry point. Validates the JWT, enforces roles, strips client-supplied identity headers and forwards `X-User-Id`, `X-User-Email` and `X-User-Roles` |
| `auth-service` | Registration, login, BCrypt hashing, JWT issuing, roles (GUEST, STAFF, ADMIN), optional email-code two-factor login |
| `inventory-service` | Rooms (create, edit, hide and restore), search by type, capacity and price, photos and amenities |
| `booking-service` | Reservations, cancellation, per-booking history, room availability for a date range, the 15-minute payment hold |
| `payment-service` | Simulated card gateway, one successful payment per booking, payment events |
| `notification-service` | Turns booking, payment and sign-in events into emails |

## Key decisions

- **Database per service**, schema managed by Flyway (`ddl-auto: validate`).
- **JWT checked once, at the gateway.** Only the gateway is exposed by `docker-compose.yml`.
- **No double bookings.** A PostgreSQL exclusion constraint (`btree_gist` with `daterange(check_in, check_out) WITH &&` per room, for pending and confirmed bookings) makes overlapping stays impossible even when two requests race. Stays are half-open, so same-day turnover is allowed.
- **Optimistic locking** (`@Version`) stops two simultaneous changes to one booking.
- **Booking and payment saga (choreography).** A booking starts as `PENDING_PAYMENT`. The payment service re-reads the booking so the amount always comes from the server, then publishes `payment.succeeded` or `payment.failed`. The booking service confirms or leaves it. A scheduled job cancels unpaid bookings after 15 minutes.
- **Events go out after commit** (`AFTER_COMMIT`) and consumers are idempotent (at-least-once delivery).
- **One successful payment per booking**, enforced by a partial unique index, so a double click cannot charge twice.
- **Two-factor sign-in (opt in).** Codes come from `SecureRandom`, only a BCrypt hash is stored, they expire after 5 minutes, work once, and lock after 5 wrong tries. Every failure returns the same 401.

## Frontend

Angular 18, standalone components and signals, lazy-loaded routes, reactive forms, functional guards and interceptor.
Fonts: Instrument Serif and Manrope (bundled, no external requests). The room pages fall back to generated artwork
when a room has no photos.

## Not done yet

Refunds, a real payment provider, a transactional outbox with a dead-letter queue, per-IP sign-in rate limiting, and
automated integration tests against real containers.
