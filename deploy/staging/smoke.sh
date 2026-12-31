#!/usr/bin/env bash
# TRACE: US-S3-F23-001 AC-S3-F23-001-02 AC-S3-F23-001-03
# Post-deploy smoke check of the staging release (specs/023-s3-staging-deploy/contracts/deployment-pipeline.md).
#
# Usage: smoke.sh <base-url> <expected-commit>
#   base-url         staging origin, for example https://dm-hust-fef89ae08599.herokuapp.com
#   expected-commit  40-hex SHA the release must report at /version.json
#
# Four checks, no authentication, no secret read or sent:
#   readiness        GET /actuator/health/readiness -> 200, status UP
#   docs             GET /v3/api-docs -> 200 and GET /swagger-ui/index.html -> 200
#   business denial  GET /api/rooms without credentials -> 401
#   deployed commit  GET /version.json -> commit equals <expected-commit>
# Prints "PASS|FAIL <check> <observed>" per check and, when GITHUB_STEP_SUMMARY is set, appends a
# Markdown table there. Exit 0 when all pass, 1 when any fails, 2 on bad usage.
set -euo pipefail

if [[ $# -ne 2 ]]; then
  echo "usage: smoke.sh <base-url> <expected-commit>" >&2
  exit 2
fi
base="${1%/}"
expected="$2"
if [[ ! "$base" =~ ^https?://[^[:space:]]+$ ]]; then
  echo "smoke.sh: base-url must be an http(s) URL" >&2
  exit 2
fi
if [[ ! "$expected" =~ ^[0-9a-f]{40}$ ]]; then
  echo "smoke.sh: expected-commit must be a 40-hex SHA" >&2
  exit 2
fi
for tool in curl jq; do
  command -v "$tool" > /dev/null || { echo "smoke.sh: $tool is required" >&2; exit 2; }
done

body_file="$(mktemp)"
trap 'rm -f "$body_file"' EXIT

# Writes the body to $body_file and prints the status code ("000" when the request failed).
fetch() {
  local code
  : > "$body_file"
  code="$(curl --silent --max-time 10 --output "$body_file" --write-out '%{http_code}' "$1" 2> /dev/null)" || true
  echo "${code:-000}"
}

failures=0
rows=()
record() { # result check observed
  printf '%s %s %s\n' "$1" "$2" "$3"
  rows+=("| $2 | $1 | $3 |")
  if [[ "$1" != PASS ]]; then failures=$((failures + 1)); fi
}

status="$(fetch "$base/actuator/health/readiness")"
health="$(jq -r '.status // empty' "$body_file" 2> /dev/null || true)"
if [[ "$status" == 200 && "$health" == UP ]]; then
  record PASS readiness "$status ${health}"
else
  record FAIL readiness "$status ${health:-no-status}"
fi

docs_status="$(fetch "$base/v3/api-docs")"
docs_json="$(jq -e 'has("openapi")' "$body_file" > /dev/null 2>&1 && echo json || echo not-json)"
ui_status="$(fetch "$base/swagger-ui/index.html")"
if [[ "$docs_status" == 200 && "$docs_json" == json && "$ui_status" == 200 ]]; then
  record PASS docs "$docs_status / $ui_status"
else
  record FAIL docs "$docs_status ($docs_json) / $ui_status"
fi

denial_status="$(fetch "$base/api/rooms")"
if [[ "$denial_status" == 401 ]]; then
  record PASS "business denial" "$denial_status"
else
  record FAIL "business denial" "$denial_status"
fi

version_status="$(fetch "$base/version.json")"
commit="$(jq -r '.commit // empty' "$body_file" 2> /dev/null || true)"
if [[ "$version_status" == 200 && "$commit" == "$expected" ]]; then
  record PASS "deployed commit" "$commit"
else
  record FAIL "deployed commit" "$version_status ${commit:-no-commit}"
fi

if [[ -n "${GITHUB_STEP_SUMMARY:-}" ]]; then
  run_link=""
  if [[ -n "${GITHUB_SERVER_URL:-}" && -n "${GITHUB_REPOSITORY:-}" && -n "${GITHUB_RUN_ID:-}" ]]; then
    run_link=" · run $GITHUB_SERVER_URL/$GITHUB_REPOSITORY/actions/runs/$GITHUB_RUN_ID"
  fi
  {
    echo "### Staging smoke — $expected"
    echo
    echo "| Check | Result | Observed |"
    echo "| --- | --- | --- |"
    printf '%s\n' "${rows[@]}"
    echo
    echo "Origin $base · $(date -u +%Y-%m-%dT%H:%M:%SZ)$run_link"
  } >> "$GITHUB_STEP_SUMMARY"
fi

if [[ $failures -gt 0 ]]; then
  echo "smoke.sh: $failures check(s) failed" >&2
  exit 1
fi
