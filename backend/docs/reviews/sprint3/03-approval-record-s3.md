# Approval record: Heroku is the only staging environment, 2026-12-31

**Type:** decision relayed by the user (A, owner of WBS 3.05 under [record S3-01](01-approval-record-s3.md)) in chat on 2026-12-31. It replaces the hosting platform chosen in S3-01 and in Q-01, Q-02, Q-06, Q-08 and Q-11 of the S3-F23 sheet in [record S3-02](02-approval-record-s3.md).

The user asked, verbatim:

> "tại sao phải dựng staging trong khi đã có deploy lên heroku"

("Why build a staging environment when we already deploy to Heroku?"). The agent proposed to use the Heroku app as staging and to drop Render and Neon, and asked three things. The user's reply, verbatim:

> "1. đồng ý 2. ko 3. gói free mặc định"

| # | Asked | Answer |
| --- | --- | --- |
| 1 | Use Heroku as staging and drop Render + Neon? | "đồng ý" (agreed) |
| 2 | Does the Heroku app hold real people's data? | "ko" (no) |
| 3 | Which dyno plan does the app use? | "gói free mặc định" (the default free plan) |

Nothing here is an AI agent's approval: the proposal was written by an agent, and the decision is A's.

## Effect

- **Platform:** the Heroku app `dm-hust` (`https://dm-hust-fef89ae08599.herokuapp.com`) is the staging environment of S3-F23. Render and Neon are not used. A has no Render or Neon account to create.
- **Demo data:** may be loaded into the Heroku app, because it holds no real people's data.
- **Unchanged:** the other S3-F23 answers of S3-02 (Q-03 to Q-05, Q-07, Q-09, Q-10, Q-12, Q-13) and the 19 accepted acceptance criteria. Only AC-S3-F23-006-01 is reworded: it names Heroku instead of Render and Neon.

## Open points

These are facts to check, not decisions made here.

1. **Dyno plan.** The app is not on a free plan. Read with the Heroku CLI on 2026-12-31: one **Basic** web dyno (USD 7 a month, does not sleep) and Heroku Postgres **Essential-0** (up to USD 5 a month). Heroku's pricing page listed no free dyno plan that day. The plan fits "online 24/7"; AC-S3-F23-004-01 and AC-S3-F23-004-02 stay unproven until the monitor has measured them.
2. **AC-S3-F23-001-03** ("the previously running release keeps serving requests"). A Basic dyno has no preboot, so Heroku stops the old release when it starts the new one. The pipeline rolls a failed release back by itself, which leaves an interruption between the failure and the rollback. The criterion as written is therefore not fully met on this plan. A decides later whether to accept the interruption or pay for a Standard dyno with preboot.
