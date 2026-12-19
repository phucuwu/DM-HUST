# Assignment HTTP candidate

Source: Metering/Billing BSP section 2.1, AC-S2-F15-002-01 and offered `http-api.md` assignment POST/`AssignmentCreate`. Candidate activation remains under lead/consumer and migration review.

POST `/api/finance/meters/{meterId}/assignments`, enabled only by `dms.finance.assignment-api.enabled=true`, requires current cookie, CSRF and FINANCE_METER_MANAGE. All active Finance Staff across buildings may act. Preflight precedes bounded body IO and locked authorization precedes parsing and source access. Body has exactly requestId, roomId, effectiveFrom, effectiveTo (explicit null allowed), evidenceReference and expectedRevision (numeric meter revision string). Utility is derived from the actual meter, never supplied by the caller. Intervals are nonempty and microsecond-exact; overlaps are rejected under existing meter/room utility guards.

The command claims the actor/request, locks the actual meter, checks revision/utility, verifies retained replacement evidence purpose, time, size and SHA256, writes assignment/history and completes replay atomically. Existing same-request replay returns original assignment. Changed payload or overlap returns409; malformed input400; missing meter/evidence404; unauthenticated with valid CSRF401; denied permission/CSRF403; unavailable/corrupt producer500. Success200 uses existing Assignment fields and initial revision1. No pagination applies to POST; existing assignment GET is unchanged.

Production activation remains gated. Real PostgreSQL HTTP tests cover create, replay, overlap and cookie/CSRF. Broader protected-source correction, full-room charge producer, D residency and F16 receipt integration are separate requirements. Original task and AC lifecycle statuses remain open until full evidence/review.
