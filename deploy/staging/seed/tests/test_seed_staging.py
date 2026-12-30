# TRACE: US-S3-F23-003 AC-S3-F23-003-02 AC-S3-F23-003-03 AC-S3-F23-003-04 AC-S3-F23-003-05
"""Unit tests of the staging seeding script: guards, idempotency and secret hygiene.

Run from the repository root:
    python3 -m unittest discover -s deploy/staging/seed/tests -p 'test_*.py'
No network is used: an in-memory fake stands in for the HTTP API.
"""

import io
import json
import sys
import unittest
import uuid
from contextlib import redirect_stderr, redirect_stdout
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))

import seed_staging as seed  # noqa: E402

SECRETS = {
    "STAGING_ADMIN_EMAIL": "admin@example.com",
    "STAGING_ADMIN_INITIAL_PASSWORD": "Initial-Secret-111",
    "STAGING_ADMIN_PASSWORD": "Admin-Secret-222",
    "STAGING_HM_EMAIL": "hm@example.com",
    "STAGING_HM_PASSWORD": "Manager-Secret-333",
    "STAGING_AS_EMAIL": "as@example.com",
    "STAGING_AS_PASSWORD": "Staff-Secret-444",
    "STAGING_DEMO_STAFF_PASSWORD": "DemoStaff-Secret-555",
    "STAGING_DEMO_STUDENT_PASSWORD": "DemoStudent-Secret-666",
}
TEMPORARY = "Temporary-Secret-777"


class FakeServer:
    """The few routes the housing, staff and registration steps use, kept in memory."""

    def __init__(self):
        self.buildings, self.room_types, self.rooms, self.staff = [], [], [], []
        self.accounts = {}  # email -> {"password", "must_change", "id"}
        self.writes = []

    def handle(self, method, path, body):
        route = path.split("?")[0]
        if method != "GET" and route != "/api/auth/login":  # signing in writes no data
            self.writes.append((method, route))
        if route == "/api/auth/login":
            account = self.accounts.get(body["email"])
            if account is None or account["password"] != body["password"]:
                return 401, {"success": False, "error": {"code": "AUTH_INVALID_CREDENTIALS"}}
            return 200, {"data": {"accountId": account["id"], "email": body["email"],
                                  "mustChangePassword": account["must_change"]}}
        if route == "/api/me/password":
            for account in self.accounts.values():
                if account["password"] == body["currentPassword"]:
                    account.update(password=body["newPassword"], must_change=False)
            return 204, None
        if route == "/api/auth/register":
            if body["email"] in self.accounts:
                return 409, {"error": {"code": "EMAIL_ALREADY_USED"}}
            self.accounts[body["email"]] = {"password": body["password"], "must_change": False, "id": str(uuid.uuid4())}
            return 201, {"data": {"email": body["email"]}}
        if route == "/api/staff-accounts" and method == "GET":
            return 200, page(self.staff)
        if route == "/api/staff-accounts" and method == "POST":
            account_id = str(uuid.uuid4())
            self.accounts[body["email"]] = {"password": TEMPORARY, "must_change": True, "id": account_id}
            self.staff.append({"accountId": account_id, "email": body["email"]})
            return 201, {"data": {"accountId": account_id, "temporaryPassword": TEMPORARY}}
        collections = {"/api/buildings": self.buildings, "/api/room-types": self.room_types, "/api/rooms": self.rooms}
        if route in collections and method == "GET":
            items = collections[route]
            if route == "/api/rooms" and "buildingId=" in path:
                wanted = path.split("buildingId=")[1].split("&")[0]
                items = [r for r in items if r["buildingId"] == wanted]
            return 200, page(items)
        if route in collections and method == "POST":
            record = dict(body, id=str(uuid.uuid4()), status="AVAILABLE")
            collections[route].append(record)
            return 201, {"data": record}
        if route.startswith("/api/rooms/") and route.endswith("/status"):
            room = next(r for r in self.rooms if r["id"] == route.split("/")[3])
            room["status"] = body["status"]
            return 200, {"data": room}
        raise AssertionError(f"unexpected call {method} {route}")


def page(items):
    return {"data": {"items": list(items), "page": 0, "size": 100, "totalElements": len(items), "totalPages": 1}}


class FakeSession(seed.Session):
    def __init__(self, server, actor):
        self.server, self.actor, self.base = server, actor, "https://staging.example.org"

    def raw(self, method, path, payload=None, headers=None):
        body = json.loads(payload) if payload else None
        return self.server.handle(method, path, body)

    def _xsrf(self):
        return "csrf"


def seeder(server, dataset, dry_run=False, out=None):
    return seed.Seeder(
        "https://staging.example.org", dataset, dict(SECRETS), dry_run,
        out=out or (lambda line: None),
        session_factory=lambda base, actor: FakeSession(server, actor),
        sleep=lambda seconds: None,
    )


def small_dataset():
    data = seed.load_dataset(seed.DEFAULT_DATASET)
    data["rooms"] = [r for r in data["rooms"] if r["floor"] == "5"]
    return data


