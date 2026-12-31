# Quickstart: validate S3-F23 staging

Prerequisites: A has done the manual steps of `deploy/staging/README.md` section 1. Implementation tasks are merged. Settings: `contracts/deployment-configuration.md`.

## 1. Image reports its commit (before any hosting)

From `backend/` with Docker running:

```sh
./mvnw test-compile failsafe:integration-test failsafe:verify -Dit.test=ContainerImageIT
```

Expected: passes, including the `/version.json` assertion (AC-001-02, local part).

## 2. Memory fits the tier (research R4)

```sh
docker build --build-arg DMS_BUILD_SHA=$(git rev-parse HEAD) -t dms-staging-check .
docker run --rm --memory=512m --cpus=0.5 -p 8080:8080 --env-file <a local env file, never committed> dms-staging-check
docker stats   # watch peak memory through start-up and a seeding dry run
```

Expected: no OOM kill; peak below about 470 MB. Otherwise follow R4.

## 3. First release (AC-001-01, 001-02, 002-01)

Merge to `main` (or run `heroku-deploy.yml` by hand). Expected within 20 minutes: run green; job summary shows four PASS rows with the merge commit. On a fresh database the Heroku log shows Liquibase creating the schema and `Bootstrap` creating the administrator once.

## 4. Smoke by hand

```sh
deploy/staging/smoke.sh https://dm-hust-fef89ae08599.herokuapp.com "$(git rev-parse origin/main)"
```

## 5. Failed release is rolled back (AC-001-03, 002-02)

On a throwaway branch merged by the owner's agreement only, or by `workflow_dispatch` of a commit whose image fails readiness: the run fails at the version wait or smoke; the rollback step ends with the previous commit at `/version.json`. Note the length of the interruption.

## 6. Seed (AC-003-01 to 003-05)

Run `staging-seed.yml` with `dry_run=true`, read the plan, then with `dry_run=false`. Expected: exit 0; sign in as each persona; counts match `data-model.md`. Run again: only `exists` lines. Run the script locally with `--base-url http://localhost:8080 --expect-url http://localhost:8080`: exit 3 (guard 2).

## 7. HTTPS and cookies (AC-001-04)

`curl -sI http://<host>/` redirects to HTTPS; browser devtools show the session cookie with `Secure` and `HttpOnly`.

## 8. Secrets scan (AC-001-05)

Search the repository, `docker history --no-trunc` of the image, and the run logs for each secret's first characters (done by A, who knows the values). Expected: no hit.

## 9. Availability (AC-004-01, 004-02)

After 7 days, export the monitor report: ≥ 99% `UP` outside deploy windows. After an idle hour, open the site: sign-in page in ≤ 10 s.

## 10. Restore and rebuild (AC-004-03)

Time a rebuild: follow `deploy/staging/README.md` section 6 (reset, restart, seed). Expected ≤ 30 minutes. It erases the staging database.

## 11. Email and Google (AC-005-01, 005-02)

Forgot-password for the plus-addressed demo student: the mail arrives with a link on the staging origin. Link Google from a signed-in demo account and sign in with it.
