# Database

```bash
npm install
npm run generate   # writes database/schema.sql
npm run migrate    # applies pending migrations to DATABASE_URL
```

Create a `.env` file in the project root (it is git-ignored):

    DATABASE_URL=postgresql://user:password@host/database

From your own computer use Render's **External Database URL**.

## Render

For auth, inventory, booking and payment services set:

- `DATABASE_URL`: the database's **Internal Database URL** (same region as the services)
- Build argument `MODULE`: the service folder name, for example `auth-service`
  (Render passes environment variables to Docker builds as build arguments, so add `MODULE` as an environment variable)

The container converts `DATABASE_URL` for Spring and selects the service's schema
(`auth`, `inventory`, `booking`, `payment`).

To change the schema, add a new `V<n>__name.sql` file in the service. Never edit an applied one.
