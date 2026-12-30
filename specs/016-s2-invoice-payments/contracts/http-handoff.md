# Invoice payments backend HTTP handoff

Candidate revision 0.3.0 for C, the identity/catalog owner A and student/Finance API consumers. The lead approval recorded in `../design-review.md` covers the F16 behavior. Exact wire schemas, new operation grants and the binary Finance extract profile below are offered for consumer and lead freeze. Compare the reviewed schema with generated Springdoc before enabling any route.

The [student read confirmation](../plan-gate.md#student-invoice-read-contract-confirmation) covers the two student invoice reads. The first delivery slice exposes the collection only. Its completeness check covers the entire scoped collection before pagination, so an incomplete owned invoice also yields 503 on a deep or empty page. The detail operation requires the real F16 claim and linked posting history before exposure.

The [Pending claim confirmation](../plan-gate.md#pending-claim-contract-confirmation) covers the student submit, withdraw and evidence download operations. The attachment uses separate private Finance storage from metering evidence. JPEG/PNG must also meet the [approved 20,000,000 decoded pixel limit](../plan-gate.md#student-image-decoding-bound). An image exceeding that limit yields HTTP 400 INVALID_CONTENT and creates no claim. Media validation parses PDF without accepting encryption. Claim storage preserves the immutable submitted record and one terminal decision. Finance review and the confirm/withdraw race require the later posting integration.

The [Finance claim reads confirmation](../plan-gate.md#finance-claim-reads-contract-confirmation) freezes the Pending queue and student attachment download for Finance Staff. The other Finance review operations retain their posting and evidence gates.

[OpenAPI 3.1 candidate](openapi.proposed.json) specifies request parts, field names, formats, responses and operation-level errors. All paths are additive. Existing F15 staff `GET /api/finance/invoices`, its selectors, guards, feature switches and historical reference behavior retain their contract. A blocked operation stays unpublished until its complete behavior and source dependencies are verified.

| Method | Path | Proposed operation grant | Success payload |
| --- | --- | --- | --- |
| GET | `/api/me/invoices` | `STUDENT_PAYMENT_OWN_READ` | PageOfSummary |
| GET | `/api/me/invoices/{id}` | `STUDENT_PAYMENT_OWN_READ` | Detail |
| GET | `/api/me/payment-actions/{actionId}/invoices` | `STUDENT_PAYMENT_OWN_READ` | list of invoice effects |
| GET | `/api/me/invoices/{id}/transfer-instructions` | `STUDENT_PAYMENT_OWN_READ` | Instructions |
| POST | `/api/me/invoices/{id}/payment-claims` | `STUDENT_PAYMENT_OWN_CLAIM` | Claim |
| POST | `/api/me/payment-claims/{id}/withdraw` | `STUDENT_PAYMENT_OWN_CLAIM` | Claim |
| GET | `/api/me/payment-claims/{id}/evidence` | `STUDENT_PAYMENT_OWN_READ` | file |
| GET | `/api/finance/receiving-instructions` | `FINANCE_PAYMENT_INSTRUCTIONS` | PageOfAccountVersion |
| POST | `/api/finance/receiving-instructions` | `FINANCE_PAYMENT_INSTRUCTIONS` | AccountVersion |
| PUT | `/api/finance/receiving-instructions/{versionId}/qr` | `FINANCE_PAYMENT_INSTRUCTIONS` | QR artifact metadata |
| GET | `/api/finance/payment-claims` | `FINANCE_PAYMENT_REVIEW` | PageOfQueueItem |
| GET | `/api/finance/payment-claims/{id}/evidence` | `FINANCE_PAYMENT_REVIEW` | file |
| POST | `/api/finance/payment-claims/{id}/confirm` | `FINANCE_PAYMENT_REVIEW` | Decision |
| POST | `/api/finance/payment-claims/{id}/reject` | `FINANCE_PAYMENT_REVIEW` | Decision |
| GET | `/api/finance/receipts/{id}/bank-evidence` | `FINANCE_PAYMENT_REVIEW` | file |
| GET | `/api/finance/receipt-exceptions` | `FINANCE_PAYMENT_REVIEW` | PageOfException |
| POST | `/api/finance/receipt-exceptions` | `FINANCE_PAYMENT_REVIEW` | Exception |
| POST | `/api/finance/postings/{id}/correct` | `FINANCE_PAYMENT_CORRECT` | Correction |

## Authorization and transport

Student operations derive the account and student from the authenticated session, require an Active student and approved profile, and check ownership on each invoice, claim, attachment and predecessor link. A closed stay does not terminate access. Finance operations require an Active authorized Finance member with current operation permissions across buildings. A and C must freeze the proposed grant strings. Admin-only sessions fail. Never bind actor, student owner, claim state, posting time or authoritative balance from the request. A wrong-owner ID and an absent ID use the same scoped 404. Recheck all guards before replay or streaming any bytes.

Use the existing credentialed CORS allowlist, access_token HttpOnly cookie on /api and refresh_token on /api/auth/refresh. Preserve existing expiry, refresh rotation, forced-password-change, inactivity and revocation enforcement. Unsafe requests send the XSRF-TOKEN cookie and its matching raw X-XSRF-TOKEN header. The request ID travels in the body to preserve the existing CORS header allowlist. Authorization applies to pre-existing evidence even after a notice link is opened. Return private downloads as attachments with no-store and nosniff. Suppress raw statement rows, attachments and destination or reference values from logs, notices and general audit payloads.

## Requests, outcomes and replay

The [bank receipt confirmation](../plan-gate.md#bank-receipt-field-proof-and-api-confirmation) defines the Finance extract as one readable, unencrypted PDF of at most 5,000,000 bytes. Finance verifies that the extract covers one incoming transaction on the receiving account. Use the exact value in MB Bank's Mã giao dịch field and preserve it as entered. The PDF is restricted to active Finance Staff. Retain the verified receipt and its associated extract under NOT-Q04.

All command successes propose HTTP 200, including exact replays. Scope requestId to authenticated actor and operation. Compare the bound target, business fields and file bytes on replay; return the original outcome only after reauthorization. Reuse of a request ID for different content returns 409. Independently deduplicate exact submissions by owned invoice, predecessor (if present), reported date, exact whole VND, reported reference and file bytes. Serialize on the owned invoice before lookup and insertion. A digest may index evidence comparisons. Compare the actual bytes before equating two submissions. A distinct submission can use the same reported reference. A submitted transfer reference or image digest alone cannot identify a bank receipt. Payload fields outside the declared request schema are invalid. A missing session yields 401 subject to the existing filter chain; an unsafe request may encounter CSRF rejection first. The shared error envelope carries safe code, message and details. The current production session, profile, CSRF and platform error codes keep their meanings.

- Submit one readable JPEG, PNG or PDF up to 5,242,880 bytes. Validate file signature and readable contents, including rejection of password-protected PDF. Use 400 for invalid contents or metadata, 413 for oversize and 415 for unsupported media. No staged file becomes publicly readable after a failed command. Preserve the original claim for same-invoice resubmission after rejection or withdrawal. Allow reporting a distinct transfer already sent after settlement.
- The student invoice detail returns issue/due dates, original lines, retained adjustments, permitted claim decisions, net confirmed posting history, debt and invoice-local credit. Order lines by retained source sequence then id, postings/adjustments by postedAt then id, and claims by submittedAt then id (ascending). Hide cross-owner correction links, including priorPostingId when it would identify private foreign history. If underlying adjusted balance is unavailable or incomplete, propose 503 on the authoritative balance call rather than fabricating a settled zero.
- Instructions use one effective snapshot. AVAILABLE returns matching readable destination, amount, reference and local PNG QR. TEXT_ONLY retains fields when the effective account version has no verified QR. DESTINATION_UNAVAILABLE and SETTLED preserve invoice access. No QR grant or account details authorize a payment. Finance supplies a bank-verified QR example for freeze. Account changes supply expectedCurrentVersionId (null for first setup), reason and effective instant. Reject stale/conflicting intervals with 409 and preserve prior versions.
- The staff queue returns pending claims only. Staff can read the submitted claim file under the staff operation. For confirm, either submit new independently verified fields and private bank extract in multipart, or reference an open verified exception in JSON. The target claim determines the single invoice. Verify claim state, actual bank fields, historical destination, active posting and available valid amount. Hold ambiguous or unclaimed receipts as exceptions. For a competing receipt on another invoice, leave the claim unresolved and return safe 409 without the credited owner/obligation. If the bank records a whole VND credit from a foreign transfer, post the actual credited VND. Reported foreign-only or fractional credit remains an exception. The bank extract is one private single-transaction PDF of at most 5,000,000 bytes, as confirmed above.
- Exceptions can record provisional observations when canonical identity or credited VND is missing. An unverified observation cannot be posted through existingProof. Finance can verify its facts against the canonical bank record before linking. A corrected command with an eligible target claim commits reversal + target posting together. Missing or ineligible target evidence preserves a valid reasoned source reversal in exceptions. A transient failure writing any eligible correction rolls back both sides. List open exceptions until resolved and retain closed exception history under NOT-Q04.

### Exception and effective destination outcomes

- Capture uncertainty explicitly with multipart POST `/api/finance/receipt-exceptions`. A foreign-only or fractional credit is represented by its evidenced currency and decimal amount. This operation returns HTTP 200 with an exception ID and leaves the ledger untouched. Clients must use it for proof that lacks an eligible whole VND credit. Confirm returns 400 for ill-formed input and 409 for well-formed but ineligible proof, with no posting or implicit exception creation. A valid correction can create a reversed exception through the correction command.
- JSON confirm with `exceptionId` requires an open, verified exception. Multipart confirm with `exceptionId` validates new evidence against the same locked open observation. Make the exception row, canonical identity or its reservation and the claim part of the reviewed global order. On success atomically bind the receipt, decide the Pending claim, post and close the exception. Preserve original evidence. On mismatch, unresolved proof or failure, leave the existing record open and unchanged. Replay with the same request ID returns the original response after authorization. A reversed receipt reuses the receipt identity and original reversal linkage on repost.
- Treat an evidenced `receivedAt` as an instant and compare it to the instruction interval. Verify its Vietnam date matches `receivedDate`. Without `receivedAt`, post only if the authorized instruction for the verified account has a single effective version throughout that whole Vietnam date. An intraday overlap or gap is unresolved until Finance supplies more precise evidence. Test before, at and after rotation, including an ambiguous date-only case.

## Page and wire examples

Use zero-based page, size 1–100 (default 20) and one allowlisted sort. Fetch in PostgreSQL. Default descending time is issuedAt for invoices, effectiveFrom for accounts, submittedAt for the pending queue and openedAt for exceptions. Append unsigned UUID ascending to a time sort, use id directly for explicit id sorts. Deep empty pages return truthful counts. Each ordinary call sees a fresh authorized read; clients reading page 1 after a new insertion may see a different cut. A pinned historical report uses F15's separate reference contract. Current cents, rounded values and Javascript numeric coercion cannot represent the exact contract: the proposed VND string fields use canonical integer decimal notation.

Example POST /api/me/payment-claims/10000000-0000-4000-8000-000000000001/withdraw with a valid session and CSRF pair:

```json
{"requestId":"20000000-0000-4000-8000-000000000001"}
```

Example POST /api/finance/payment-claims/10000000-0000-4000-8000-000000000001/confirm against an already verified unclaimed receipt:

```json
{"requestId":"30000000-0000-4000-8000-000000000001","exceptionId":"40000000-0000-4000-8000-000000000001"}
```

Example HTTP 200 instructions when the effective account version has no verified QR:

```json
{"success":true,"data":{"state":"TEXT_ONLY","fields":{"bank":"Synthetic Bank","beneficiary":"Test Dorm","accountNumber":"0007","invoiceReference":"INV-DEMO-1","suggestedVnd":"600000","currency":"VND"}},"message":null}
```

Example HTTP 200 empty collection:

```json
{"success":true,"data":{"items":[],"page":2,"size":20,"totalElements":1,"totalPages":1},"message":null}
```

Example HTTP 404 for either an unknown or a foreign student resource. The proposed feature error identifier is subject to freeze.

```json
{"success":false,"data":null,"error":{"code":"PAYMENT_RESOURCE_NOT_FOUND","message":"Resource not found.","details":[]}}
```

## Freeze and compatibility verification

Review all schemas and media/status mappings with the HTTP consumer, C, A for the catalog and the lead. Verify the real cookie filter order, request replay, multipart size accounting and prior endpoint contract tests. Compare generated OpenAPI against this candidate per operation. Verify bank samples, exact money boundaries, exception re-linking, role revocation and per-owner correction disclosure with synthetic data before delivery. Recording this candidate does not certify its routes as shipped.

## Resolve a payment notification to owned invoices

For a notice whose record type is `PAYMENT_ACTION`, pass its record reference to `GET /api/me/payment-actions/{actionId}/invoices`. The action ID is a UUID. The server uses the session cookie and `STUDENT_PAYMENT_OWN_READ` to identify the active approved student. This GET takes no request body or pagination parameters. Existing cookie and origin rules apply. The result is ordered by invoice ID and then effect for ties.

A successful response contains a data array such as `[{"invoiceId":"80000000-0000-4000-8000-000000000001","effect":"REVERSED"}]`. Open each permitted invoice through `GET /api/me/invoices/{id}`. A move can return both REVERSED and CREDITED when the same student owns both invoices. Different owners receive only their own leg. A reversal without a repost returns only REVERSED.

Malformed UUIDs return 400, missing authentication returns 401 and an ineligible subject receives 403. A foreign or unknown action returns the same 404. The contract also declares 500 and 503. This additive read preserves the existing notice payload and the existing invoice detail route. See `readMyPaymentActionInvoices` in the feature OpenAPI and the confirmation in `plan-gate.md`.
