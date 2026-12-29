# Approval record: C delegates the remaining S2-F15 work to A, 2026-12-29

**Type:** a delegation relayed by the user (A, the 2.03 and 2.08 owner) in chat on 2026-12-29. No question sheet was used. The user's message, verbatim:

> "Hiện tại việc của tôi gần như đã xong cho sp2, C có ủy quyền cho tôi làm các task trong @F15-remaining-tasks.md , hãy làm cho tôi"

**What it refers to.** `F15-remaining-tasks.md` is an untracked file at the repository root, titled "S2-F15 remaining work for C". It is dated by its baseline: `main` at `18306e92`, after PRs #161, #163, #164, #160 and #162. It lists C-owned S2-F15 (WBS 2.06, metering, billing and debt) work in five parts:
1. work C can start now;
2. work that needs another team, a reviewed contract or earlier C work;
3. a dependency handoff checklist;
4. offered HTTP routes still missing;
5. a source index.

**Reading the delegation.** It is recorded as C's delegation, relayed by the user, in the same way as the earlier delegations to A: record 07 L-2, record 22 D-2, C-3 and X-6. Nothing here is an AI agent's approval.

**Documents reviewed:** `main` at commit `f9bf06ca`; `specs/015-s2-metering-billing/` (`tasks.md`, `spec.md`, `plan.md`, `contracts/`); `F15-remaining-tasks.md` at the repository root.

**Numbering:** `27-` follows `26-approval-record-s2-f14.md`, the highest number on any remote branch on 2026-12-29.

## Effect

| Item | Effect |
| --- | --- |
| D-F15-1 | C delegates to A the C-owned S2-F15 tasks listed in `F15-remaining-tasks.md`. A does them in C's place, on `main` as it stands, through the usual one-PR-at-a-time flow. |
| Scope limit | The delegation moves the work, not other people's decisions. These stay with their owners, as `F15-remaining-tasks.md` itself states: the contract and design verdicts (G2, G4, G6, G9) and final contract acceptance with the responsible reviewers; D's and the housing owner's inputs (FC-2, FC-5, FC-6, C-09, C-10 integration); C-F16's claim and receipt records; the lead's and A's audit catalog and HTTP rollout decisions. Where a task needs one of these, A prepares the proposal or the C-side piece and asks the owner. |
| Section 2 | Items marked **Wait** in the file start only once their dependency is delivered or decided. D delivered C-09 (residency facts) in PR #233 after the file's baseline; A reconciles that before starting the parts of 2.1 that use it. |
| Schema | A new Finance changeset still needs a G6 verdict before it is written (constitution Principle II); a delegation does not replace it. |

## Source

The delegation exists only as the chat message above. `F15-remaining-tasks.md` is not committed. Its task list is the one in `specs/015-s2-metering-billing/tasks.md`, which it cites by task ID.
