#!/usr/bin/env python3
"""Deterministic load-test seed for S3-F22 (research R-07; tasks T022, T023).

Writes one SQL file, in one transaction, for ``psql`` against a throwaway ``*_load``
database at the release-candidate schema:

* buildings, a 4-bed room type with its capacity and rent versions, and rooms, enough
  for one bed per student (6 buildings, 750 rooms at the default 3,000 students);
* ``--students`` Active Student accounts with approved profiles (enrollment STUDYING),
  e-mails ``load-student-NNNNN@example.invalid``;
* ``--staff-finance`` and ``--staff-accommodation`` staff accounts with their roles, the
  accommodation staff with every seeded building in their scope;
* one CheckedIn room assignment (with its open residency stay) per student, never more
  students in a room than its capacity;
* 10 notices per student, all ``ROOM_ALLOCATED`` notices of the student's own assignment;
* one published intake open now, for the ``intake-burst`` run.

Not seeded: invoices, readings and payment data (BLOCKED by S2-F16; see README.md).

Every account gets the one Argon2id hash read from ``--password-hash-file``; the
generator never sees a password. Times are SQL expressions relative to the database's
``now()`` at load time (one transaction, so one instant), so the same arguments give byte-identical output.

The SQL starts with a guard that aborts unless ``current_database()`` ends in ``_load``
and ``user_account`` holds no account other than the bootstrap administrator. Only the
schema integration test (``LoadSeedSchemaIT``) leaves it out, with ``--skip-db-guard``.

Python 3 standard library only.
"""

from __future__ import annotations

import argparse
import math
import random
import sys
import uuid
from dataclasses import dataclass, field

DEFAULT_SEED = 20261230
BEDS_PER_ROOM = 4
ROOMS_PER_BUILDING = 125
ROOMS_PER_FLOOR = 25
NOTICES_PER_STUDENT = 10
MONTHLY_RENT = 600_000
DOMAIN = "example.invalid"
ROW_CHUNK = 500

GIVEN = [
    "An", "Binh", "Chi", "Dung", "Giang", "Ha", "Hai", "Hanh", "Hieu", "Hoa", "Hung",
    "Huong", "Khanh", "Lan", "Linh", "Long", "Mai", "Minh", "Nam", "Ngoc", "Nhung",
    "Phong", "Phuong", "Quan", "Quynh", "Son", "Tam", "Thanh", "Thao", "Trang", "Trung",
    "Tuan", "Vy", "Yen",
]
MIDDLE = ["Van", "Thi", "Duc", "Minh", "Ngoc", "Thu", "Quoc", "Hoang", "Gia", "Bao"]
FAMILY = [
    "Nguyen", "Tran", "Le", "Pham", "Hoang", "Huynh", "Phan", "Vu", "Vo", "Dang",
    "Bui", "Do", "Ho", "Ngo", "Duong", "Ly",
]
FACULTIES = [
    "Information Technology", "Electrical Engineering", "Mechanical Engineering",
    "Chemical Engineering", "Economics and Management", "Applied Mathematics",
]
GENDERS = ["MALE", "FEMALE"]

# now() is the transaction's start time, so every row of the one transaction sees the same
# instant; the business date is taken in Vietnam time.
NOW = "now()"
TODAY = "(now() AT TIME ZONE 'Asia/Ho_Chi_Minh')::date"


def vn_midnight(date_expr: str) -> str:
    """Start of a Vietnam business day as timestamptz."""
    return f"(({date_expr})::timestamp AT TIME ZONE 'Asia/Ho_Chi_Minh')"


@dataclass
class Seed:
    """Generated rows by table, in insert order."""

    tables: list[tuple[str, list[str], list[list[str]]]] = field(default_factory=list)

    def add(self, table: str, columns: list[str], rows: list[list[str]]) -> None:
        self.tables.append((table, columns, rows))

    def count(self, table: str) -> int:
        return sum(len(rows) for name, _, rows in self.tables if name == table)


def q(text: str) -> str:
    """A SQL string literal."""
    return "'" + text.replace("'", "''") + "'"


def read_hash(path: str) -> str:
    with open(path, encoding="utf-8") as handle:
        lines = [line.strip() for line in handle.read().splitlines() if line.strip()]
    if len(lines) != 1:
        raise SystemExit("--password-hash-file must hold exactly one line: an Argon2id hash")
    value = lines[0]
    if not (value.startswith("{argon2}") or value.startswith("$argon2id$")):
        raise SystemExit(
            "--password-hash-file does not hold an Argon2id hash produced by the application"
            " (expected '{argon2}...'); never pass a password"
        )
    if "$argon2id$" not in value or any(ch.isspace() for ch in value) or len(value) > 255:
        raise SystemExit("--password-hash-file does not hold a valid Argon2id hash")
    return value


