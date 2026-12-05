# Docker setup

Backend (Spring Boot) + MySQL + Next.js frontend, project name `backoffice-itec`.

```sh
cd docker
cp .env.example .env   # then edit the secrets
docker compose up -d --build
```

The frontend repo is expected next to this one; override with `FRONTEND_PATH` in `.env`.

| Service  | Host port |
|----------|-----------|
| frontend | 3000      |
| backend  | 8081 (`BACKEND_PORT`) |
| db       | 3307      |

MySQL is published on 3307 so it does not clash with an existing MySQL on 3306.
If host port 8081 is taken (e.g. by the McAfee agent `macmnsvc.exe`), set `BACKEND_PORT=8082`
in `.env`; the frontend image is built against that same port.

MySQL stores `DB_USER` / `DB_PASSWORD` on the first start of the volume: if you change them,
recreate it with `docker compose down -v`.

Log in at http://localhost:3000 with `ADMIN_USERNAME` / `ADMIN_PASSWORD` from `.env`
(the admin is created on first start, if it does not exist).

Note: the backend uses `ddl-auto=create`, so tables are recreated on every backend start.

Stop with `docker compose down` (add `-v` to also delete the database volume).
