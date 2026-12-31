# Staging demo data

Synthetic demo data for the **staging environment only** (S3-F23). Never run it against production or any other environment; the script refuses any target other than the configured staging URL.

- `seed_staging.py`: loads the data set through the public API, idempotently. Contract: `specs/023-s3-staging-deploy/contracts/seeding-cli.md`.
- `demo_dataset.json`: fictional people only (example.com addresses, student numbers starting with `2099`). No passwords: they come from the `staging` environment secrets.
- `tests/`: `python3 -m unittest discover -s deploy/staging/seed/tests -p 'test_*.py'`.

Run it from GitHub Actions: **Seed staging demo data** (`.github/workflows/staging-seed.yml`), first with `dry_run`. Runbook: `deploy/staging/README.md`.
