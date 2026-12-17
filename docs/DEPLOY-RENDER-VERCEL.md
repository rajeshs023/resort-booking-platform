# Deploying Rysen Stays: Render (backend) + Vercel (Angular)

```
Browser ──► Vercel (Angular)
              │  /api/*  (rewrite, or direct call with CORS)
              ▼
        Render: api-gateway ──HTTPS──► auth-service
                     │        ──HTTPS──► inventory-service
                     │        ──HTTPS──► booking-service ──HTTPS──► inventory-service
                     └────────HTTPS──► payment-service ──HTTPS──► booking-service
        auth / booking / payment / notification ◄──events──► CloudAMQP (RabbitMQ)
        auth / inventory / booking / payment ──► Neon Postgres (schemas auth, inventory, booking, payment)
        notification-service ──► SMTP provider
```

`discovery-server` (Eureka) is **not deployed** on Render. The services find each other through plain URLs set in
environment variables. `docker-compose` keeps using Eureka, because those variables are empty there.

## 0. Before you start

1. **Rotate the Neon password.** `server.env.example` and `.env.example` held real Neon connection strings. They are
   replaced with placeholders in this version, but the old values are still in git history.
2. Use Neon's **direct** host in `DATABASE_URL` (no `-pooler` in the host name). Flyway and the JDBC driver do not
   like PgBouncer.
3. Push these changes to the GitHub repo that Render builds from.

## 1. RabbitMQ (CloudAMQP, free "Little Lemur" plan)

Create an instance at cloudamqp.com and copy its **AMQP URL**, which looks like
`amqps://user:password@host.rmq.cloudamqp.com/vhost`. You will paste it into four services as
`SPRING_RABBITMQ_ADDRESSES`.

## 2. Render services

Create one **Web Service** per row (New > Web Service > same GitHub repo > Language **Docker**, root directory
empty, Dockerfile `./Dockerfile`). `inventory-service` already exists: only add the missing variables.
**Create them in this order**, because each URL is needed by the next one.

| # | Service | `MODULE` |
|---|---|---|
| 1 | inventory-service (exists) | `inventory-service` |
| 2 | auth-service | `auth-service` |
| 3 | booking-service | `booking-service` |
| 4 | payment-service | `payment-service` |
| 5 | notification-service | `notification-service` |
| 6 | api-gateway | `api-gateway` |

After each service is created, copy its URL (top of its page, `https://<name>.onrender.com`). Render may add a
random suffix to the name, so copy the real URL.

### Variables on every Java service (1 to 6)

| Key | Value |
|---|---|
| `MODULE` | from the table above |
| `EUREKA_CLIENT_ENABLED` | `false` |
| `JAVA_TOOL_OPTIONS` | `-Xmx256m -XX:+UseSerialGC -XX:TieredStopAtLevel=1` |

### Per service

| Service | Extra variables |
|---|---|
| inventory-service | `DATABASE_URL` (already set) |
| auth-service | `DATABASE_URL`, `SPRING_RABBITMQ_ADDRESSES`, `JWT_SECRET`, `SEED_ADMIN_EMAIL`, `SEED_ADMIN_PASSWORD`, `SEED_ADMIN_ENABLED=true` |
| booking-service | `DATABASE_URL`, `SPRING_RABBITMQ_ADDRESSES`, `INVENTORY_SERVICE_URL` = URL of #1 |
| payment-service | `DATABASE_URL`, `SPRING_RABBITMQ_ADDRESSES`, `BOOKING_SERVICE_URL` = URL of #3 |
| notification-service | `SPRING_RABBITMQ_ADDRESSES`, `MAIL_HOST`, `MAIL_PORT=2525`, `MAIL_FROM`, `SPRING_MAIL_USERNAME`, `SPRING_MAIL_PASSWORD`, `SPRING_MAIL_PROPERTIES_MAIL_SMTP_AUTH=true`, `SPRING_MAIL_PROPERTIES_MAIL_SMTP_STARTTLS_ENABLE=true`, `MANAGEMENT_HEALTH_MAIL_ENABLED=false` |
| api-gateway | `JWT_SECRET` (**same value as auth-service**), `AUTH_SERVICE_URL`, `INVENTORY_SERVICE_URL`, `BOOKING_SERVICE_URL`, `PAYMENT_SERVICE_URL`, `CORS_ALLOWED_ORIGINS` = your Vercel URL, e.g. `https://rysen-stays.vercel.app` |

