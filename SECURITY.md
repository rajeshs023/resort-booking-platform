# Security

## Reporting a problem

Please report security issues privately through GitHub's "Report a vulnerability" option on the
Security tab of this repository, not in a public issue.

## Before you deploy this for real

The project runs out of the box with development settings so it is easy to try. Change these first:

| Setting | Development default | What to do |
|---|---|---|
| `JWT_SECRET` | A placeholder string | Set a long random value (at least 32 characters, shorter keys are rejected by the token library) from a secrets manager. |
| `SEED_ADMIN_PASSWORD` | `Admin@12345` (shown on the sign-in page in demo mode) | Change it, or set `SEED_ADMIN_ENABLED=false`. |
| `DEMO_MODE` in `frontend/src/app/core/brand.ts` | `true` | Set to `false`. This hides the demo guide and the admin login details. |
| `PAYMENT_SANDBOX` in the same file | `true` | Payments are simulated. Connect a real payment provider, then set to `false`. |
| `DEV_MAILBOX_URL` in the same file | Mailpit on localhost | Set to `null` and configure a real SMTP provider for the notification service. |
| Database and broker passwords | `resort` | Use unique credentials, and keep databases and RabbitMQ off the public internet. |
| HTTPS | Not configured | Terminate TLS in front of the web app and the gateway. |

## Known gaps

- No per-IP rate limit on sign-in yet.
- Events are published after the database commit, not in the same transaction (a transactional outbox is the fix), and failed messages have no dead-letter queue.
- Payments are simulated and cancellations do not refund.

## Photo uploads

Only administrators can upload room photos (the gateway guards `POST /api/rooms/admin/images`). The service accepts JPG, PNG and WebP up to 5 MB, decides the type from the file's first bytes rather than its name, and stores each file under a random name. Reading a photo is public, like the rest of the room pages. Photos removed from a room stay on disk; clear the `roomuploads` volume if you need to reclaim space. For production, consider object storage and an image-scanning step.
