# Approval record: Sprint 3 work assigned to A, and how it is run, 2026-12-30

**Type:** an assignment and decisions relayed by the user (A) in chat on 2026-12-30. No question sheet was used. This is the first record of Sprint 3; Sprint 3 records are numbered in this folder.

**The request**, verbatim:

> "bây giờ sẽ chuyển sang sp3, hãy phân chia công việc cho subagent, thực hiện vòng lặp gọi các tool speckit để hoạt thành các công việc của sp3"

("now move to Sprint 3; split the work across subagents and run the speckit loop to complete the Sprint 3 work").

**Decisions.** The agent put four questions to the user in chat. The answers, verbatim:

| Question | Answer |
| --- | --- |
| Which Sprint 3 items does A own? No Sprint 3 role decision exists in the repository. | "Cả 5 hạng mục (Recommended)": 3.01 to 3.05 are assigned or delegated to A. |
| 3.05 staging platform? The agent creates no accounts or secrets. | "Render + Neon (Recommended)": the `shared-dev` design of Sprint 1. Agents write configuration and workflows; A creates the accounts and sets the secrets in the dashboards. |
| How is the speckit loop run, given that agents may not approve their own specs (constitution §IX)? | "Dừng ở phiếu hỏi (Recommended)": each item runs specify, clarify, plan, tasks and analyze, collects its questions in an ask sheet and stops. Implementation starts after A answers. Purely technical parts that change no business behaviour may proceed. |
| Sprint 2 is not closed. Run Sprint 3 in parallel or wait? | "Song song (Recommended)". |

**Source of the items:** `backend/docs/DMS_3_Sprint_Agile_Plan(Agile Sprint Plan).csv`, level-2 rows under "Sprint 3: Maintenance Operations + Release Candidate".

## Sprint 3 features

| WBS | Item (plan) | Feature | Spec directory |
| --- | --- | --- | --- |
| 3.01 | Code Review & Refactoring | S3-F19 | `specs/019-s3-code-review-refactor/` |
| 3.02 | Bug/Defect Fixing & UI Polish | S3-F20 | `specs/020-s3-defects-ui-polish/` |
| 3.03 | Write technical, business docs, user guides | S3-F21 | `specs/021-s3-documentation/` |
| 3.04 | System test and Acceptance test | S3-F22 | `specs/022-s3-system-acceptance-test/` |
| 3.05 | Deploy to staging environment | S3-F23 | `specs/023-s3-staging-deploy/` |

## Effect

- A owns 3.01 to 3.05. This assignment says nothing about other members' Sprint 3 work.
- The traceability checker accepts `US-S3-…`, `AC-S3-…` and `TC-S3-…` IDs from this change on. Sprint 1 and 2 formats are unchanged, and Sprint 4 IDs stay rejected.
- No spec, AC or gate is approved here. Each feature's spec stays draft until A answers its ask sheet and the answers are recorded.