Also add `SPRING_DATASOURCE_HIKARI_MAXIMUM_POOL_SIZE=3` on the four database services, so five services do not
use up Neon's connection limit.

Generate the secret once with `openssl rand -hex 32`.

**Health Check Path** (Settings): `/actuator/health` on api-gateway, `/actuator/info` on the others.

Notes:

- Render's free plan blocks outbound SMTP ports 25, 465 and 587, so use a provider that accepts port **2525**
  (Brevo, SendGrid, Mailgun and Mailtrap do). Gmail does not.
- `CORS_ALLOWED_ORIGINS` takes a comma separated list. You can leave it empty if you use the Vercel rewrite in
  section 3 (option A), but it does no harm.
- Changing a variable restarts that service. You do not need to rebuild.

### Check the backend

Replace `GW` with the gateway URL. The first call after idle can take 1 to 3 minutes on the free plan.

```bash
curl https://GW/actuator/health                    # {"status":"UP"}
curl https://GW/api/rooms                          # list of seeded rooms, proves gateway -> inventory
curl -X POST https://GW/api/auth/login -H 'Content-Type: application/json' \
  -d '{"email":"YOUR_ADMIN_EMAIL","password":"YOUR_ADMIN_PASSWORD"}'   # proves gateway -> auth -> database
```

If `/api/rooms` returns 502/503, the gateway cannot reach inventory: check `INVENTORY_SERVICE_URL` has no typo
and starts with `https://`.

## 3. Vercel (Angular)

Your Angular project is not part of the zip, so nothing was changed in it. Pick one option.

**Option A, no Angular code change (recommended).** If the Angular code calls relative addresses such as
`/api/rooms` (as it does behind nginx locally), copy `deploy/vercel/vercel.json` to the Angular project root (next
to `angular.json`) and replace `YOUR-GATEWAY.onrender.com` with your gateway host. Vercel then forwards `/api/*`
to the gateway and the browser sees one origin, so there is no CORS.

**Option B, call the gateway directly.** If the code reads an API URL from an environment file, set it to
`https://<gateway>.onrender.com/api` in the production environment file, and keep only the single-page-app fallback
rewrite in `vercel.json`:

```json
{ "rewrites": [{ "source": "/(.*)", "destination": "/index.html" }] }
```

The gateway now sends CORS headers for the origins in `CORS_ALLOWED_ORIGINS`. Use the exact production URL, and
add Vercel preview URLs there only if you need them.

Vercel project settings:

- Framework preset: **Angular**. If the Angular code is in a `frontend/` folder of the repo, set **Root Directory** to `frontend`.
- Build command `npm run build`. Output directory is detected automatically (`dist/<project>/browser`).

Redeploy, open the Vercel URL, and test: browse stays, register, log in, reserve, pay with `4242 4242 4242 4242`,
and confirm the booking becomes **Confirmed**.

## 4. Things to know

- **Public service URLs.** The services trust the `X-User-Id` / `X-User-Roles` headers the gateway adds. On Render's
  public URLs anyone who knows, for example, the inventory or booking URL can call it directly and skip the
  gateway's login and admin checks. For a demo this may be acceptable. Before real use, either make the five
  backend services Render **Private Services** (paid; use their internal `host:port` as the `*_SERVICE_URL`
  values with `http://`), or add a shared-secret header check between gateway and services.
- **Free plan behaviour.** Free services sleep after 15 minutes idle and take about a minute to wake. All free
  services share 750 instance hours a month, so six services running all month will exhaust it. Messages wait in
  RabbitMQ until a sleeping service wakes, so a payment confirmation or an email can arrive late. For steady
  use, put the six services on a paid instance type.
- **Room photos.** Photos uploaded in the admin screen are stored on the service's disk, which Render wipes on
  every deploy or restart (free plan). Use photo web addresses instead, or add a persistent disk (paid) or an
  image host.
- **Change the seeded admin password** (`SEED_ADMIN_PASSWORD`) before sharing the site.
