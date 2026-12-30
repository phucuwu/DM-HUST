-- TRACE: US-S3-F22-003 AC-S3-F22-003-03
-- Read-only integrity checks after a load run (contract "Integrity checks after the run").
-- Each line prints PASS or FAIL with the offending count. Run with:
--   psql "$LOAD_DB_URL" -X -A -t -f qa/load/integrity.sql
-- The server-log check (ERROR lines = 0) is done on the application container's log, see qa/README.md.
\set ON_ERROR_STOP on
BEGIN READ ONLY;

-- 1. No room holds more reserving assignments (Allocated or CheckedIn) than its bed capacity on
--    any start date of an assignment (the dates where the count can change upward). Stays
--    [Jan 1, Jan 2] and [Jan 2, Jan 3] in a one-bed room overlap on Jan 2 (IntegritySqlIT).
WITH current_type AS (
  SELECT DISTINCT ON (a.room_id) a.room_id, cv.bed_capacity
  FROM room_type_association a
  JOIN room_type_capacity_version cv ON cv.id = a.capacity_version_id
  WHERE a.effective_from <= current_date
  ORDER BY a.room_id, a.effective_from DESC, a.created_at DESC
),
reserving AS (
  -- expected_end_date is the last day of the stay, inclusive: the reservation runs to 00:00 after it
  -- (ReservationInterval.ofStay, S2-F14). end_date here is therefore exclusive: the day after.
  SELECT id, room_id, start_date, coalesce(expected_end_date + 1, DATE '9999-12-31') AS end_date
  FROM room_assignment
  WHERE status IN ('ALLOCATED', 'CHECKED_IN')
),
days AS (
  SELECT DISTINCT room_id, start_date AS day FROM reserving
),
load_per_day AS (
  SELECT d.room_id, d.day, count(r.id) AS reserved
  FROM days d
  JOIN reserving r ON r.room_id = d.room_id AND r.start_date <= d.day AND r.end_date > d.day
  GROUP BY d.room_id, d.day
),
over AS (
  SELECT l.room_id FROM load_per_day l JOIN current_type t ON t.room_id = l.room_id
  WHERE l.reserved > t.bed_capacity
)
SELECT CASE WHEN count(*) = 0 THEN 'PASS' ELSE 'FAIL' END
       || ' capacity: rooms over bed capacity = ' || count(DISTINCT room_id)
FROM over;

-- 2. At most one application per (student, intake), withdrawn ones aside (the burst submits once
--    and repeats once, expecting 409; the database also has uq_application_active_per_intake).
SELECT CASE WHEN count(*) = 0 THEN 'PASS' ELSE 'FAIL' END
       || ' applications: (student, intake) pairs with more than one application = ' || count(*)
FROM (
  SELECT student_account_id, intake_id
  FROM accommodation_application
  WHERE status <> 'WITHDRAWN'
  GROUP BY student_account_id, intake_id
  HAVING count(*) > 1
) dup;

-- 3. At most one original invoice per (student, billing month).
SELECT CASE WHEN count(*) = 0 THEN 'PASS' ELSE 'FAIL' END
       || ' invoices: student-months with more than one original invoice = ' || count(*)
FROM (
  SELECT r.student_account_id, r.billing_month
  FROM finance_invoice i
  JOIN finance_month_result r ON r.id = i.month_result_id
  GROUP BY r.student_account_id, r.billing_month
  HAVING count(*) > 1
) dup;

-- 4. Counts for the report (not judged).
SELECT 'INFO accounts=' || (SELECT count(*) FROM user_account)
       || ' assignments=' || (SELECT count(*) FROM room_assignment)
       || ' applications=' || (SELECT count(*) FROM accommodation_application)
       || ' notices=' || (SELECT count(*) FROM notice)
       || ' invoices=' || (SELECT count(*) FROM finance_invoice);

ROLLBACK;
