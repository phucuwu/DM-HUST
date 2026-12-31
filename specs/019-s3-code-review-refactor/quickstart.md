# Quickstart: validate S3-F19

Prerequisites: Java 21, Docker (for `./mvnw verify`), Node 22, Python 3, `gh` signed in. Run from a clean checkout of the commit under test.

## 1. Defect gate (AC-S3-F19-001-01 to 001-05)

```sh
cd backend && ./mvnw spotless:apply && ./mvnw verify          # G-1: green, SpotBugs "BugInstance size is 0"
cd ../frontend && npm ci && npm run lint && npm run build && npm run test:ci   # G-2
npx eslint . -f json | python3 -c "import json,sys;d=json.load(sys.stdin);print(sum(f['errorCount']+f['warningCount'] for f in d))"   # expect 0
npm audit --audit-level=high                                   # G-3 (frontend): exit 0
cd .. && python3 tools/traceability/traceability/trace.py validate --source-prefix backend/docs/ --strict   # G-4
grep -c "<Match>" backend/spotbugs-exclude.xml                 # G-5: ≤ 50 (≤ 42 after AC-003-06)
git diff origin/main -- backend/spotbugs-exclude.xml | grep -c "^+.*<Match>"   # G-5: 0
grep -rnE "@Disabled|eslint-disable|@ts-ignore|@ts-expect-error" backend/src frontend/src   # G-5: no new hits
```

Container-image Trivy and `trace.py evidence --strict` are read from the PR's CI run.

## 2. Behaviour preserved (AC-S3-F19-003-01)

```sh
# OpenApiContentIT writes backend/target/openapi.json. Run it on main and on the branch, copy each to openapi-main.json / openapi-branch.json, then:
python3 -c "import json,sys;print(json.load(open(sys.argv[1]))==json.load(open(sys.argv[2])))" openapi-main.json openapi-branch.json   # expect True (compare as JSON: property order of Spring's CsrfToken varies, review log RF-15)
git diff --name-only origin/main -- backend/src/main/resources/db/changelog   # expect empty
git diff origin/main -- 'backend/src/test/**/*.java' | grep -E "^-\s*(assert|verify|expect)"   # expect empty
```

## 3. Refactor targets (SC-004, SC-005)

```sh
grep -rln 'ZoneId.of("Asia/Ho_Chi_Minh")' backend/src/main | grep -v platform/time   # expect empty
grep -rln 'MessageDigest.getInstance("SHA-256")' backend/src/main/java/vn/edu/hust/dmhust/modules/finance   # expect the helper and ReadingImportRequestIdentity only
grep -rlE "private static UUID uuid\(" backend/src/main/java/vn/edu/hust/dmhust/modules/finance/api   # expect empty
```

## 4. Guardrails fail when broken (US-S3-F19-005)

In a scratch branch add a class calling `ZoneId.of("UTC")` in a module, and pad an allow-listed class by one line. `./mvnw test -Dtest='ArchitectureRulesTest,ClassSizeRatchetTest'` fails on both. Discard the branch.

## 5. Logs (US-S3-F19-002, 004)

Open `review-log.md`: every area row filled; no Critical/High with state `open`; 35 PR rows. Open `architecture-update-log.md`: one row per merged 3.01 PR.
