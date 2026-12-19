# Nexora backend deployment guide

This guide prepares the API for a real beta host. It does not deploy anything by itself.

## Production topology

Use:
- A Node.js 22 container running `src/server.js` (the included Dockerfile).
- A managed PostgreSQL 16+ database with TLS enabled.
- A private S3-compatible bucket for game packages and marketplace assets.
- HTTPS termination at the host's reverse proxy or platform ingress.

Keep PostgreSQL and object storage private. Only the API should be reachable from the public internet.

## Required API environment

Set these as private runtime environment variables (never commit real values):

| Variable | Production value |
| --- | --- |
| `NODE_ENV` | `production` |
| `HOST` | `0.0.0.0` |
| `PORT` | Host-assigned port, or `8080` |
| `DATABASE_URL` | TLS-enabled PostgreSQL connection string |
| `SESSION_TTL_DAYS` | Optional; defaults to `30` |
| `CORS_ORIGINS` | Comma-separated exact trusted web origins; do not use `*` |
| `S3_ENDPOINT` | Private S3-compatible endpoint URL |
| `S3_REGION` | Region required by the storage provider |
| `S3_BUCKET` | Private bucket name |
| `S3_ACCESS_KEY` | Private storage access key |
| `S3_SECRET_KEY` | Private storage secret |
| `S3_FORCE_PATH_STYLE` | `true` only if required by the provider |
| `MAX_PACKAGE_BYTES` | Optional; defaults to `67108864` (64 MiB) |

The storage credentials need only the permissions required to read, write, and inspect objects in the Nexora bucket. Do not make the bucket public: the API issues short-lived signed URLs.

## Database initialization

1. Provision a new PostgreSQL database and take a backup before schema changes.
2. Apply `schema/001_initial.sql`, `002_beta_services.sql`, `003_reserved_owner_names.sql`, and `004_nexus_wallets_and_unique_names.sql` in numeric order.
3. For an existing database, inspect the applied schema first and apply only migrations that have not already run. Do not drop a production volume to force initialization.
4. Restrict database network access to the API and operator maintenance environment.

## Build and run

Build the image from the `backend/` directory:

```sh
docker build -t nexora-api:beta .
docker run -d --name nexora-api --restart unless-stopped \
  --env-file .env.production \
  -p 8080:8080 nexora-api:beta
```

The `.env.production` file must be stored outside Git and readable only by the deployment operator/runtime. If the platform injects environment variables directly, prefer that over a file.

After deployment, request `GET /health` over the public HTTPS URL. The Docker image also defines a container health check that polls this endpoint every 30 seconds after a 20-second startup grace period. A healthy response confirms the API process can query PostgreSQL; it does not validate object uploads, purchases, or the full client flow. Configure the hosting platform to honor the container health status where supported.

## Owner account bootstrap

Only after the production database is initialized, run the private bootstrap script from a trusted operator environment with `DATABASE_URL`, `NEXORA_OWNER_EMAIL`, and `NEXORA_OWNER_PASSWORD` set as private environment variables. The Docker image includes the script; run it as a one-off container with a restricted env file, for example `docker run --rm --env-file /secure/path/nexora-owner.env nexora-api:beta npm run create-owner`. Alternatively, run `npm install` and `npm run create-owner` from this directory on a trusted operator machine. Never put the owner password in GitHub, app code, Actions logs, or chat.

## Important: local Compose is development-only

The included `docker-compose.yml` is for local development. It uses development credentials and publishes PostgreSQL and MinIO ports. Do not expose that configuration to the public internet or reuse its default credentials in production. For production, use private managed services or create a separately reviewed hardened Compose configuration with private networking, strong secrets, TLS, backups, and restricted ingress.

## Beta launch checks

- Configure automated PostgreSQL backups and test a restore.
- Configure object-storage versioning or backup and lifecycle cleanup for abandoned uploads.
- Verify HTTPS, trusted CORS origins, rate limits, and storage bucket privacy.
- Test registration, login, owner bootstrap, wallet reads, transfers, purchases, and signed downloads against the deployed API.
- Confirm that regular accounts cannot access owner/moderator endpoints or another user's private uploads.
- Run the backend CI/schema tests and an independent security review before opening public registration.

The backend is not considered live until it has been deployed, its secrets and services configured, and the checks above have been run successfully.
