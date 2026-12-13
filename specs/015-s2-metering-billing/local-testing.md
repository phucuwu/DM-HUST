# Backend local verification on Windows

JDK 21 is present on the current machine. Docker Desktop and WSL were not installed during inspection. Integration tests use `SharedPostgres` with PostgreSQL 17 in Testcontainers; they create isolated databases automatically. No application `.env`, manual PostgreSQL service or production database is needed.

## One-time machine preparation

Open PowerShell as Administrator and run `wsl --install`. Restart Windows if requested, then complete the WSL setup. Install Docker Desktop from https://docs.docker.com/desktop/setup/install/windows-install/ and start it with the WSL 2 backend and Linux containers. Verify `wsl --version` and `docker info` work. The agent's attempted `wsl --install --no-distribution --no-launch` returned exit 1 and did not establish WSL; machine setup is not completed.

## Run from repository root

```powershell
# Unit/architecture tests and SpotBugs; no Docker required
powershell -ExecutionPolicy Bypass -File specs/015-s2-metering-billing/local-test.ps1 -Mode Unit
# Finance PostgreSQL integration tests; Docker required
powershell -ExecutionPolicy Bypass -File specs/015-s2-metering-billing/local-test.ps1 -Mode Finance
# All backend tests except the shared full-stack container image test
powershell -ExecutionPolicy Bypass -File specs/015-s2-metering-billing/local-test.ps1 -Mode Backend
```

Pass `-JdkHome 'C:/path/to/jdk-21'` if needed. The script runs the existing formatter, so inspect `git diff` afterward. It stops on Maven failures and runs strict trace validation only after successful Maven execution. The Finance mode is a focused integration check, not the full backend gate. Inspect actual `backend/target/surefire-reports/TEST-*.xml` and `backend/target/failsafe-reports/TEST-*.xml`; retain command logs and the exact commit plus any dirty diff with local evidence. Old report files are not evidence of the latest run.

Backend mode mirrors the main CI Maven command. It does not run the shared full-stack image build, frontend checks, OpenAPI CLI lint, Trivy scans or Docker-unavailable regression. Those remain separate existing gates; this helper changes no workflow or shared test infrastructure. Full-stack image verification requires the existing engineering scope/coordination because the root image builds frontend assets. Local results do not promote AC lifecycle status to implemented under the current constitution.
