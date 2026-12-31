# Contract: walkthrough record (PROPOSED)

File: `specs/021-s3-documentation/walkthroughs/<guide>-<yyyy-mm-dd>.md`. One per guide per walk. Proves AC-S3-F21-005-02 and 006-04. Status: PROPOSED (D-13).

```markdown
# Walkthrough: <student | staff> guide, <yyyy-mm-dd>

- Walker: <role letter>. Not an author of the guide: <yes>
- Commit: <sha> · Environment: <local | staging URL> · Data: fictitious demo data
- Accounts used: <demo account labels only, never passwords>

| Task | Role | Result | Failed step and observed screen | Fix (commit) |
| --- | --- | --- | --- | --- |
| SV-01 | Student | pass | | |
| CB-HM-03 | Housing Manager | fail | Step 4: button reads "Lưu" not "Cập nhật" | abc1234 |
```

Rules: the walker is never the author; a `fail` row is re-walked after the fix and a new row added; the record is never edited after the PR merges.
