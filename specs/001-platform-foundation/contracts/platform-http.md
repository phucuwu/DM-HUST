# Contract: platform HTTP conventions (S1-F01)

**Status:**

- The envelope fields below are **agreed**: SD-06 was approved by the owner and the frontend lead on 2026-11-21 (`backend/docs/reviews/sprint1/01-ba-decisions.md` §2.6), because the S1-F02 contract uses them.
- **Update 2026-11-21:** `error.details` and the pagination names were agreed as proposed (`backend/docs/reviews/sprint1/05-approval-record.md` item 8). No field remains PROVISIONAL, so AC-S1-F01-003-07 is satisfied by an OpenAPI document with no PROVISIONAL marker.

**Sources**: APISPEC (`backend/docs/conventions/api-specification.md`) §3–§7 and §9; S1-F02 [identity-api.yaml](../../002-identity-session/contracts/identity-api.yaml).

## Routing

- Business routes start with `/api`, with no version segment (AC-S1-F01-003-01; APISPEC TD-016).
- The packaged S1-F01 service has **no** business route. Every `/api/**` request is unauthenticated, so it gets 401. An authenticated test principal on an unmapped path gets 404 inside the envelope (AC-S1-F01-003-05, 003-06).

## Envelope

Success (`200`, `201`):

```json
{ "success": true, "data": { }, "message": null }
```

Error (any non-2xx except the exemptions below):

```json
{ "success": false, "data": null, "error": { "code": "STRING_CODE", "message": "Human-readable text", "details": [ ] } }
```

| Field | State |
| --- | --- |
| `success`, `data`, `error.code`, `error.message` | Agreed |
| `message` (nullable on success) | Agreed |
| `error.details`: list of `{ "field", "code", "message" }` | Agreed (item 8a) |
| Pagination metadata names (below) | Agreed (item 8b) |

**Exempt from the envelope** (APISPEC §4.3): redirects, `204 No Content`, binary and streamed responses.

**Messages** never contain SQL, a stack trace, a token, a password or another credential (AC-S1-F01-003-02).

## Status mapping

| Situation | Status | `error.code` (platform) |
| --- | --- | --- |
| Malformed body, binding, validation or type error | 400 | `VALIDATION_FAILED` |
| Missing or invalid authentication | 401 | `AUTH_REQUIRED` |
| Authenticated but not permitted | 403 | `FORBIDDEN` |
| Missing or invalid CSRF token | 403 | `CSRF_INVALID` |
| Unknown route or missing resource | 404 | `NOT_FOUND` |
| Method not allowed | 405 | `METHOD_NOT_ALLOWED` (**deviation**, see below) |
| Business conflict | 409 | Declared by the module, e.g. `STUDENT_ID_TAKEN` |
| Unsupported media type | 415 | `UNSUPPORTED_MEDIA_TYPE` (**deviation**) |
| Rate limited | 429 | `RATE_LIMITED`, with `Retry-After` (approved, SD-06) |
| Anything else | 500 | `INTERNAL_ERROR`, generic message only |

Invalid input is never 422 (AC-S1-F01-003-03).

**Deviation approved (D-4, approval record item 5).** 405 and 415 are kept although APISPEC §5 does not list them.

## Pagination (APISPEC §7, TD-019)

| Parameter | Rule |
| --- | --- |
| `page` | integer ≥ 0, default 0 |
| `size` | integer 1–100, default 20; 101, negative or non-numeric gives 400 |
| `sort` | `field,asc` or `field,desc`, only from the endpoint's whitelist; otherwise 400 |

- Ties are broken by the entity's unique id, appended automatically (AC-S1-F01-003-04).
- A page beyond the last returns an empty list with correct metadata, not an error.

Paginated success body (agreed names):

```json
{ "success": true, "data": { "items": [ ], "page": 0, "size": 20, "totalElements": 0, "totalPages": 0 }, "message": null }
```

## Security surface without authentication

| Path | Method | default | local, shared-dev |
| --- | --- | --- | --- |
| `/actuator/health/readiness`, `/actuator/health/liveness` | GET | 200 `UP` or 503 `DOWN`, status field only | same |
| `/v3/api-docs`, `/swagger-ui/**` | GET | denied | 200 |
| Any other `/actuator/**` | any | denied or 404, no content | same |
| `/api/**` | any | 401 | 401 |

CSRF is enabled for every unsafe method (AC-S1-F01-008-06). With no allowlist configured, CORS sends no `Access-Control-Allow-*` headers (AC-S1-F01-008-05). The allowlist mechanism is SD-05 ([research.md](../research.md) R4).
