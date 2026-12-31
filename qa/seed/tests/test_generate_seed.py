"""TC-S3-F22-003-05: the load seed is deterministic, sized by its arguments and guarded.

Run from the repository root:

    python -m unittest discover -s qa/seed/tests -p 'test_*.py'
"""

from __future__ import annotations

import os
import re
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

GENERATOR = Path(__file__).resolve().parents[1] / "generate_seed.py"
# A syntactically valid Argon2id hash of nothing anybody knows; the generator only copies it.
HASH = "{argon2}$argon2id$v=19$m=19456,t=2,p=1$c2VlZC10ZXN0LXNhbHQ$ZmFrZS1oYXNoLWZvci10ZXN0cw"
PASSWORD_LIKE = "a long passphrase"


def insert_counts(sql: str) -> dict[str, int]:
    """Rows per table, read back from the SQL text itself."""
    counts: dict[str, int] = {}
    table = None
    for line in sql.splitlines():
        match = re.match(r"INSERT INTO (\w+) \(", line)
        if match:
            table = match.group(1)
            counts.setdefault(table, 0)
            continue
        if table and line.startswith("  ("):
            counts[table] += 1
            if line.endswith(";"):
                table = None
    return counts


class GenerateSeedTest(unittest.TestCase):

    @classmethod
    def setUpClass(cls) -> None:
        cls.tmp = tempfile.TemporaryDirectory()
        cls.hash_file = Path(cls.tmp.name) / "hash.txt"
        cls.hash_file.write_text(HASH + "\n", encoding="utf-8")

    @classmethod
    def tearDownClass(cls) -> None:
        cls.tmp.cleanup()

    def run_generator(self, *extra: str, hash_file: Path | None = None) -> tuple[int, bytes, str]:
        out = Path(self.tmp.name) / f"seed-{len(os.listdir(self.tmp.name))}.sql"
        result = subprocess.run(
            [sys.executable, str(GENERATOR), "--password-hash-file",
             str(hash_file or self.hash_file), "--out", str(out), *extra],
            capture_output=True, text=True, check=False,
        )
        data = out.read_bytes() if out.exists() else b""
        return result.returncode, data, result.stderr

    def generate(self, *extra: str) -> bytes:
        code, data, err = self.run_generator(*extra)
        self.assertEqual(code, 0, err)
        return data

    def test_the_same_arguments_give_byte_identical_sql(self) -> None:
        first = self.generate("--students", "200")
        second = self.generate("--students", "200")
        self.assertEqual(first, second)
        other = self.generate("--students", "200", "--seed", "7")
        self.assertNotEqual(first, other, "a different seed gives a different dataset")

    def test_the_default_dataset_matches_the_load_profile(self) -> None:
        counts = insert_counts(self.generate().decode("utf-8"))
        self.assertEqual(counts["building"], 6)
        self.assertEqual(counts["room"], 750)
        self.assertEqual(counts["room_type"], 1)
        self.assertEqual(counts["room_type_association"], 750)
        self.assertEqual(counts["user_account"], 3000 + 20)
        self.assertEqual(counts["student"], 3000)
        self.assertEqual(counts["account_role"], 3000 + 20)
        self.assertEqual(counts["room_assignment"], 3000)
        self.assertEqual(counts["residency_stay"], 3000)
        self.assertEqual(counts["notice"], 30000)
        self.assertEqual(counts["intake"], 1)
        self.assertEqual(counts["staff_building_assignment"], 10 * 6)
        self.assertEqual(counts["staff_scope"], 10, "one scope row per accommodation staff")

    def test_the_counts_follow_the_arguments(self) -> None:
        sql = self.generate(
            "--students", "41", "--staff-finance", "3", "--staff-accommodation", "2"
        ).decode("utf-8")
        counts = insert_counts(sql)
        self.assertEqual(counts["student"], 41)
        self.assertEqual(counts["room"], 11, "ceil(41 / 4) rooms")
        self.assertEqual(counts["building"], 1)
        self.assertEqual(counts["user_account"], 41 + 5)
        self.assertEqual(counts["room_assignment"], 41)
        self.assertEqual(counts["notice"], 410)
        self.assertEqual(counts["staff_building_assignment"], 2)
        self.assertEqual(counts["staff_scope"], 2)
        self.assertEqual(sql.count("@example.invalid', 'STAFF'"), 5)
        self.assertIn("load-student-00041@example.invalid", sql)
        self.assertNotIn("load-student-00042@", sql)

    def test_no_room_gets_more_students_than_its_four_beds(self) -> None:
        sql = self.generate("--students", "99").decode("utf-8")
        block = sql[sql.index("INSERT INTO room_assignment"):]
        block = block[:block.index(";\n")]
        rooms = re.findall(r"^  \('[0-9a-f-]{36}', '([0-9a-f-]{36})'", block, re.M)
        self.assertEqual(len(rooms), 99)
        self.assertLessEqual(max(rooms.count(r) for r in set(rooms)), 4)

    def test_the_guard_comes_first_by_default_and_only_the_flag_removes_it(self) -> None:
        guarded = self.generate("--students", "5").decode("utf-8")
        self.assertIn("DO $guard$", guarded)
        self.assertLess(guarded.index("DO $guard$"), guarded.index("INSERT INTO"))
        self.assertIn("right(current_database(), 5) <> '_load'", guarded)
        self.assertIn("system_bootstrap", guarded)
        self.assertEqual(guarded.count("RAISE EXCEPTION"), 2)
        self.assertTrue(guarded.splitlines()[3] == "BEGIN;")
        self.assertTrue(guarded.rstrip().endswith("COMMIT;"), "one transaction")
        unguarded = self.generate("--students", "5", "--skip-db-guard").decode("utf-8")
        self.assertNotIn("$guard$", unguarded)
        self.assertNotIn("RAISE EXCEPTION", unguarded)

    def test_no_password_and_no_domain_other_than_example_invalid(self) -> None:
        sql = self.generate("--students", "60").decode("utf-8")
        self.assertNotIn(PASSWORD_LIKE, sql)
        self.assertNotIn("DMS_LOAD_STUDENT_PASSWORD", sql)
        hashes = set(re.findall(r"'(\{argon2\}[^']*)'", sql))
        self.assertEqual(hashes, {HASH}, "every account gets the given hash and nothing else")
        domains = set(re.findall(r"@([A-Za-z0-9.-]+)", sql))
        self.assertEqual(domains, {"example.invalid"})

    def test_a_hash_file_that_holds_a_password_is_refused(self) -> None:
        plain = Path(self.tmp.name) / "plain.txt"
        plain.write_text(PASSWORD_LIKE + "\n", encoding="utf-8")
        code, data, err = self.run_generator("--students", "5", hash_file=plain)
        self.assertNotEqual(code, 0)
        self.assertIn("Argon2id", err)
        self.assertEqual(data, b"")


if __name__ == "__main__":
    unittest.main()
