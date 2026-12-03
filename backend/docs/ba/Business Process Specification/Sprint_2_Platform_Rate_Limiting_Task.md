# Sprint 2 task: shared platform rate limiting

> Source reconciliation, 2026-12-02: this document is registered and included in source-drift checks. See the [reconciliation report](../../reviews/sprint2/00-source-reconciliation.md) for precedence, downstream changes and remaining implementation work. Registration does not establish delivery.

**Task ID:** S2-PLAT-RL  
**Sprint:** 2  
**Status:** Added to sprint scope by the BA in chat; implementation not started  
**Estimate and assignee:** To be assigned during sprint planning

## Requested outcome

Create a reusable backend platform module for rate limiting. The BA explicitly requested this addition while reviewing the temporary-password replacement-email process. This is a Sprint 2 scope addition to the original CSV plan; its WBS numbering and estimate remain unassigned.

## Scope and dependencies

- Provide shared server-side rate-limit enforcement for consuming business modules, following the existing rule that platform code cannot depend on business modules.
- Keep account eligibility, temporary-password generation and email delivery in the consuming feature. The platform module owns rate-limit decisions and their enforcement support.
- Integrate the first consumer: [temporary-password replacement email](HUST_S2_Account_Profile_Administration_Business_Process_Specification_v0.1.md), PR-S2-ACC-05 and BR-S2-ACC-06.
- Integrate the BA-added self-service Forgot password flow, PR-S2-ACC-08: emailed reset links with a 30-second cooldown and five accepted requests per account per rolling 24 hours. Use a separate per-account allowance and cooldown for reset links; do not share counters or cooldown state with temporary-password replacements. Each policy permits five accepted requests per rolling 24 hours with its own 30-second cooldown.
- Cover the approved ACC-Q05 inbox-confirmation stage, confirmation-email limits and per-IP protection. Reconcile stage counters and confirmation-link controls during technical refinement while enforcing the approved per-account cap and cooldown.
- Deliver this capability before the replacement-email and Forgot password flows are considered complete. Other consumers and migration of existing limits require explicit implementation scope.

## First consumer's confirmed policy

Owners request replacement from the sign-in page using their registered email address. Enforce at least 30 seconds after the initial email request and after each accepted replacement request for the same account. Reject early requests before sending email, generating a replacement or invalidating the current temporary password. Approved ACC-Q05 now verifies inbox access before issuing a replacement. A request sends a confirmation link while the existing temporary password retains its previous validity. Successful owner confirmation issues the new temporary password, invalidates the previous one and starts a fresh one-hour validity period.

The BA selected **five user-requested replacement emails per account in any rolling 24-hour window**, replacing the hourly proposal. Enforce the cap atomically alongside the cooldown. Denied requests have no email or credential side effects. Events exactly 24 hours old no longer consume allowance; midnight does not reset the counter. Only replacements count: initial staff-account emails and initial administrator-reset emails are excluded from this allowance, but still start the 30-second cooldown. Replacements across both flows share the account allowance. Each accepted replacement request counts even if email delivery fails; denied requests do not consume allowance.

## Proposed completion criteria for technical refinement

1. Publish a reusable platform interface that business modules can consume without introducing platform-to-business dependencies.
2. Support policy-specific keys and configurable time limits, with an injectable time source for deterministic verification.
3. Enforce the cooldown atomically so parallel requests and multiple browser tabs cannot bypass it. Document enforcement behavior for the intended deployment topology.
4. Give callers an allowed/denied result and retry timing. Map denials to the agreed HTTP 429 contract at the appropriate HTTP boundary.
5. Integrate initial-request timing and accepted replacements for the email flow. Rejected requests cause no credential or email side effects.
6. Verify the 30-second boundary, five-replacement-email rolling 24-hour cap, combined-limit denials, concurrent requests and isolation between accounts and policies. Verify allowance recovery exactly 24 hours after the oldest counted event and no midnight reset, and denied-request side effects in the consumer. Verify accepted requests consume allowance at acceptance time even on delivery failure; rejected requests consume no allowance. Verify initial staff-account/reset emails consume no replacement allowance while starting the cooldown.
7. Verify policy isolation: exhausting either recovery policy does not consume the other policy's allowance or affect its cooldown, while each remains safe under concurrent requests.
8. Document configuration, store failure behavior and operational visibility without recording passwords or unnecessary personal information.

These criteria describe the proposed implementation work. They do not select a storage backend, algorithm or new public API contract.

## Technical decisions remaining

- Policy interface, algorithm and counter storage, including multiple-instance and restart behavior.
- Failure behavior when the limiting store is unavailable.
- Per-IP thresholds, consuming endpoints and counter coordination across confirmation requests and replacement issuance. Accepted replacement requests count even on delivery failure, and confirmation emails require shared platform protection.
- Key normalization, privacy and the public response behavior for unknown or ineligible accounts.

## Decision record

The BA requested: **"add creating a platform module for rate limiting to this sprint"**. Sprint scope is confirmed; technical design, estimate and assignment remain open.

The BA user's **"approve"** message on 29/11/2026 approved the consolidated 2.03 walkthrough, including inbox verification before temporary-password replacement and shared-module protection of confirmation emails. This updates the consumer dependency. Platform technical design, estimate and assignment remain implementation planning work.
