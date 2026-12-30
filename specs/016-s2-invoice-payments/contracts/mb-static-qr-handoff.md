# MB Bank static receiving QR backend handoff

Revision 0.3.0 for the shared MB Bank QR. The requester relayed A, lead and consumer confirmation of the two-route scope and upload limits with ??? ch?t route v? gi?i h?n tr?n, tri?n khai ti?p?. The requester confirmed one shared MB Bank cashier QR and provided a reference photo. Use the photo as evidence of the expected behavior. Obtain a clean, authorized QR image from Finance for deployment and keep the reference photo and real destination details outside fixtures, migrations and product source. Source behavior is in [the invoice payments BSP](../../../backend/docs/ba/Business%20Process%20Specification/HUST_S2_Invoice_Payments_Business_Process_Specification_v0.1.md), §2.1 step 2 and BR-S2-PAY-02.

The requester said “dùng QR MB Bank nhé”, provided the photo with “lấy cái này làm mẫu nhé”, and confirmed the outstanding questions. These decisions settle the shared QR behavior. The confirmed upload uses the existing session and Finance instruction grant. This supersedes the earlier proposal to generate a distinct QR containing an invoice amount and reference, subject to review of the affected AC and OpenAPI changes in this slice.

## Proposed HTTP contract

| Operation | Request | Success and denial |
| --- | --- | --- |
| `PUT /api/finance/receiving-instructions/{versionId}/qr` | Multipart with one `qr` file and `requestId` UUID. Use the existing session cookie and CSRF header. Only active Finance Staff across buildings with `FINANCE_PAYMENT_INSTRUCTIONS` may associate the artifact. | `200` returns version ID and artifact metadata, including association time and the stored media type, always `image/png`. Exact request replay returns the original result. Use the existing protected error envelope for `400` unreadable or destination mismatch, `401` unauthenticated, `403` denied, `404` unknown version, `409` conflicting association or reused request ID with different input, `413` oversized, and `415` unsupported media. |
| `GET /api/me/invoices/{id}/transfer-instructions` | Existing approved student session, verified owned invoice and authoritative balance. Scope to the authenticated student, including former residents allowed under the existing invoice-read policy. | Keep the 0.2.0 states and scoped errors. `AVAILABLE` includes readable fields and `qrPngBase64` for the verified static artifact. `TEXT_ONLY` includes the same readable fields when no valid artifact is associated with the effective account version. `SETTLED` and `DESTINATION_UNAVAILABLE` omit destination fields and QR. Keep foreign and unknown invoice responses indistinguishable. |

The existing Finance GET and POST account history/rotation routes retain their 0.2.0 request and response contracts. Associate QR separately with an instruction version. Store the verified PNG bytes, recording time and actor linked to that immutable version. The request digest binds the original bytes for replay. Keep prior associations for history. Set one verified artifact per version. Correcting an association requires a new effective instruction version under the existing rotation rules, with an explicitly supplied artifact. No sample or previous artifact automatically becomes effective on rotation.

## Static payload and destination verification

The QR is the authorized MB Bank deposit destination. It contains **no invoice amount or invoice reference**. The server returns the current amount due and stable invoice reference as separate readable fields. The student enters those fields into their bank app. The amount and reference in the text are derived from the authoritative owned invoice snapshot. A posted partial payment updates the displayed amount due and preserves the reference. An existing QR remains identical across invoices while the same account version is effective.

Validate and decode the uploaded image before association. Require independently verified bank identifier and exact account number to match the linked version, including leading zeros. Compare the beneficiary when the bank payload supplies it. When omitted, the Finance operator verifies it against their bank record before upload. Reject an unrelated destination, undecodable symbols, multiple symbols, embedded amounts or embedded references. Confirm the MB payload profile and canonical bank identifier against Finance's authorized specimen before using the production artifact. Re-encode accepted images as PNG without including photo backgrounds or image metadata.

Approved upload bounds are one PNG or JPEG of at most 5 MiB and 20 million decoded pixels. Persist privately and deliver only with the current verified invoice-owner checks. Use no-store for the student response. Audit the actor, version ID, action and outcome while omitting the raw image and account data.

## Rollout evidence

- Decode Finance's authorized specimen and verify the destination against the effective version. Use synthetic MB-format fixtures in version control. Confirm the clean production artifact on an approved banking application before enabling student display.
- Verify that two owned invoices share the QR while their readable amounts and references differ. Verify that posting a partial receipt changes the shown amount only. Confirm the QR disappears when the invoice settles.
- Test before and at the account-version boundary, including a replacement account with no artifact. Reject an artifact tied to the wrong destination, one containing a preset amount or reference, and duplicate concurrent associations. Preserve the old artifact and effective history.
- Verify Finance-only upload, student ownership, type and size limits, idempotent replay, rollback on persistence failure and textual fallback when no valid artifact is available.
- Receipt matching still uses the verified destination and actual bank evidence, including when a student transfers using a saved older QR.

The parser uses the NAPAS static QR-to-account profile in [technical specification ?6.3.1](https://www.kiemtrabank.com/documents/QR_Format_T%26C_v1.5.2_EN_102022.pdf) and the [NAPAS247 service description](https://napas.com.vn/dich-vu-chuyen-tien-nhanh-napas-247). Verifying a new transfer or confirming payment still happens separately.
