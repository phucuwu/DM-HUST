-- Only executed inside the launcher's new PostgreSQL container, in one transaction.
CREATE TEMP TABLE people ON COMMIT DROP AS
SELECT n, gen_random_uuid() AS id FROM config, generate_series(1, students) n;

-- A separate account for each caller avoids serializing all logins on one staff row.
INSERT INTO user_account (id, login_email, classification, full_name, password_hash,
                          must_change_password, created_at, updated_at, version)
SELECT gen_random_uuid(), split_part(login_email, '@', 1) || n || '@example.test', 'STAFF',
       full_name, password_hash, false, now(), now(), 0
FROM user_account, config, generate_series(1, users) n WHERE classification='STAFF';
INSERT INTO account_role (account_id, role_code, classification, assigned_at)
SELECT copy.id, r.role_code, 'STAFF', now()
FROM user_account copy JOIN user_account original
  ON regexp_replace(copy.login_email, '[0-9]+@', '@') = original.login_email
JOIN account_role r ON r.account_id = original.id WHERE copy.id <> original.id;
-- The UI shows profile review to managers, while the API grants it to accommodation staff.
INSERT INTO account_role (account_id, role_code, classification, assigned_at)
SELECT manager, 'ACCOMMODATION_STAFF', 'STAFF', now() FROM config;

INSERT INTO user_account (id, login_email, classification, password_hash, must_change_password,
                          created_at, updated_at, version)
SELECT id, 'student' || n || '@example.test', 'STUDENT', hash, false, now(), now(), 0 FROM people, config
UNION ALL
SELECT gen_random_uuid(), 'pending' || n || '@example.test', 'STUDENT', hash, false, now(), now(), 0
FROM config, generate_series(1, users) n;

INSERT INTO account_role (account_id, role_code, classification, assigned_at)
SELECT id, 'STUDENT', 'STUDENT', now() FROM user_account WHERE classification='STUDENT';

INSERT INTO student (account_id, student_id, full_name, full_name_search, phone, faculty,
                     academic_program, enrollment_status, gender, profile_status, submitted_at,
                     reviewed_at, reviewed_by, reviewed_by_role, created_at, created_by, updated_at,
                     updated_by, version)
SELECT id, 'P' || lpad(n::text, 7, '0'), 'Nguyen Van Perf ' || n, 'nguyen van perf ' || n,
       '09' || lpad(n::text, 8, '0'), 'Faculty ' || (n % 20), 'Program', 'STUDYING', 'MALE',
       'APPROVED', now(), now(), manager, 'HOUSING_MANAGER', now(), id, now(), id, 0
FROM people, config;

INSERT INTO intake (id, name, opens_at, closes_at, stay_start, stay_end, review_deadline,
                    allocation_closes_at, eligibility_text, ranking_policy, published_at,
                    published_by, created_at, created_by, version)
SELECT gen_random_uuid(), 'Benchmark intake', now() - interval '1 day', now() + interval '10 days',
       current_date + 180, current_date + 300, now() + interval '17 days', now() + interval '31 days',
       'Students', 'S2-APP-V1', now() - interval '2 days', staff, now() - interval '3 days', staff, 0
FROM config;

INSERT INTO building (id, code, address, floor_count, status, created_at, updated_at)
SELECT gen_random_uuid(), 'BLD' || n, 'Campus', 10, 'ACTIVE', now(), now() FROM generate_series(1,10) n;
INSERT INTO room_type (id, name, status, created_at, updated_at)
VALUES (gen_random_uuid(), 'Benchmark quad', 'ACTIVE', now(), now());
INSERT INTO room_type_capacity_version (id, room_type_id, version_number, bed_capacity, created_at)
SELECT gen_random_uuid(), id, 1, 4, now() FROM room_type;
INSERT INTO room_type_rent_price (id, room_type_id, monthly_rent, effective_from, created_at)
SELECT gen_random_uuid(), id, 500000, current_date - 365, now() FROM room_type;

CREATE TEMP TABLE sample ON COMMIT DROP AS
SELECT n, id AS student, gen_random_uuid() AS room, gen_random_uuid() AS result,
       gen_random_uuid() AS revision, gen_random_uuid() AS invoice
