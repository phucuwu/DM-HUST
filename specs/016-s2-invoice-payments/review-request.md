# F16 review request

Four decisions are needed before F16 goes into `main` in [PR #316](https://github.com/phucuwu/DM-HUST/pull/316).

**Status: working decision, 2026-12-31.** The requester chose to go ahead with all four proposals ([record](plan-gate.md#working-decision-on-the-review-request)). The code follows them. The people named below have not replied yet, and this is not their approval. Reply on the PR with the number and "agree", or say what to change. A reply is recorded in [plan-gate.md](plan-gate.md) with its author, date and commit.

| # | Question | Who decides | Proposal |
| --- | --- | --- | --- |
| 1 | How does F16 use the action table F15 already created? | Architect (G6), C-F16 | Extend it with three columns |
| 2 | Which student does a posting receipt name after a move? | C-F16, A | The first one, and nobody reads ownership from it |
| 3 | Is the lock order right? | Lead | Yes, as listed in the data model |
| 4 | Are the 18 operations final? | A, lead | Yes, OpenAPI 0.3.0 as it stands on the PR |

## 1. Extending the shared action table

F15's changelog 023 is applied on `main`, so its tables cannot be edited or created twice.

**Proposal.** Changelog 027 adds three columns to `finance_payment_posting_action`:

- `claim_id`, empty for an action without a claim;
- `reason`, required when a claim's posting is reversed or moved;
- `invoice_id`, computed by the database from the target or source invoice. It lets a foreign key prove that the claim belongs to that invoice.

**Alternative.** A separate F16 table with one row per action. It leaves F15's table alone, but the database could then no longer check the claim against the invoice without copying the invoice ID. Not proposed.

**If you disagree,** say so before the merge. Afterwards the columns can only be changed by a new changeset.

## 2. The student on a posting receipt

`finance_payment_receipt.student_account_id` is required and cannot change. Finance can move a receipt from one student's invoice to another's.

**Proposal.** The row keeps the student of the first confirmed claim. Every F16 read finds the owner through the invoice, so the moved money shows for the right student and only for them. F15's `ManagePaymentActionHandler` reads the column only to choose which rows to lock.

**Alternative.** Make the column optional and stop filling it. This needs a change to F15's contract. Not proposed now.

**A condition for later work:** no report or screen may use this column as the owner.

## 3. Lock order

**Proposal.** Accept the nine steps in [the lock schedule](data-model.md#lock-schedule). They follow constitution V: account, student, `finance_request`, then the Finance rows, then the publication fence.

Writing this request turned up one break in that order, now fixed. Posting a receipt that a colleague had registered took a lock on the colleague's account at the very end, which could deadlock. `ReceiptVerificationIT#postsAColleaguesRetainedReceiptWithoutWaitingForTheirAccount` failed before the fix and passes after it.

## 4. The 18 operations

Each operation has a confirmation in [plan-gate.md](plan-gate.md), relayed by the requester. Most do not name a commit, and the one for the four bank receipt operations has no date.

**Proposal.** Confirm [OpenAPI 0.3.0](contracts/openapi.proposed.json) once, as it stands at the head of PR #316. The tests compare the routes, permissions, parameters, response codes and response fields of all 18 operations with the running service. They do not compare multipart fields, patterns or limits.

A later check corrected three points. `registerReceiptException` now declares the 404 it returns for an unknown claim. `confirmReceipt` now returns the 503 it declares, and lock contention on both posting operations is 409 `CONCURRENT_RETRY`, as everywhere else. `bank` and `accountNumber` are limited to 255 characters, because they form a unique key.

## After the replies

1. The replies are recorded, and T002, T003 and T037 are ticked.
2. CI runs on the final commit. That is the evidence for T035 and T036.
3. PR #316 is merged once the feature's owner agrees. It contains the earlier F16 PRs, which can then be closed. Merging deploys to production.

The production QR image is not part of this review. Finance still has to supply it and check it in a banking app before students see it.
