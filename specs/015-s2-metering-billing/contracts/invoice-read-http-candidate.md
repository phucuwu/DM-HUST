# Retained invoice detail and collection read candidate

The existing Finance invoice controller now offers GET `/api/finance/invoices`
and GET `/api/finance/invoices/{invoiceId}` alongside adjustment history. Both
existing `dms.finance.reference-api.enabled` and
`dms.finance.adjustment-read-api.enabled` properties are required; their default
remains disabled. This extends that candidate's read surface and requires consumer
review before production activation. No new permission is introduced.

FINANCE_INVOICE_READ authorization precedes parsing and reference acquisition.
The collection accepts the offered studentAccountId, first-of-month billingMonth,
page/size, issuedAt asc/desc and id asc/desc filters. Nonunique ordering ties by
unsigned UUID ascending. Detail has no collection filters. Unknown invoice or
invoice not yet published at the chosen cut returns safe 404.

referenceId resolves the current actor's existing FinancialReference; a different
actor cannot reuse it. asOf and referenceId are mutually exclusive. asOf or an
omitted reference captures a standalone interactive reference using the existing
fresh authorization and immutable request/reference transaction. Internal A
snapshot ports remain pure and never call this HTTP reference command.

One SQL snapshot reads the canonical PostedBalanceSql invoice/event/adjustment
reconciliation, exact collection count/page and immutable original lines. Posted
amounts never use an independent current query. The DTO preserves original issue,
due date, original amount, exact typed retained calculation/source references and
financial reference. Unknown/malformed retained formats fail safely with 500;
raw JSON/private evidence is never returned or reconstructed. A missing ledger
history returns complete=false, null authoritative totals, safe reasons and
separate known adjustments/receipts. Unreconciled source corruption never becomes
zero debt. The line sourceRevision is the immutable original basis revision UUID;
the invoice revision identifies the captured ledger revision.

The SQL repository and read handler require no external residency/housing/F16
producer. These reads do not deliver source recomputation, prepare/issue HTTP,
receipt posting, production Finance migrations or original whole-AC approval.

Validation: ReadInvoiceHandlerTest exercises early authorization, selector
validation and missing-detail versus empty-page semantics. FinanceInvoiceReadHttpIT
uses real sessions and PostgreSQL Finance sources to check typed retained amounts,
all sorts and deep pages, original replay at a fixed cut after real adjustment,
missing history, corrupt basis, role revocation/reference ownership, offered
OpenAPI and safe errors. CI on the actual commit must execute these PostgreSQL
tests; no local Docker execution is claimed.
