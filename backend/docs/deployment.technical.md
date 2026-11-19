# Deploy the shared development API

## Configuration

`Dockerfile` packages the JAR with Java 21 and the Maven wrapper, then runs as a non-root user in a JRE image. Tests run in CI, not during image packaging. `render.yaml` sits at the repository root, declares one Free Docker service in Singapore, and prompts for database secrets. It creates no Render database.

Render resolves `dockerfilePath` and `dockerContext` from the repository root, so the Blueprint names `./backend/Dockerfile` and `./backend`. The build filter limits automatic deploys to changes under `backend/` or to `render.yaml`. The service sets no root directory; clear that field in the dashboard if an earlier sync left one behind.

`shared-dev` enables documentation GETs, reads Render's `PORT`, and handles proxy headers for HTTPS Swagger requests. Use this profile behind a trusted hosting proxy. Hikari allows three connections and releases idle connections after one minute. Default-profile documentation stays disabled and denied. Business denial, CSRF, and Actuator exposure retain the bootstrap policy. No schema changes are needed.

## First deployment

1. Create a [Neon](https://neon.com/) Free project with PostgreSQL 17, in a region near Singapore when available. Use a separate database for shared development.
2. In Neon's Connect dialog, select a direct connection. The same connection runs Liquibase and application queries. Copy the host, database name, role, and password separately.
3. Merge the hosting changes into `develop` before switching the service. Connect the GitHub repository in [Render](https://dashboard.render.com/) and create a Blueprint from `render.yaml`. The service explicitly builds `develop`, independently of the Blueprint's linked branch. For an existing Blueprint, push this configuration to its currently linked branch and sync it. Adding files locally does not push or deploy anything.
4. Confirm the Free instance selection. Supply these secret environment values in Render, never in Git:

   | Variable | Value |
   | --- | --- |
   | `DB_URL` | `jdbc:postgresql://YOUR_DIRECT_HOST/neondb?sslmode=verify-full&sslfactory=org.postgresql.ssl.DefaultJavaSSLFactory&connectTimeout=30` |
   | `DB_USERNAME` | Your Neon database role |
   | `DB_PASSWORD` | The role's password |

   Use the exact direct hostname from Neon and replace `neondb` if necessary. `DB_URL` requires JDBC format, with credentials supplied separately. `verify-full` validates TLS using the Java trust store. Do not paste a URL containing a username and password here.

5. Create the Blueprint and wait for its first build. Render supplies `PORT`; the Blueprint sets `SPRING_PROFILES_ACTIVE=shared-dev`. Do not activate `local` on the hosted service.
6. Confirm `/actuator/health/readiness` returns HTTP 200 with `UP`. Open `/v3/api-docs` and `/swagger-ui/index.html`. Share `https://YOUR_SERVICE.onrender.com/swagger-ui/index.html` with developers. `/api/rooms` should still return 401.

Automatic deploys build `develop` after its checks pass. Push CI already covers `develop`. Check CI before the first deployment too. A successful dashboard build does not prove tests passed.

## Limits and troubleshooting

Render Free sleeps after 15 minutes without inbound traffic. The next request wakes it. Both providers enforce free quotas. Keep paid upgrades disabled and review billing settings to avoid unwanted charges. Avoid uptime-ping workarounds. Readiness probes and application connections can keep Neon compute active while Render runs; monitor Neon's compute allowance even with a small pool.

Render's filesystem is temporary. Store relational data in Neon; local uploads will not survive restarts. Free Render PostgreSQL expires after 30 days, which is why this setup uses Neon. Neon data survives app redeploys subject to its plan limits and retention policies.

For startup failures, check the profile, JDBC URL, TLS settings, secrets, and database availability. Inspect memory usage for out-of-memory restarts before adding features or changing JVM settings. Do not share unredacted logs or credentials. Empty Swagger operations are expected until controllers exist. Executing future protected operations also requires the DMS authentication implementation.

## Verification

With JDK 21 and Docker, run `./mvnw.cmd spotless:apply` and `./mvnw.cmd verify` from `backend/`, then `docker build -f backend/Dockerfile -t dmhust-api:dev backend` from the repository root. `SharedDevIT` inherits the PostgreSQL, Liquibase, readiness, documentation, and business-denial checks from `BootstrapIT`, using `shared-dev` instead of `local`. Default-profile denial remains covered by `BootstrapSecurityTest`.

References: [Render Blueprint specification](https://render.com/docs/blueprint-spec), [Render Free limits](https://render.com/docs/free), [Neon Java connections](https://neon.com/docs/guides/java), [Neon plans](https://neon.com/pricing).