FROM people WHERE n <= 1000;
INSERT INTO room (id, building_id, floor, room_number, status, created_at, updated_at)
SELECT room, b.id, (1 + (n-1)/100)::text, 'R' || n, 'AVAILABLE', now(), now()
FROM sample JOIN building b ON b.code='BLD' || (1 + n % 10);
INSERT INTO room_type_association (id, room_id, room_type_id, capacity_version_id, effective_from, created_at)
SELECT gen_random_uuid(), room, room_type_id, id, current_date - 365, now()
FROM sample, room_type_capacity_version;
INSERT INTO room_assignment (id, room_id, student_account_id, status, start_date, expected_end_date, created_at, updated_at)
SELECT gen_random_uuid(), room, student, 'ALLOCATED', current_date + 7, current_date + 90, now(), now()
FROM sample;

-- The dashboard reads the separate demo schema. Keep its four edge cases.
INSERT INTO occupancy_demo.room
SELECT n+4, 'BLD' || (1 + n % 10), 1 + (n-1)/100, 'R' || n, 'Available', true, true FROM sample;
INSERT INTO occupancy_demo.association SELECT n+4, now() - interval '365 days', 2 FROM sample;
INSERT INTO occupancy_demo.stay
SELECT n+7, n+4, now() - interval '10 days', current_date + 30, now() - interval '9 days', NULL, NULL
FROM sample;

INSERT INTO notice (id, recipient_account_id, source, source_event_id, kind, record_type,
                    record_ref, owning_team, outcome_recorded_at, created_at)
SELECT gen_random_uuid(), id, 'APPLICATION', 'bench-' || n, 'APPLICATION_APPROVED', 'APPLICATION',
       'APP-' || n, 'ACCOMMODATION', now(), now() FROM people;

INSERT INTO finance_meter (id, utility, unit, register_identity, normalized_identity, register_limit, revision)
SELECT gen_random_uuid(), 'WATER', 'm3', 'water-' || n, 'water-' || n, 100000, 0 FROM sample;

-- One issued month, a rent line and an ORIGINAL posting per invoice.
INSERT INTO finance_month_result (id, student_account_id, billing_month, revision, state, current_revision_id)
SELECT result, student, date '2025-01-01', 1, 'ISSUED', revision FROM sample;
INSERT INTO finance_month_result_revision (id, result_id, revision, state, basis_json,
                                           source_coverage_json, recorded_at, actor_id)
SELECT revision, result, 1, 'ISSUED', '{}', '{}', now() - interval '1 day', student FROM sample;
INSERT INTO finance_invoice (id, month_result_id, reference, issued_at, due_date, original_total,
                             basis_revision, issued_ledger_revision)
SELECT invoice, result, 'INV-' || invoice, now() - interval '1 day', current_date + 7, 500000, revision, 1
FROM sample;
INSERT INTO finance_invoice_line (id, invoice_id, room_id, room_type_id, service_month, kind, nights,
                                  month_days, quantity, exact_basis, rounded_amount, rounding_rule_version,
                                  assignment_revision, rent_revision, basis_refs_json)
SELECT gen_random_uuid(), invoice, room, id, date '2025-01-01', 'RENT', 31, 31, 31,
       jsonb_build_object('version','F15-LINE-CALCULATION-v1','roomId',room,'roomTypeId',id,
         'serviceMonth','2025-01-01','kind','RENT','calculation',
         '{"periodStart":"2024-12-31T17:00:00Z","periodEnd":"2025-01-31T17:00:00Z",
           "unit":"resident-night","quantity":"31","unitRateVnd":"500000",
           "residentBillableNights":31,"actualMonthDays":31,"roomBillableNights":null,
           "roomConsumption":null,"roundedRoomChargeVnd":null,
           "exactAmountVnd":{"numerator":"500000","denominator":"1"},
           "roundingAdjustmentVnd":"0","roundingRuleVersion":"S2-F15-VND-HALFUP-LR-UUID-BYTE-V1"}'::jsonb),
       500000, 'S2-F15-VND-HALFUP-LR-UUID-BYTE-V1', 'benchmark', 'benchmark',
       jsonb_build_object('version','F15-LINE-SOURCE-REFERENCES-v1','sourceReferences',
         jsonb_build_array(jsonb_build_object('kind','RESIDENCY','resourceId',room,'revision','benchmark')))
FROM sample, room_type;
INSERT INTO finance_ledger_event (id, invoice_id, kind, signed_amount, source_id, actor_id,
                                  ledger_revision, event_ordinal, posted_at)
SELECT gen_random_uuid(), invoice, 'ORIGINAL', 500000, invoice, student, 1, n-1, now() - interval '1 day'
FROM sample;
UPDATE finance_publication_fence SET ledger_revision=1, last_posted_at=now() - interval '1 day' WHERE id=1;