class Ids:
    """Deterministic UUIDs: uuid5 of a namespace derived from the seed."""

    def __init__(self, seed: int) -> None:
        self.namespace = uuid.uuid5(uuid.NAMESPACE_URL, f"dm-hust:s3-f22:load-seed:{seed}")

    def __call__(self, *parts: object) -> str:
        return str(uuid.uuid5(self.namespace, ":".join(str(p) for p in parts)))


def build(args: argparse.Namespace, password_hash: str) -> Seed:
    rng = random.Random(args.seed)
    ids = Ids(args.seed)
    seed = Seed()
    hash_literal = q(password_hash)

    students = args.students
    rooms = math.ceil(students / BEDS_PER_ROOM)
    buildings = max(1, math.ceil(rooms / ROOMS_PER_BUILDING))
    floors = math.ceil(ROOMS_PER_BUILDING / ROOMS_PER_FLOOR)

    # Staff accounts and roles ----------------------------------------------------------------
    staff_rows: list[list[str]] = []
    role_rows: list[list[str]] = []
    finance = [ids("finance", n) for n in range(1, args.staff_finance + 1)]
    accommodation = [ids("accommodation", n) for n in range(1, args.staff_accommodation + 1)]
    for kind, role, accounts in (
        ("finance", "FINANCE_STAFF", finance),
        ("accommodation", "ACCOMMODATION_STAFF", accommodation),
    ):
        for n, account in enumerate(accounts, start=1):
            name = f"Load {kind.capitalize()} Staff {n:02d}"
            staff_rows.append([
                q(account), q(f"load-{kind}-{n:02d}@{DOMAIN}"), "'STAFF'", q(name),
                hash_literal, "false", NOW, NOW, "0",
            ])
            role_rows.append([q(account), q(role), "'STAFF'", NOW])
    seed.add(
        "user_account",
        ["id", "login_email", "classification", "full_name", "password_hash", "must_change_password", "created_at", "updated_at", "version"],
        staff_rows,
    )
    reviewer = accommodation[0] if accommodation else None

    # Housing -----------------------------------------------------------------------------
    building_ids = [ids("building", b) for b in range(1, buildings + 1)]
    seed.add(
        "building",
        ["id", "code", "address", "floor_count", "status", "created_at", "updated_at"],
        [[q(b), q(f"LOAD{n:02d}"), q(f"{n} Dai Co Viet, Ha Noi"), str(floors), "'ACTIVE'",
          NOW, NOW] for n, b in enumerate(building_ids, start=1)],
    )
    room_type = ids("room-type")
    capacity_version = ids("room-type", "capacity", 1)
    seed.add("room_type", ["id", "name", "status", "created_at", "updated_at"],
             [[q(room_type), q(f"Load {BEDS_PER_ROOM}-bed {args.seed}"), "'ACTIVE'", NOW, NOW]])
    seed.add(
        "room_type_capacity_version",
        ["id", "room_type_id", "version_number", "bed_capacity", "created_at"],
        [[q(capacity_version), q(room_type), "1", str(BEDS_PER_ROOM), NOW]],
    )
    seed.add(
        "room_type_rent_price",
        ["id", "room_type_id", "monthly_rent", "effective_from", "created_at"],
        [[q(ids("room-type", "rent", 1)), q(room_type), str(MONTHLY_RENT), f"{TODAY} - 365",
          NOW]],
    )
    room_ids: list[str] = []
    room_rows: list[list[str]] = []
    association_rows: list[list[str]] = []
    for r in range(rooms):
        building = building_ids[r // ROOMS_PER_BUILDING]
        index = r % ROOMS_PER_BUILDING
        floor = index // ROOMS_PER_FLOOR + 1
        number = f"{floor}{index % ROOMS_PER_FLOOR + 1:02d}"
        room = ids("room", r + 1)
        room_ids.append(room)
        room_rows.append([q(room), q(building), q(str(floor)), q(number), "'AVAILABLE'", NOW,
                          NOW])
        association_rows.append([q(ids("room", r + 1, "type")), q(room), q(room_type),
                                 q(capacity_version), f"{TODAY} - 365", NOW])
    seed.add("room",
             ["id", "building_id", "floor", "room_number", "status", "created_at", "updated_at"],
             room_rows)
    seed.add(
        "room_type_association",
        ["id", "room_id", "room_type_id", "capacity_version_id", "effective_from",
         "created_at"],
        association_rows,
    )
    # As one building change by StaffScopeWriteRepositoryAdapter leaves it: the scope row, then its
    # assignments, with revision and version advanced once.
    seed.add(
        "staff_scope",
        ["account_id", "revision", "version"],
        [[q(a), "1", "1"] for a in accommodation],
    )
    seed.add(
        "staff_building_assignment",
        ["id", "account_id", "building_id", "assigned_at", "assigned_by"],
        [[q(ids("scope", a, b)), q(a), q(b), NOW,
          q(accommodation[1] if a == accommodation[0] and len(accommodation) > 1
            else accommodation[0])]
         for a in accommodation for b in building_ids],
    )
    seed.add(
        "account_role",
        ["account_id", "role_code", "classification", "assigned_at"],
        role_rows,
    )

    # Students ------------------------------------------------------------------------------
    account_rows: list[list[str]] = []
    student_role_rows: list[list[str]] = []
    profile_rows: list[list[str]] = []
    stay_rows: list[list[str]] = []
    assignment_rows: list[list[str]] = []
    notice_rows: list[list[str]] = []
    start = f"{TODAY} - 30"
    end = f"{TODAY} + 150"
    arrival = f"({vn_midnight(start)} + interval '10 hours')"
    for n in range(1, students + 1):
        account = ids("student", n)
        given, middle, family = rng.choice(GIVEN), rng.choice(MIDDLE), rng.choice(FAMILY)
        full_name = f"{family} {middle} {given}"
        account_rows.append([
            q(account), q(f"load-student-{n:05d}@{DOMAIN}"), "'STUDENT'", hash_literal,
            "false", NOW, NOW, "0",
        ])
        student_role_rows.append([q(account), "'STUDENT'", "'STUDENT'", NOW])
        profile_rows.append([
            q(account), q(f"L{args.seed % 100:02d}{n:06d}"), q(full_name),
            q(full_name.lower()), q(rng.choice(FACULTIES)), "'STUDYING'",
            q(rng.choice(GENDERS)), "'APPROVED'", f"{NOW} - interval '60 days'",
            f"{NOW} - interval '59 days'", q(reviewer) if reviewer else "NULL",
            "'ACCOMMODATION_STAFF'" if reviewer else "NULL", NOW, NOW,
        ])
        stay = ids("stay", n)
        assignment = ids("assignment", n)
        room = room_ids[(n - 1) // BEDS_PER_ROOM]
        stay_rows.append([q(stay), q(account), "'OPEN'", arrival, NOW, NOW])
        assignment_rows.append([
            q(assignment), q(room), q(account), "'CHECKED_IN'", start, end,
            vn_midnight(start), vn_midnight(f"{end} + 1"), q(stay), arrival, NOW, NOW,
        ])
        for k in range(1, NOTICES_PER_STUDENT + 1):
            created = f"({NOW} - interval '{NOTICES_PER_STUDENT + 1 - k} days')"
            read_at = f"({created} + interval '1 hour')" if k <= 6 else "NULL"
            notice_rows.append([
                q(ids("notice", n, k)), q(account), "'RESIDENCY'",
                q(f"load-seed-{args.seed}-{n:05d}-{k:02d}"), "'ROOM_ALLOCATED'",
                "'ASSIGNMENT'", q(assignment), "'ACCOMMODATION'", created, created, read_at,
            ])
    seed.add(
        "user_account",
        ["id", "login_email", "classification", "password_hash", "must_change_password",
         "created_at", "updated_at", "version"],
        account_rows,
    )
    seed.add("account_role", ["account_id", "role_code", "classification", "assigned_at"],
             student_role_rows)
    seed.add(
        "student",
        ["account_id", "student_id", "full_name", "full_name_search", "faculty",
         "enrollment_status", "gender", "profile_status", "submitted_at", "reviewed_at",
         "reviewed_by", "reviewed_by_role", "created_at", "updated_at"],
        profile_rows,
    )
    seed.add(
        "residency_stay",
        ["id", "student_account_id", "status", "opened_at", "created_at", "updated_at"],
        stay_rows,
    )
    seed.add(
        "room_assignment",
        ["id", "room_id", "student_account_id", "status", "start_date", "expected_end_date",
         "effective_start_at", "reserved_until", "stay_id", "checked_in_at", "created_at",
         "updated_at"],
        assignment_rows,
    )
    seed.add(
        "notice",
        ["id", "recipient_account_id", "source", "source_event_id", "kind", "record_type",
         "record_ref", "owning_team", "outcome_recorded_at", "created_at", "read_at"],
        notice_rows,
    )

    # Intake open now ---------------------------------------------------------------------
    creator = reviewer
    seed.add(
        "intake",
        ["id", "name", "opens_at", "closes_at", "stay_start", "stay_end", "review_deadline",
         "allocation_closes_at", "eligibility_text", "ranking_policy", "published_at",
         "published_by", "created_at", "created_by", "version"],
        [[q(ids("intake")), q(f"Load intake {args.seed}"), f"{NOW} - interval '1 day'",
          f"{NOW} + interval '7 days'", f"{TODAY} + 180", f"{TODAY} + 330",
          f"{NOW} + interval '14 days'", f"{NOW} + interval '28 days'",
          "'Sinh vien dang hoc'", "'S2-APP-V1'", f"{NOW} - interval '2 days'",
          q(creator) if creator else "NULL", f"{NOW} - interval '3 days'",
          q(creator) if creator else "NULL", "0"]]
        if creator else [],
    )
    return seed


GUARD = """DO $guard$
BEGIN
  IF right(current_database(), 5) <> '_load' THEN
    RAISE EXCEPTION 'load seed refused: database % does not end in _load', current_database();
  END IF;
  IF EXISTS (SELECT 1 FROM user_account a
             WHERE NOT EXISTS (SELECT 1 FROM system_bootstrap b WHERE b.account_id = a.id)) THEN
    RAISE EXCEPTION 'load seed refused: user_account holds accounts other than the bootstrap administrator';
  END IF;
END
$guard$;
"""


def render(seed: Seed, args: argparse.Namespace) -> str:
    out: list[str] = []
    out.append("-- S3-F22 load-test seed (qa/seed/generate_seed.py). Throwaway *_load databases only.")
    out.append(
        f"-- seed={args.seed} students={args.students} staff_finance={args.staff_finance}"
        f" staff_accommodation={args.staff_accommodation}"
        f" guard={'OFF' if args.skip_db_guard else 'ON'}"
    )
    out.append("-- Not seeded: invoices, readings, payments (BLOCKED by S2-F16; qa/seed/README.md).")
    out.append("BEGIN;")
    out.append("")
    if not args.skip_db_guard:
        out.append(GUARD)
    for table, columns, rows in seed.tables:
        for i in range(0, len(rows), ROW_CHUNK):
            chunk = rows[i:i + ROW_CHUNK]
            out.append(f"INSERT INTO {table} ({', '.join(columns)}) VALUES")
            out.append(",\n".join("  (" + ", ".join(row) + ")" for row in chunk) + ";")
            out.append("")
    out.append("SELECT id AS intake_id, stay_start, stay_end FROM intake")
    out.append(f"  WHERE name = {q(f'Load intake {args.seed}')};")
    out.append("")
    out.append("COMMIT;")
    return "\n".join(out) + "\n"


def parse(argv: list[str] | None = None) -> argparse.Namespace:
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--seed", type=int, default=DEFAULT_SEED)
    parser.add_argument("--students", type=int, default=3000)
    parser.add_argument("--staff-finance", type=int, default=10)
    parser.add_argument("--staff-accommodation", type=int, default=10)
    parser.add_argument("--password-hash-file", required=True,
                        help="file with one Argon2id hash the running application produced")
    parser.add_argument("--out", default="-", help="output SQL file ('-' for stdout)")
    parser.add_argument("--skip-db-guard", action="store_true",
                        help="leave out the *_load guard; only for the schema test")
    args = parser.parse_args(argv)
    if args.students < 1 or args.students > 99_999:
        parser.error("--students must be 1 to 99999")
    if args.staff_finance < 0 or args.staff_finance > 99:
        parser.error("--staff-finance must be 0 to 99")
    if args.staff_accommodation < 1 or args.staff_accommodation > 99:
        parser.error("--staff-accommodation must be 1 to 99 (they review and hold the scope)")
    return args


def main(argv: list[str] | None = None) -> int:
    args = parse(argv)
    sql = render(build(args, read_hash(args.password_hash_file)), args)
    if args.out == "-":
        sys.stdout.write(sql)
    else:
        with open(args.out, "w", encoding="utf-8", newline="\n") as handle:
            handle.write(sql)
    return 0


if __name__ == "__main__":
    sys.exit(main())
