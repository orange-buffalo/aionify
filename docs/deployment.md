# Deployment Guide

This guide explains how to deploy Aionify in a production environment.

## Container Image

Aionify is distributed as a container image available from [GitHub Container Registry](https://github.com/orange-buffalo/aionify/pkgs/container/aionify/versions):

```
ghcr.io/orange-buffalo/aionify:<latest stable version>
```

The application runs as the unprivileged `nonroot` account (UID/GID `65532:65532`), not root. The application executable remains root-owned and is not writable by the runtime user. No application data volume is required; persistent data is stored in PostgreSQL. If you mount configuration files, ensure they are readable by UID `65532`.

## Prerequisites

- Docker or any OCI-compatible container runtime
- PostgreSQL 15+ database

## Deployment Topology

Aionify supports a single application instance per deployment. Do not run multiple replicas against the same database or distribute requests across multiple application instances. Realtime event delivery and API token revocation notifications use process-local coordination and are not designed for horizontal scaling. A reverse proxy may front the application, but it must route to that single instance.

## Database Setup

Aionify requires a PostgreSQL database. Create a database for the application:

```sql
CREATE DATABASE aionify;
CREATE USER aionify WITH PASSWORD 'your-secure-password';
GRANT ALL PRIVILEGES ON DATABASE aionify TO aionify;
```

## Configuration

Configure the application using environment variables:

| Variable | Description | Required |
|----------|-------------|----------|
| `AIONIFY_DB_URL` | JDBC connection URL for PostgreSQL | Yes |
| `AIONIFY_DB_USERNAME` | Database username | Yes |
| `AIONIFY_DB_PASSWORD` | Database password | Yes |
| `AIONIFY_JWT_SECRET` | Signing secret for JWT (HS256). Must be provided; empty values will cause token generation to fail. Provide a strong base64-encoded secret (32+ bytes / 256 bits) for production. | Yes |
| `AIONIFY_JWT_EXPIRATION_SECONDS` | JWT token expiration time in seconds. Default is 86400 (24 hours). | No |
| `AIONIFY_REMEMBER_ME_SECURE` | Set to `false` to disable secure flag on remember me cookie for development (allows HTTP). Default is `true` (requires HTTPS). | No |

### Database URL Format

```
jdbc:postgresql://hostname:5432/database_name
```

Example:
```
jdbc:postgresql://db.example.com:5432/aionify
```

### JWT signing key

Aionify requires a JWT signing secret. You must provide a non-empty secret via the `AIONIFY_JWT_SECRET` environment variable; an empty value is not supported and will cause token generation to fail. Choose a secret with sufficient entropy (we recommend at least 32 bytes / 256 bits, encoded as base64).

Generate a secure secret locally:

```bash
# OpenSSL: 32 bytes -> base64
openssl rand -base64 32

# Or from /dev/urandom
head -c 32 /dev/urandom | base64
```

Set the variable in your environment, container runtime, or orchestration platform. The examples in the "Running with Docker" and "Running with Docker Compose" sections below show where to provide `AIONIFY_JWT_SECRET`.

Security notes:
- Store `AIONIFY_JWT_SECRET` in a secrets manager (Vault, AWS Secrets Manager, etc.) and avoid committing it to version control.
- Rotating the secret will invalidate all existing tokens; plan rotations carefully.

## Running with Docker

```bash
docker run -d \
  --name aionify \
  -p 8080:8080 \
  -e AIONIFY_DB_URL="jdbc:postgresql://db.example.com:5432/aionify" \
  -e AIONIFY_DB_USERNAME="aionify" \
  -e AIONIFY_DB_PASSWORD="your-secure-password" \
  -e AIONIFY_JWT_SECRET="your-base64-encoded-32-byte-secret" \
  ghcr.io/orange-buffalo/aionify:0.1.0
```

The application will be available at `http://localhost:8080`.

## Running with Docker Compose

A reference Docker Compose configuration is available in the repository at [`src/test/resources/docker-compose-e2e.yml`](https://github.com/orange-buffalo/aionify/blob/main/src/test/resources/docker-compose-e2e.yml).

For production use, copy the reference file, uncomment relevant parts, and set the environment variables before starting the stack:

```bash
# Set the environment variables, then run compose
export AIONIFY_DB_URL="jdbc:postgresql://db.example.com:5432/aionify"
export AIONIFY_DB_USERNAME="aionify"
export AIONIFY_DB_PASSWORD="your-secure-password"
export AIONIFY_JWT_SECRET="your-base64-encoded-32-byte-secret"
export AIONIFY_IMAGE=ghcr.io/orange-buffalo/aionify:0.1.0
docker compose -f docker-compose.yml up -d
```

**Important**: 
- Change password to a strong, unique password
- For PostgreSQL 19, mount `postgres_data` at `/var/lib/postgresql` as shown in the reference Compose file. PostgreSQL 18 and later use a version-specific `PGDATA` under this mount; the old `/var/lib/postgresql/data` target is for PostgreSQL 17 and earlier.
- Changing an existing PostgreSQL 17 data volume to the PostgreSQL 19 image is a major-version migration, not an in-place upgrade. Do not start PostgreSQL 19 against the old data directory or assume changing the image tag preserves or migrates data. Back up and follow PostgreSQL's documented `pg_upgrade` or dump/restore procedure before changing a live deployment.

## Database Migrations

Aionify uses Flyway for database migrations. Migrations are applied automatically when the application starts. No manual migration steps are required.

## Authentication

Aionify uses JWT (JSON Web Tokens) for authentication. The application requires a valid, non-empty JWT signing secret provided via `AIONIFY_JWT_SECRET`. If the secret is not provided or is empty, token generation and authentication will fail. Ensure `AIONIFY_JWT_SECRET` is set before starting the application in production.

JWT tokens expire after a configurable period (default: 24 hours). You can customize the expiration time by setting `AIONIFY_JWT_EXPIRATION_SECONDS` to the desired number of seconds. For example, set it to `3600` for 1 hour or `604800` for 7 days.

To keep tokens valid across restarts, set `AIONIFY_JWT_SECRET` to a stable, high-entropy secret as described above.

## User Administration

After deployment, you'll need to set up user accounts. See the [User Administration Guide](administration.md) for:

- Accessing the default admin account
- Creating and managing users
- User onboarding with activation tokens
- Password management and security best practices

## Network Configuration

### Exposed Ports

| Port | Protocol | Description |
|------|----------|-------------|
| 8080 | HTTP | Application web interface and API |

### Reverse Proxy

For production deployments, it's recommended to use a reverse proxy (like nginx, Traefik, or Caddy) to:
- Terminate TLS/SSL
- Forward requests to the single Aionify instance
- Provide additional security headers

Aionify sets the following security headers on every response:

- `Content-Security-Policy: frame-ancestors 'none'`
- `X-Frame-Options: DENY`
- `Cross-Origin-Opener-Policy: same-origin`

Do not configure the reverse proxy to send duplicate or conflicting `X-Frame-Options` or CSP `frame-ancestors` values, such as `SAMEORIGIN`. Additional CSP directives can be configured at the proxy only if they preserve Aionify's `frame-ancestors 'none'` policy and produce a single unambiguous header value.

Do not override Aionify's `Cache-Control` response headers. HTML responses use `no-cache` so clients discover new deployments immediately, while content-hashed JavaScript and CSS assets use long-lived immutable caching.

Note about Server-Sent Events (SSE): Aionify uses SSE to deliver realtime updates (event streams are exposed at `/api-ui/time-log-entries/events` for the web UI and at `/api/time-log-entries/events` for integrations). When you front the application with nginx (or other proxies), you must keep SSE connections open and disable buffering so events are delivered immediately. The nginx snippet below shows the required proxy settings (HTTP/1.1, no buffering, and an increased read timeout). If you use a different proxy, apply equivalent settings for SSE support.

**Authentication and proxy configuration:** Set `AIONIFY_TRUSTED_PROXIES` to the comma-separated literal IP addresses of your reverse proxies as seen by the app (for example, `127.0.0.1`). Only these peers may supply `X-Real-IP`. Overwrite it with `$remote_addr` on every proxied route and restrict direct access to the app. Without this setting, limits use the socket peer, so clients behind a proxy share its budget. Do not log query strings, request bodies, bearer tokens, or cookies; this also protects older activation links and SSE tickets.

Password login allows five failed attempts per username or 30 per client address in a 15-minute window. Further requests receive HTTP 429 and `Retry-After`. Limits are local to each process; use a shared edge limit for multiple replicas. Browser sessions are stored in PostgreSQL and have an absolute 30-day lifetime by default. **Upgrading to migration V17 signs out existing browser sessions and remembered devices**; named API tokens remain valid.

Example nginx configuration (define the log format in the `http` context):

```nginx
log_format aionify '$remote_addr $request_method $uri $status';
server {
    access_log /var/log/nginx/aionify.access.log aionify;
    listen 443 ssl http2;
    server_name aionify.example.com;

    ssl_certificate /path/to/certificate.pem;
    ssl_certificate_key /path/to/private-key.pem;

    # SSE support (web UI and public API event streams)
    location ~ ^/(api-ui|api)/time-log-entries/events$ {
        proxy_pass http://localhost:8080;
        
        proxy_set_header Connection '';
        proxy_set_header X-Real-IP $remote_addr;
        proxy_http_version 1.1;
        chunked_transfer_encoding off;
        proxy_buffering off;
        proxy_cache off;
        proxy_read_timeout 10m;
    }

    location / {
        proxy_pass http://localhost:8080;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }
}
```

## Health Checks

The application is healthy when it successfully connects to the database and completes startup. Use the container's startup as an indicator of health, or implement a simple HTTP check to the root path.

## Troubleshooting

### Application won't start

1. **Check database connectivity**: Ensure the PostgreSQL server is accessible from the container
2. **Verify credentials**: Double-check `AIONIFY_DB_URL`, `AIONIFY_DB_USERNAME`, and `AIONIFY_DB_PASSWORD`
3. **Check logs**: `docker logs aionify` for error messages

### Cannot find default admin password

See the [User Administration Guide](administration.md#cannot-find-default-admin-password) for recovery steps.

### Database connection errors

Ensure the database URL format is correct:
```
jdbc:postgresql://hostname:port/database
```

Common issues:
- Missing `jdbc:postgresql://` prefix
- Incorrect hostname or port
- Database name doesn't exist
- User lacks permissions
