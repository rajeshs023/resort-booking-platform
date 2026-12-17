# Resort \& Hotel Booking Platform

Microservices-based booking platform built with Java 17, Spring Boot 3, Spring Cloud, PostgreSQL and Docker.

> \\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\*\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\*Status: Phase 1 (foundation).\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\*\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\* Booking, payment, notification and the Angular UI come in later phases.

## Architecture (Phase 1)

```
Client ──► API Gateway (8080) ──► auth-service (8081)       ──► authdb
              │  JWT validation   └► inventory-service (8082) ──► inventorydb
              └─ Eureka discovery-server (8761)
```

|Service|Responsibility|
|-|-|
|`discovery-server`|Eureka service registry|
|`api-gateway`|Single entry point; validates JWTs, enforces ADMIN on room writes, forwards `X-User-Id` / `X-User-Roles`|
|`auth-service`|Register, login, BCrypt password hashing, JWT issuing, roles (GUEST, STAFF, ADMIN)|
|`inventory-service`|Rooms CRUD (soft delete) and search by type, capacity and price|

Design decisions

* Database per service, PostgreSQL schema managed with Flyway (`ddl-auto: validate`).
* JWT is validated once at the gateway. Downstream services trust the gateway headers, so **only the gateway is exposed** in `docker-compose.yml`.
* Client-supplied `X-User-\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\*` headers are stripped at the gateway to prevent spoofing.
* Public self-registration always creates a `GUEST`. A dev admin is seeded on startup (disable with `SEED\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\_ADMIN\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\_ENABLED=false`).

## Prerequisites

* JDK 17+, Maven 3.9+, Docker with Compose

## Run unit tests

```bash
mvn test
```

## Run everything with Docker

```bash
cp .env.example .env        # then set a real JWT\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\_SECRET (32+ chars)
docker compose up --build
```

Eureka dashboard: http://localhost:8761  |  Gateway: http://localhost:8080

## Try it

```bash
# register a guest
curl -X POST localhost:8080/api/auth/register -H 'Content-Type: application/json' \\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\
  -d '{"email":"guest@example.com","password":"Password123","fullName":"Guest One"}'

# login as the seeded admin and capture the token
TOKEN=$(curl -s -X POST localhost:8080/api/auth/login -H 'Content-Type: application/json' \\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\
  -d '{"email":"admin@resort.local","password":"Admin@12345"}' | python3 -c 'import sys,json;print(json.load(sys.stdin)\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\["accessToken"])')

# browse rooms (public)
curl 'localhost:8080/api/rooms?type=DELUXE\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\&minCapacity=2\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\&maxPrice=7000'

# create a room (admin only)
curl -X POST localhost:8080/api/rooms -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\\
  -d '{"roomNumber":"401","type":"SUITE","description":"Sky suite","capacity":4,"pricePerNight":12000}'

# same call without a token -> 401, with a guest token -> 403
```

## Run services locally without Docker

Start Postgres (`docker compose up postgres`), then in separate terminals:

```bash
mvn -pl discovery-server spring-boot:run
mvn -pl auth-service spring-boot:run
mvn -pl inventory-service spring-boot:run
mvn -pl api-gateway spring-boot:run
```

Swagger UI: http://localhost:8081/swagger-ui.html (auth) and http://localhost:8082/swagger-ui.html (inventory).

## Roadmap

1. Phase 2: booking-service (reservations, date-range availability, optimistic locking to prevent double-booking, booking event timeline)
2. Phase 3: payment-service (test mode) and notification-service (events via RabbitMQ or Kafka)
3. Phase 4: OTP/MFA login, Angular guest booking flow and admin dashboard
4. Phase 5: integration tests (Testcontainers), GitHub Actions CI, architecture diagram and screenshots









docker compose up -d --build api-gateway inventory-service booking-service notification-service







docker compose up -d postgres rabbitmq mailpit discovery-server auth-service inventory-service booking-service payment-service notification-service api-gateway









localhost:5432

