# Deploy the shared development API

Every push to `main` deploys one image to two hosts: Railway (GitHub environment `production`) and Heroku (GitHub environment `heroku`). Both run the `shared-dev` profile.

## The image

The root `Dockerfile` builds the frontend (`npm run build`, without the mock service worker), packages the backend JAR with Java 21 and the Maven wrapper, and builds the Caddy proxy with a patched `golang.org/x/net`. Tests and the format check run in CI, not during image packaging. The final stage runs as a non-root user in a JRE image (user `10001`) and exposes port `8080`.

`deploy/railway/entrypoint.sh` starts two processes and stops the container when either one exits:

- the backend on `127.0.0.1:8090` (not reachable from outside), with `-XX:MaxRAMPercentage=70.0`, UTC, and forwarded-header support;
- Caddy on `$PORT` (default `8080`), per `deploy/railway/Caddyfile`. It forwards `/api`, `/actuator` and the OpenAPI and Swagger paths to the backend, serves the built frontend, and falls back to `index.html` for client routes.

Because the browser sees one origin, no CORS setting is needed.

## Profile

`shared-dev` makes the OpenAPI and Swagger GETs public. Default-profile documentation stays disabled and denied. Business denial, CSRF, and Actuator exposure retain the bootstrap policy. Do not activate `local` on a hosted service.

## How a deploy runs

1. A commit lands on `main`. `railway-deploy.yml` and `heroku-deploy.yml` each first check that the commit is still the tip of `main` and skip it otherwise.
2. Railway: the workflow uploads the files the image needs (`railway up`) and waits for that deployment to report `SUCCESS`. Heroku: the workflow builds the image with `docker buildx`, pushes it to `registry.heroku.com/dm-hust/web`, and releases it only if the commit is still the tip.
3. Each workflow then waits for `/actuator/health/readiness` to return `UP` and fails the run if it does not.

GitHub holds the deploy credentials as repository secrets: `RAILWAY_PRODUCTION_TOKEN` and `HEROKU_API_KEY`.

## Host settings

Set these in each host's dashboard, never in Git:

| Variable | Value |
| --- | --- |
| `SPRING_PROFILES_ACTIVE` | `shared-dev` |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | JDBC URL and credentials. On Heroku, leave them unset and let the app derive them from Heroku's `DATABASE_URL` (TLS required). |
| `DMS_JWT_SIGNING_KEY` | Base64 of a random 256-bit key; startup fails without it |
| `DMS_BOOTSTRAP_ADMIN_EMAIL`, `_FULL_NAME`, `_PASSWORD` | For a fresh database only: creates the first System Administrator |

`backend/.env.example` describes the optional settings. On a fresh database, run one instance first so Liquibase creates the schema alone.

## Check a deployment

Confirm `/actuator/health/readiness` returns HTTP 200 with `UP`. Open `/swagger-ui/index.html`. `/api/rooms` should still return 401. The deploy workflows run the readiness check themselves; the GitHub environment page links to each host.

If startup fails, read the host's logs. A missing setting stops startup with `Missing required setting(s) <NAME>`. Do not share unredacted logs or credentials.

## Verification before merge

CI's `image-smoke` job builds the root image, scans it with Trivy, and runs `ContainerImageIT` against it: non-root user, readiness, business denial, and the frontend served through the proxy. To run the same check locally, from `backend/` with Docker running:

```sh
./mvnw test-compile failsafe:integration-test failsafe:verify -Dit.test=ContainerImageIT
```
