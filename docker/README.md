# Docker setup

Backend (Spring Boot) + MySQL + Next.js frontend, project name `backoffice-itec`.
The frontend repo is expected next to this one; override with `FRONTEND_PATH` in `.env`.

```sh
cd docker
cp .env.example .env   # then edit the secrets
```

## Development (hot reload)

```sh
docker compose up -d --build
```

`docker-compose.override.yml` is loaded automatically:

- **backend**: runs from source (`mvn spring-boot:run` + DevTools). Saving a file under `src/` recompiles
  and restarts the app in a few seconds. Follow it with `docker compose logs -f backend`.
  Changes to `pom.xml` need `docker compose restart backend`.
- **frontend**: `next dev` with Fast Refresh over the mounted frontend repo.
  After changing `package.json`, refresh dependencies with `docker compose up -d --build -V frontend`.

## Production

```sh
docker compose -f docker-compose.yml up -d --build
```

Builds the backend jar and the frontend `runtime` image; code changes need a rebuild.
Both environments share the same database volume.

## Ports

| Service  | Host port |
|----------|-----------|
| frontend | 3000      |
| backend  | 8081 (`BACKEND_PORT`) |
| db       | 3307 (localhost only) |

MySQL is published on 3307 so it does not clash with an existing MySQL on 3306.
If host port 8081 is taken (e.g. by the McAfee agent `macmnsvc.exe`), set `BACKEND_PORT=8082`
in `.env`; the frontend is configured against that same port.

Log in at http://localhost:3000 with `ADMIN_USERNAME` / `ADMIN_PASSWORD` from `.env`
(the admin is created on startup if it does not exist).

Note: the backend uses `ddl-auto=create`, so tables are recreated on every backend start,
including every hot-reload restart in development.

MySQL stores `DB_USER` / `DB_PASSWORD` on the first start of the volume: if you change them,
recreate it with `docker compose down -v`.

Stop with `docker compose down` (add `-v` to also delete the database volume).