class GuardTest(unittest.TestCase):
    def test_target_must_equal_the_configured_staging_url(self):
        with self.assertRaises(seed.GuardError):
            seed.check_target("https://a.example.org", "https://b.example.org")
        with self.assertRaises(seed.GuardError):
            seed.check_target("https://a.example.org", "")

    def test_target_must_be_https_and_public(self):
        for url in ("http://dm-hust-staging.onrender.com", "https://localhost", "https://127.0.0.1",
                    "https://10.0.0.5", "https://192.168.1.2", "https://db.internal",
                    "https://staging.example.org/api"):
            with self.subTest(url=url), self.assertRaises(seed.GuardError):
                seed.check_target(url, url)

    def test_a_staging_origin_passes(self):
        url = "https://dm-hust-staging.onrender.com/"
        self.assertEqual(seed.check_target(url, url), "https://dm-hust-staging.onrender.com")

    def test_missing_secrets_are_named_never_valued(self):
        env = dict(SECRETS, STAGING_HM_PASSWORD="")
        with self.assertRaises(seed.GuardError) as caught:
            seed.check_secrets(env)
        self.assertIn("STAGING_HM_PASSWORD", str(caught.exception))
        for value in SECRETS.values():
            self.assertNotIn(value, str(caught.exception))

    def test_main_refuses_before_any_request(self):
        err = io.StringIO()
        with redirect_stderr(err):
            code = seed.main(["--base-url", "http://localhost:8080", "--expect-url", "http://localhost:8080"],
                             env=dict(SECRETS))
        self.assertEqual(code, seed.EXIT_GUARD)
        self.assertIn("refused", err.getvalue())

    def test_preflight_refuses_a_service_without_public_docs(self):
        class Probe(FakeSession):
            def raw(self, method, path, payload=None, headers=None):
                return (200, {"status": "UP"}) if "readiness" in path else (403, None)
        runner = seed.Seeder("https://staging.example.org", {}, dict(SECRETS), True,
                             session_factory=lambda base, actor: Probe(None, actor), sleep=lambda s: None)
        with self.assertRaises(seed.GuardError):
            runner.preflight()


class DatasetTest(unittest.TestCase):
    def test_dataset_is_synthetic_and_matches_the_data_model(self):
        data = seed.load_dataset(seed.DEFAULT_DATASET)
        students = data["students"]
        self.assertEqual(len(students), 30)
        self.assertTrue(all(s["email"].endswith("@example.com") for s in students))
        self.assertTrue(all(s["studentId"].startswith("2099") for s in students))
        self.assertTrue(all(s["phone"].startswith("0900000") for s in students))
        self.assertEqual(len({s["studentId"] for s in students}), 30)
        self.assertEqual(len(data["rooms"]), 40)
        self.assertEqual(sum(r["status"] == "UNDER_MAINTENANCE" for r in data["rooms"]), 1)
        self.assertFalse(any("password" in key.lower() for key in all_keys(data)))


def all_keys(value):
    if isinstance(value, dict):
        for key, inner in value.items():
            yield key
            yield from all_keys(inner)
    elif isinstance(value, list):
        for inner in value:
            yield from all_keys(inner)


class IdempotencyTest(unittest.TestCase):
    def test_housing_steps_create_once_then_only_find(self):
        server, data = FakeServer(), small_dataset()
        first = seeder(server, data)
        buildings = first.ensure_buildings(FakeSession(server, "hm"))
        types = first.ensure_room_types(FakeSession(server, "hm"))
        first.ensure_rooms(FakeSession(server, "hm"), buildings, types)
        writes_after_first = len(server.writes)
        self.assertEqual(len(server.buildings), 2)
        self.assertEqual(len(server.rooms), 8)
        self.assertEqual(sum(r["status"] == "UNDER_MAINTENANCE" for r in server.rooms), 1)

        second = seeder(server, data)
        buildings = second.ensure_buildings(FakeSession(server, "hm"))
        types = second.ensure_room_types(FakeSession(server, "hm"))
        second.ensure_rooms(FakeSession(server, "hm"), buildings, types)
        self.assertEqual(len(server.writes), writes_after_first, "a second run must not write")
        self.assertEqual(second.counts["created"], 0)

    def test_staff_accounts_are_created_once_and_get_the_demo_password(self):
        server, data = FakeServer(), small_dataset()
        lines = []
        seeder(server, data, out=lines.append).ensure_staff(FakeSession(server, "admin"))
        self.assertEqual(len(server.staff), 3)
        self.assertTrue(all(server.accounts[s["email"]]["password"] == SECRETS["STAGING_DEMO_STAFF_PASSWORD"]
                            for s in server.staff))
        writes = len(server.writes)
        again = seeder(server, data, out=lines.append)
        again.ensure_staff(FakeSession(server, "admin"))
        self.assertEqual(len(server.writes), writes)
        self.assertEqual(again.counts["created"], 0)
        output = "\n".join(lines)
        for value in list(SECRETS.values()) + [TEMPORARY]:
            self.assertNotIn(value, output)

    def test_dry_run_writes_nothing(self):
        server, data = FakeServer(), small_dataset()
        runner = seeder(server, data, dry_run=True)
        buildings = runner.ensure_buildings(FakeSession(server, "hm"))
        runner.ensure_room_types(FakeSession(server, "hm"))
        runner.ensure_staff(FakeSession(server, "admin"))
        self.assertEqual(server.writes, [])
        self.assertEqual(buildings, {})
        self.assertGreater(runner.counts["planned"], 0)


class OutputTest(unittest.TestCase):
    def test_registration_output_never_contains_a_password(self):
        server, data = FakeServer(), small_dataset()
        data["students"] = [s for s in data["students"] if s["plan"] == "not_submitted"]
        lines = []
        stdout = io.StringIO()
        with redirect_stdout(stdout):
            seeder(server, data, out=lines.append).ensure_students(FakeSession(server, "as"))
        self.assertEqual(len([a for a in server.accounts if a.endswith("@example.com")]), 4)
        output = "\n".join(lines) + stdout.getvalue()
        for value in SECRETS.values():
            self.assertNotIn(value, output)


if __name__ == "__main__":
    unittest.main()
