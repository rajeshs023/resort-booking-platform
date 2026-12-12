<p align="center">
  <img src="frontend/public/favicon.svg" alt="Rysen Stays" width="72" />
</p>

<h1 align="center">Rysen Stays</h1>

<p align="center">
  Book rooms, suites and private villas by the sea.<br/>
  A booking platform with a guest website, an admin area and a Spring Boot microservice backend.
</p>

![Home page](docs/screenshots/home.jpg)

## What it does

**For guests**
- Search and filter stays, with live availability for your dates and a price total before you commit
- Photo grid and full-screen photo viewer on every stay
- Reserve a room, held for 15 minutes while you pay by card
- Booking confirmation by email, add to calendar, trip history, cancellation
- Saved stays, optional email-code two-factor sign-in

**For admins**
- Overview of bookings, revenue, tonight's occupancy and the next arrivals
- Search, filter and cancel any booking, with its full history
- Add and edit rooms, photos, amenities and prices, hide a room and put it back on sale

**Under the hood**
- Database-level protection against double booking (PostgreSQL exclusion constraint)
- Booking and payment flow as an event-driven saga over RabbitMQ
- JWT checked at one gateway, role rules enforced there, database per service

| | |
|---|---|
| ![Stay page](docs/screenshots/stay-detail.jpg) | ![Photo viewer](docs/screenshots/photo-viewer.jpg) |
| ![Sign in](docs/screenshots/sign-in-admin.jpg) | ![Admin overview](docs/screenshots/admin-overview.jpg) |

*Screenshots use sample data.*

## Run it

You need Docker with Compose. Nothing else.

```bash
git clone https://github.com/rajeshs023/resort-booking-platform.git
cd resort-booking-platform
cp .env.example .env          # on Windows PowerShell: Copy-Item .env.example .env
docker compose up --build
```

The first build takes several minutes. When it settles, open **http://localhost:4200**.

| What | Address |
|---|---|
| Website | http://localhost:4200 |
| Test emails (sign-in codes, confirmations) | http://localhost:8025 |
| Service registry | http://localhost:8761 |
| API gateway | http://localhost:8080 |

### Sign in and try it

| Role | Login |
|---|---|
| **Admin** | `admin@resort.local` / `Admin@12345` (use the **Admin** tab on the sign-in page) |
| **Guest** | Create your own at `/register`. There is no shared guest login. |

Pay with the test card `4242 4242 4242 4242` (any future date, any 3 digits). No real money moves.
Step-by-step tours for both roles are in the **[user and admin guide](docs/GUIDE.md)**.

## Develop

**Backend** (Java 17, Maven 3.9). Start the infrastructure, then run the services from your IDE or Maven:

```bash
docker compose up -d postgres rabbitmq mailpit
mvn test
```

Run `discovery-server` first, then `auth-service`, `inventory-service`, `booking-service`, `payment-service`,
`notification-service` and finally `api-gateway`. Each service has defaults that point at the containers above.

**Frontend** (Node 18.19+):

```bash
cd frontend
npm install
npm start                      # http://localhost:4200, proxies /api to the gateway on :8080
```

Switches that change how the app behaves live in `frontend/src/app/core/brand.ts`: `DEMO_MODE` (the demo guide on
the sign-in page), `PAYMENT_SANDBOX` and `DEV_MAILBOX_URL`.

## Project layout

```
api-gateway/           entry point, JWT validation, role rules
auth-service/          accounts, sign-in, two-factor codes
inventory-service/     rooms, photos, amenities, search
booking-service/       reservations, payment hold, history
payment-service/       simulated card gateway
notification-service/  emails from events
discovery-server/      Eureka
frontend/              Angular web app and its nginx image
docs/                  guide, architecture, screenshots
```

More detail: **[architecture](docs/ARCHITECTURE.md)**.

## Before using it for real

This is a complete working product with development settings. Payments are simulated, cancellations do not refund,
and the seeded administrator password is public. **[SECURITY.md](SECURITY.md)** lists what to change before you deploy.

## Photography

The room, hero and sign-in photographs in `frontend/public/images` are AI-generated for this project. Replace them with
your own property photos through **Admin > Rooms**: upload up to 5 photos per room (browse or drag and drop). Uploads are stored in a Docker volume (`roomuploads`), or in `uploads/rooms` when you run the service from IntelliJ.

## License

[MIT](LICENSE)
