#!/usr/bin/env python3
# TRACE: US-S3-F23-003 AC-S3-F23-003-01 AC-S3-F23-003-02 AC-S3-F23-003-03 AC-S3-F23-003-04 AC-S3-F23-003-05
"""Load the synthetic demo data set into the staging environment through the public HTTP API.

Contract: specs/023-s3-staging-deploy/contracts/seeding-cli.md. Data: demo_dataset.json.

Every record is created by the actor who would create it in real use (administrator, Housing
Manager, Accommodation Staff, the students themselves), so validation, authorization, password
hashing and audit all apply. Each step looks its record up first, so a second run creates nothing.
The script refuses any target other than the configured staging origin. It never prints a
password, token, cookie or temporary password.

Standard library only (Python 3.11+).
"""

from __future__ import annotations

import argparse
import datetime as dt
import ipaddress
import json
import os
import sys
import time
import urllib.error
import urllib.parse
import urllib.request
from http.cookiejar import CookieJar
from pathlib import Path
from typing import Any, Callable

EXIT_OK, EXIT_API, EXIT_USAGE, EXIT_GUARD = 0, 1, 2, 3
DEFAULT_DATASET = Path(__file__).with_name("demo_dataset.json")
VIETNAM = dt.timezone(dt.timedelta(hours=7))

REQUIRED_SECRETS = (
    "STAGING_ADMIN_EMAIL",
    "STAGING_ADMIN_INITIAL_PASSWORD",
    "STAGING_ADMIN_PASSWORD",
    "STAGING_HM_EMAIL",
    "STAGING_HM_PASSWORD",
    "STAGING_AS_EMAIL",
    "STAGING_AS_PASSWORD",
    "STAGING_DEMO_STAFF_PASSWORD",
    "STAGING_DEMO_STUDENT_PASSWORD",
)


class GuardError(Exception):
    """A pre-write guard refused the target (exit 3)."""


class ApiError(Exception):
    """An API call failed in a way the script does not expect (exit 1)."""

    def __init__(self, method: str, path: str, status: int, code: str | None):
        super().__init__(f"{method} {path} -> {status} {code or ''}".strip())
        self.status = status
        self.code = code


# ---------------------------------------------------------------------------------------------
# Guards (contracts/seeding-cli.md, "Guards"). Pure functions, so tests need no network.
# ---------------------------------------------------------------------------------------------


def normalize_origin(url: str) -> str:
    return url.strip().rstrip("/")


def check_target(base_url: str, expect_url: str) -> str:
    """Guards 1 and 2: the target is exactly the configured staging origin, over HTTPS, public."""
    base, expected = normalize_origin(base_url), normalize_origin(expect_url)
    if not expected:
        raise GuardError("--expect-url is empty: the staging URL is not configured")
    if base != expected:
        raise GuardError("--base-url differs from --expect-url (the configured staging URL)")
    parsed = urllib.parse.urlsplit(base)
    if parsed.scheme != "https":
        raise GuardError("the target must use https")
    host = (parsed.hostname or "").lower()
    if not host or host == "localhost" or host.endswith((".localhost", ".local", ".internal")):
        raise GuardError("the target is a local host")
    try:
        address = ipaddress.ip_address(host)
    except ValueError:
        address = None
    if address is not None and (
        address.is_private or address.is_loopback or address.is_link_local or address.is_reserved
    ):
        raise GuardError("the target is a loopback, private or reserved address")
    if parsed.path not in ("", "/") or parsed.query or parsed.fragment:
        raise GuardError("the target must be an origin without a path")
    return base


def check_secrets(env: dict[str, str]) -> None:
    """Guard 5: every required secret is present. Names only are reported, never values."""
    missing = [name for name in REQUIRED_SECRETS if not env.get(name)]
    if missing:
        raise GuardError("missing secret(s): " + ", ".join(missing))


def demo_email(tag: str, mailbox: str | None) -> str:
    """A team mailbox plus-address when one is given, otherwise a reserved example.com address."""
    if mailbox and "@" in mailbox:
        local, domain = mailbox.split("@", 1)
        return f"{local}+dms-{tag}@{domain}"
    return f"dms.demo.{tag}@example.com"


# ---------------------------------------------------------------------------------------------
# HTTP session: one per actor, with its own cookies, as a browser tab would have.
# ---------------------------------------------------------------------------------------------


class Session:
    def __init__(self, base: str, actor: str, timeout: float = 30.0):
        self.base = base
        self.actor = actor
        self.timeout = timeout
        self.jar = CookieJar()
        self.opener = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(self.jar))
        # Set after a successful sign-in, kept in memory only: lets the session sign in again when
        # its DMS session has ended (30 minutes idle) and the refresh token is refused.
        self.credentials: tuple[str, str] | None = None
        self.renewals = 0

    def _xsrf(self) -> str | None:
        for cookie in self.jar:
            if cookie.name == "XSRF-TOKEN":
                return cookie.value
        return None

    # Endpoints that never trigger a renewal: they are the renewal, or need no session.
    NO_RENEWAL = ("/api/auth/login", "/api/auth/refresh", "/api/auth/register", "/api/auth/csrf")

    def request(
        self, method: str, path: str, body: Any = None, ok: tuple[int, ...] = (200, 201, 204)
    ) -> tuple[int, Any]:
        """Returns (status, data). Raises ApiError for a status outside `ok` unless it is listed
        by the caller; the error code (never the body) is kept for decisions.

        Access tokens live 10 minutes and the seeding outlives them (it waits for intake windows),
        so a 401 on a protected call renews the session once and retries once: first the refresh
        token (rotated by the server, kept by the cookie jar), then a fresh sign-in if the session
        itself has ended. A 403 CSRF_INVALID fetches a new CSRF token and retries once. Never more
        than one retry per call, and no cookie or credential is ever printed."""
        route = path.split("?")[0]
        status, parsed = self._send(method, path, body)
        if status == 401 and route not in self.NO_RENEWAL and self._renew():
            status, parsed = self._send(method, path, body)
        elif status == 403 and _error_code(parsed) == "CSRF_INVALID" and route != "/api/auth/csrf":
            self.raw("GET", "/api/auth/csrf")
            status, parsed = self._send(method, path, body)
        if status in ok:
            return status, (parsed or {}).get("data") if isinstance(parsed, dict) else None
        raise ApiError(method, route, status, _error_code(parsed))

    def _send(self, method: str, path: str, body: Any) -> tuple[int, Any]:
        if method != "GET" and self._xsrf() is None:
            self.raw("GET", "/api/auth/csrf")
        headers = {"Accept": "application/json"}
        payload = None
        if body is not None:
            payload = json.dumps(body).encode("utf-8")
            headers["Content-Type"] = "application/json"
        if method != "GET":
            token = self._xsrf()  # read every time: the server may have rotated it
            if token:
                headers["X-XSRF-TOKEN"] = token
        return self.raw(method, path, payload, headers)

    def _renew(self) -> bool:
        """One renewal attempt: refresh, else sign in again. True when a retry is worth it."""
        self.renewals += 1
        status, _ = self._send("POST", "/api/auth/refresh", {})
        if status == 204:
            return True
        if self.credentials is None:
            return False
        email, password = self.credentials
        status, parsed = self._send("POST", "/api/auth/login", {"email": email, "password": password})
        return status == 200 and not ((parsed or {}).get("data") or {}).get("mustChangePassword")

    def raw(self, method, path, payload=None, headers=None) -> tuple[int, Any]:
        req = urllib.request.Request(
            self.base + path, data=payload, method=method, headers=headers or {}
        )
        try:
            with self.opener.open(req, timeout=self.timeout) as resp:
                text = resp.read().decode("utf-8") or "null"
                status = resp.status
        except urllib.error.HTTPError as err:
            text = err.read().decode("utf-8", errors="replace") or "null"
            status = err.code
        except urllib.error.URLError as err:
            raise ApiError(method, path.split("?")[0], 0, type(err.reason).__name__) from None
        try:
            return status, json.loads(text)
        except json.JSONDecodeError:
            return status, None

    def get(self, path: str, ok=(200,)):
        return self.request("GET", path, ok=ok)[1]

    def post(self, path: str, body: Any = None, ok=(200, 201, 204)):
        return self.request("POST", path, body if body is not None else {}, ok=ok)

    def put(self, path: str, body: Any, ok=(200, 201, 204)):
        return self.request("PUT", path, body, ok=ok)

    def paged(self, path: str) -> list[dict]:
        """Every item of a paged list (page from 0, size 100)."""
        items, page = [], 0
        sep = "&" if "?" in path else "?"
        while True:
            data = self.get(f"{path}{sep}page={page}&size=100") or {}
            items.extend(data.get("items", []))
            if page + 1 >= int(data.get("totalPages", 1) or 1):
                return items
            page += 1


# ---------------------------------------------------------------------------------------------
# The seeding run.
# ---------------------------------------------------------------------------------------------


class Seeder:
    def __init__(
        self,
        base: str,
        dataset: dict,
        env: dict[str, str],
        dry_run: bool,
        out: Callable[[str], None] = print,
        session_factory: Callable[[str, str], Session] | None = None,
        clock: Callable[[], dt.datetime] | None = None,
        sleep: Callable[[float], None] = time.sleep,
        max_wait_seconds: int = 25 * 60,
    ):
        self.base = base
        self.data = dataset
        self.env = env
        self.dry_run = dry_run
        self.out = out
        self.session_factory = session_factory or (lambda b, actor: Session(b, actor))
        self.now = clock or (lambda: dt.datetime.now(dt.timezone.utc))
        self.sleep = sleep
        self.max_wait = max_wait_seconds
        self.counts = {"created": 0, "exists": 0, "skipped": 0, "planned": 0}
        self.sessions: dict[str, Session] = {}

    # -- output ---------------------------------------------------------------------------

    def log(self, outcome: str, kind: str, key: str, note: str = "") -> None:
        self.counts[outcome] = self.counts.get(outcome, 0) + 1
        self.out(f"{outcome} {kind} {key}" + (f" ({note})" if note else ""))

    def created_or_planned(self, kind: str, key: str) -> bool:
        """True when the caller should write; logs `planned` on a dry run instead."""
        if self.dry_run:
            self.log("planned", kind, key)
            return False
        self.log("created", kind, key)
        return True

    # -- guards ---------------------------------------------------------------------------

    def preflight(self) -> None:
        """Guards 3 and 4: readiness UP (waits up to 5 minutes) and public API documentation,
        which only the local and shared-dev profiles expose."""
        probe = self.session_factory(self.base, "probe")
        deadline = time.monotonic() + 300
        while True:
            try:
                status, body = probe.raw("GET", "/actuator/health/readiness")
            except ApiError:
                status, body = 0, None
            if status == 200 and isinstance(body, dict) and body.get("status") == "UP":
                break
            if time.monotonic() > deadline:
                raise GuardError("staging readiness is not UP")
            self.sleep(10)
        status, body = probe.raw("GET", "/v3/api-docs")
        if status != 200 or not isinstance(body, dict) or "openapi" not in body:
            raise GuardError(
                "public API documentation is not served: the target is not a shared-dev staging"
            )

    # -- sessions -------------------------------------------------------------------------

    def sign_in(self, actor: str, email: str, password: str, fallback: str | None = None) -> Session | None:
        """Signs in; when the account still holds its temporary `fallback` password, changes it to
        `password` (not on a dry run). Returns None when it cannot sign in."""
        if actor in self.sessions:
            return self.sessions[actor]
        session = self.session_factory(self.base, actor)
        me = self._login(session, email, password)
        if me is None and fallback:
            me = self._login(session, email, fallback)
            if me is not None and me.get("mustChangePassword"):
                if self.dry_run:
                    self.log("planned", "password-change", actor)
                    return None
                session.post("/api/me/password", {"currentPassword": fallback, "newPassword": password})
                session.credentials = (email, password)
                self.log("created", "password-change", actor)
        if me is None:
            return None
        if me.get("mustChangePassword") and not fallback:
            raise ApiError("POST", "/api/auth/login", 403, "PASSWORD_CHANGE_REQUIRED:" + actor)
        self.sessions[actor] = session
        return session

    @staticmethod
    def _login(session: Session, email: str, password: str) -> dict | None:
        try:
            _, data = session.post("/api/auth/login", {"email": email, "password": password})
            session.credentials = (email, password)
            return data or {}
        except ApiError as err:
            if err.status == 401:
                return None
            raise

    # -- steps ----------------------------------------------------------------------------

    def run(self) -> int:
        e = self.env
        admin = self.sign_in(
            "administrator", e["STAGING_ADMIN_EMAIL"], e["STAGING_ADMIN_PASSWORD"],
            fallback=e["STAGING_ADMIN_INITIAL_PASSWORD"],
        )
        manager = self.sign_in("housing-manager", e["STAGING_HM_EMAIL"], e["STAGING_HM_PASSWORD"])
        staff1 = self.sign_in("accommodation-staff", e["STAGING_AS_EMAIL"], e["STAGING_AS_PASSWORD"])
        for actor, session in (("administrator", admin), ("housing-manager", manager), ("accommodation-staff", staff1)):
            if session is None:
                self.log("skipped", "sign-in", actor, "cannot sign in; check the staging secrets")
        if admin is None or manager is None or staff1 is None:
            return EXIT_OK if self.dry_run else EXIT_API

        staff = self.ensure_staff(admin)
        buildings = self.ensure_buildings(manager)
        room_types = self.ensure_room_types(manager)
        rooms = self.ensure_rooms(manager, buildings, room_types)
        staff2 = staff.get("accommodation-staff-2")
        if staff2 is not None:
            self.ensure_building_access(staff1, staff2, buildings)
        students = self.ensure_students(staff1)
        intake1 = self.ensure_intake(staff1, "first")
        self.ensure_first_intake_flow(staff1, intake1, students, rooms, buildings)
        intake2 = self.ensure_intake(staff1, "second", after=intake1)
        self.ensure_second_intake_flow(intake2, students)
        # AC-S3-F23-003-01: a flow whose routes are off on staging is reported, never faked.
        self.log("skipped", "billing", "meter readings and invoices",
                 "Finance write routes are off on staging (Q-05, main's application.yml)")
        self.out(
            "summary " + " ".join(f"{k}={v}" for k, v in self.counts.items())
            + (" (dry run: nothing written)" if self.dry_run else "")
        )
        return EXIT_OK

    def ensure_staff(self, admin: Session) -> dict[str, Session | None]:
        mailbox = self.env.get("STAGING_DEMO_MAILBOX") or None
        password = self.env["STAGING_DEMO_STAFF_PASSWORD"]
        sessions: dict[str, Session | None] = {}
        for item in self.data["staff"]:
            email = demo_email(item["emailTag"], mailbox)
            found = admin.paged("/api/staff-accounts?email=" + urllib.parse.quote(email))
            match = next((a for a in found if a.get("email", "").lower() == email.lower()), None)
            temporary = None
            if match is None:
                if self.created_or_planned("staff-account", item["key"]):
                    _, created = admin.post(
                        "/api/staff-accounts",
                        {"fullName": item["fullName"], "email": email, "roles": item["roles"]},
                    )
                    temporary = created["temporaryPassword"]
                else:
                    sessions[item["key"]] = None
                    continue
            else:
                self.log("exists", "staff-account", item["key"])
            session = self.sign_in(item["key"], email, password, fallback=temporary)
            if session is None and match is not None and not self.dry_run:
                # The demo password was never set (an earlier run stopped): reset, then set it.
                _, reset = admin.post(
                    f"/api/accounts/{match['accountId']}/password-reset",
                    {"reason": "Set the staging demo password (S3-F23 seeding)."},
                )
                session = self.sign_in(item["key"], email, password, fallback=reset["temporaryPassword"])
            sessions[item["key"]] = session
        return sessions

    def ensure_buildings(self, manager: Session) -> dict[str, dict]:
        existing = {b["code"]: b for b in manager.paged("/api/buildings")}
        result = {}
        for item in self.data["buildings"]:
            if item["code"] in existing:
                self.log("exists", "building", item["code"])
                result[item["code"]] = existing[item["code"]]
            elif self.created_or_planned("building", item["code"]):
                result[item["code"]] = manager.post("/api/buildings", item)[1]
        return result

    def ensure_room_types(self, manager: Session) -> dict[str, dict]:
        existing = {t["name"]: t for t in manager.paged("/api/room-types")}
        result = {}
        for item in self.data["roomTypes"]:
            if item["name"] in existing:
                self.log("exists", "room-type", item["name"])
                result[item["name"]] = existing[item["name"]]
            elif self.created_or_planned("room-type", item["name"]):
                result[item["name"]] = manager.post("/api/room-types", item)[1]
        return result

    def ensure_rooms(self, manager, buildings, room_types) -> list[dict]:
        rooms = []
        existing: dict[tuple[str, str], dict] = {}
        for code, building in buildings.items():
            for room in manager.paged(f"/api/rooms?buildingId={building['id']}"):
                existing[(code, room["roomNumber"])] = room
        for item in self.data["rooms"]:
            key = f"{item['building']}/{item['roomNumber']}"
            room = existing.get((item["building"], item["roomNumber"]))
            if room is not None:
                self.log("exists", "room", key)
            elif item["building"] in buildings and item["roomType"] in room_types:
                if self.created_or_planned("room", key):
                    room = manager.post(
                        "/api/rooms",
                        {
                            "buildingId": buildings[item["building"]]["id"],
                            "floor": item["floor"],
                            "roomNumber": item["roomNumber"],
                            "roomTypeId": room_types[item["roomType"]]["id"],
                        },
                    )[1]
            else:
                self.log("planned" if self.dry_run else "skipped", "room", key, "building or room type missing")
            if room is None:
                continue
            if item["status"] != "AVAILABLE" and room.get("status") == "AVAILABLE":
                if self.created_or_planned("room-status", f"{key}={item['status']}"):
                    room = manager.post(f"/api/rooms/{room['id']}/status", {"status": item["status"]})[1]
            room = dict(room, building=item["building"])
            rooms.append(room)
        return rooms

    def ensure_building_access(self, staff1: Session, staff2: Session, buildings: dict) -> None:
        """Building scope must be granted by another Accommodation Staff member (no self-grant)."""
        ids = [b["id"] for b in buildings.values()]
        if not ids:
            return
        me1 = staff1.get("/api/me") or {}
        me2 = staff2.get("/api/me") or {}
        reason = self.data["reasons"]["buildingAccess"]
        for granter, target, label in ((staff1, me2, "accommodation-staff-2"), (staff2, me1, "accommodation-staff")):
            listed = granter.paged("/api/staff-building-access?email=" + urllib.parse.quote(target.get("email", "")))
            row = next((r for r in listed if r.get("accountId") == target.get("accountId")), {})
            have = {b["id"] for b in row.get("buildings", [])}
            missing = [i for i in ids if i not in have]
            if not missing:
                self.log("exists", "building-access", label)
            elif self.created_or_planned("building-access", label):
                granter.put(
                    f"/api/staff-building-access/{target['accountId']}",
                    {"add": missing, "remove": [], "reason": reason},
                )

    def student_password(self) -> str:
        return self.env["STAGING_DEMO_STUDENT_PASSWORD"]

    def ensure_students(self, staff1: Session) -> dict[str, dict]:
        """Registers each student, submits its profile when the plan says so, and reviews it."""
        result: dict[str, dict] = {}
        for item in self.data["students"]:
            key = item["key"]
            session = self.session_factory(self.base, key)
            if self.dry_run:
                self.log("planned", "student-account", key, "registered unless it exists")
            else:
                try:
                    session.post(
                        "/api/auth/register",
                        {"email": item["email"], "password": self.student_password()},
                        ok=(201,),
                    )
                    self.log("created", "student-account", key)
                except ApiError as err:
                    if err.code != "EMAIL_ALREADY_USED":
                        raise
                    self.log("exists", "student-account", key)
            me = None if self.dry_run else self._login(session, item["email"], self.student_password())
            if me is None and not self.dry_run:
                self.log("skipped", "student", key, "cannot sign in with the demo student password")
                continue
            result[key] = {"item": item, "session": session, "accountId": (me or {}).get("accountId")}
            if item["plan"] == "not_submitted" or self.dry_run:
                continue
            status, profile = session.request("GET", "/api/me/student-profile", ok=(200, 404))
            if status == 404:
                self.log("created", "student-profile", key)
                profile = session.put(
                    "/api/me/student-profile",
                    {
                        "studentId": item["studentId"],
                        "fullName": item["fullName"],
                        "phone": item["phone"],
                        "faculty": item["faculty"],
                        "academicProgram": item["academicProgram"],
                        "enrollmentStatus": "STUDYING",
                        "gender": item["gender"],
                    },
                )[1]
            else:
                self.log("exists", "student-profile", key)
            target = {"profile_pending": "PENDING", "profile_rejected": "REJECTED"}.get(item["plan"], "APPROVED")
            if profile.get("status") == "PENDING" and target != "PENDING":
                self.log("created", "profile-review", f"{key}={target}")
                account = profile.get("accountId") or result[key]["accountId"]
                if target == "APPROVED":
                    staff1.post(f"/api/student-profiles/{account}/approve", {"version": profile["version"]})
                else:
                    staff1.post(
                        f"/api/student-profiles/{account}/reject",
                        {"version": profile["version"], "reason": self.data["reasons"]["profileReject"]},
                    )
            else:
                self.log("exists", "profile-review", f"{key}={profile.get('status')}")
        return result

    # -- intakes --------------------------------------------------------------------------

    def ensure_intake(self, staff1: Session, which: str, after: dict | None = None) -> dict | None:
        spec = self.data["intakes"][which]
        found = [i for i in staff1.paged("/api/intakes") if i.get("name") == spec["name"]]
        live = [i for i in found if i.get("status") != "CANCELLED"]
        if live:
            self.log("exists", "intake", spec["name"])
            return live[0]
        if after is None and which == "second":
            self.log("skipped", "intake", spec["name"], "the first demo intake is missing")
            return None
        now = self.now().replace(microsecond=0)
        today = now.astimezone(VIETNAM).date()
        if which == "first":
            # Open now; a short window so the run can review, then allocate and check in.
            opens, closes = now - dt.timedelta(minutes=1), now + dt.timedelta(minutes=6)
            review, allocation = now + dt.timedelta(minutes=8), now + dt.timedelta(minutes=12)
            stay_start = today
        else:
            # Opens after the first intake's allocation window (publishing rejects an overlap)
            # and stays open for a month, so its applications are left for staff to review.
            first_end = parse_instant(after["allocationClosesAt"]) if after else now
            opens = max(now, first_end) + dt.timedelta(minutes=1)
            closes = opens + dt.timedelta(days=30)
            review, allocation = closes + dt.timedelta(days=7), closes + dt.timedelta(days=14)
            stay_start = (closes + dt.timedelta(days=15)).astimezone(VIETNAM).date()
        stay_end = stay_start + dt.timedelta(days=spec["stayDays"])
        if not self.created_or_planned("intake", spec["name"]):
            return None
        _, intake = staff1.post(
            "/api/intakes",
            {
                "name": spec["name"],
                "opensAt": iso(opens),
                "closesAt": iso(closes),
                "reviewDeadline": iso(review),
                "allocationClosesAt": iso(allocation),
                "stayStart": stay_start.isoformat(),
                "stayEnd": stay_end.isoformat(),
                "eligibilityText": spec["eligibilityText"],
                "documentRules": spec["documentRules"],
            },
        )
        _, intake = staff1.post(f"/api/intakes/{intake['id']}/publish", {"version": intake["version"]})
        self.log("created", "intake-publish", spec["name"])
        return intake

    def wait_until(self, instant: dt.datetime, why: str) -> bool:
        seconds = (instant - self.now()).total_seconds()
        if seconds <= 0:
            return True
        if seconds > self.max_wait:
            self.log("skipped", "wait", why, f"{int(seconds)} s is longer than the allowed wait")
            return False
        self.out(f"wait {why} {int(seconds) + 1} s")
        self.sleep(seconds + 1)
        return True

    def apply(self, student: dict, intake: dict) -> dict | None:
        session = student["session"]
        mine = [a for a in session.paged("/api/me/applications") if a.get("intakeId") == intake["id"]]
        if mine:
            self.log("exists", "application", student["item"]["key"])
            return mine[0]
        if now_between(self.now(), intake["opensAt"], intake["closesAt"]) is False:
            self.log("skipped", "application", student["item"]["key"], "the intake is not open")
            return None
        self.log("created", "application", student["item"]["key"])
        return session.post(
            "/api/me/applications",
            {
                "intakeId": intake["id"],
                "stayStart": intake["stayStart"],
                "stayEnd": intake["stayEnd"],
                "preferences": "Dữ liệu demo",
                "claimsDisability": False,
                "claimsHardship": False,
                "declarationAccepted": True,
            },
        )[1]

    def ensure_first_intake_flow(self, staff1, intake, students, rooms, buildings) -> None:
        if intake is None or self.dry_run:
            return
        plans = {"intake1_check_in", "intake1_allocate", "intake1_reject", "intake1_withdraw"}
        apps: dict[str, dict] = {}
        for key, student in students.items():
            if student["item"]["plan"] in plans:
                app = self.apply(student, intake)
                if app is not None:
                    apps[key] = app
        for key, app in apps.items():
            plan = students[key]["item"]["plan"]
            status = app.get("status")
            if plan == "intake1_withdraw":
                if status in ("SUBMITTED", "UNDER_REVIEW"):
                    self.log("created", "withdrawal", key)
                    students[key]["session"].post(
                        f"/api/me/applications/{app['id']}/withdraw",
                        {"revision": app["revision"], "reason": self.data["reasons"]["withdraw"]},
                    )
                else:
                    self.log("exists", "withdrawal", f"{key}={status}")
                continue
            if status not in ("SUBMITTED", "UNDER_REVIEW"):
                self.log("exists", "application-review", f"{key}={status}")
                continue
            if self.now() >= parse_instant(intake["reviewDeadline"]):
                self.log("skipped", "application-review", key, "the review deadline has passed")
                continue
            current = staff1.get(f"/api/applications/{app['id']}")
            self.log("created", "application-review", key)
            if plan == "intake1_reject":
                staff1.post(
                    f"/api/applications/{app['id']}/reject",
                    {"revision": current["revision"], "reason": self.data["reasons"]["applicationReject"]},
                )
            else:
                staff1.post(
                    f"/api/applications/{app['id']}/approve",
                    {"revision": current["revision"], "disabilityPoint": 0, "hardshipPoint": 0},
                )
        self.allocate_and_check_in(staff1, intake, students, rooms)

    def allocate_and_check_in(self, staff1, intake, students, rooms) -> None:
        wanted = [s for s in students.values() if s["item"]["plan"] in ("intake1_check_in", "intake1_allocate")]
        approved = staff1.paged(f"/api/applications?intakeId={intake['id']}&status=APPROVED")
        pending = [a for a in approved if not a.get("allocated")]
        if pending:
            if not self.wait_until(parse_instant(intake["closesAt"]), "first-intake-closes"):
                return
            if self.now() >= parse_instant(intake["allocationClosesAt"]):
                self.log("skipped", "allocation", intake["name"], "the allocation window has closed")
                return
            for room in (r for r in rooms if r.get("building") == "DEMO-A" and r.get("status") == "AVAILABLE"):
                while pending:
                    page = staff1.get(f"/api/allocation-candidates?roomId={room['id']}&page=0&size=20") or {}
                    first = page.get("firstQualifyingApplicationId")
                    candidate = next((c for c in page.get("items", []) if c.get("applicationId") == first), None)
                    if not first or candidate is None:
                        break
                    try:
                        staff1.post(
                            "/api/room-assignments",
                            {"roomId": room["id"], "applicationId": first,
                             "applicationRevision": candidate["applicationRevision"]},
                            ok=(201,),
                        )
                    except ApiError as err:
                        if err.code in ("ROOM_CAPACITY_EXCEEDED", "ROOM_NOT_ALLOCATABLE"):
                            break
                        raise
                    self.log("created", "room-assignment", f"{room.get('buildingCode', 'DEMO-A')}/{room['roomNumber']}")
                    pending = [a for a in pending if a["id"] != first]
                if not pending:
                    break
        else:
            self.log("exists", "room-assignment", f"{len(approved)} approved applications allocated")
        for student in wanted:
            if student["item"]["plan"] != "intake1_check_in" or not student.get("accountId"):
                continue
            assignments = staff1.paged(f"/api/room-assignments?studentAccountId={student['accountId']}")
            assignment = next((a for a in assignments if a.get("status") in ("ALLOCATED", "CHECKED_IN")), None)
            if assignment is None:
                self.log("skipped", "check-in", student["item"]["key"], "no room assignment")
            elif assignment["status"] == "CHECKED_IN":
                self.log("exists", "check-in", student["item"]["key"])
            else:
                self.log("created", "check-in", student["item"]["key"])
                staff1.post(f"/api/room-assignments/{assignment['id']}/check-in", {})

    def ensure_second_intake_flow(self, intake, students) -> None:
        if intake is None or self.dry_run:
            return
        waiting = [s for s in students.values() if s["item"]["plan"] == "intake2_pending"]
        if not waiting:
            return
        if not self.wait_until(parse_instant(intake["opensAt"]), "second-intake-opens"):
            return
        for student in waiting:
            self.apply(student, intake)


# ---------------------------------------------------------------------------------------------
# Helpers.
# ---------------------------------------------------------------------------------------------


def _error_code(parsed: Any) -> str | None:
    if isinstance(parsed, dict) and isinstance(parsed.get("error"), dict):
        return parsed["error"].get("code")
    return None


def iso(value: dt.datetime) -> str:
    return value.astimezone(dt.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")


def parse_instant(value: str) -> dt.datetime:
    return dt.datetime.fromisoformat(value.replace("Z", "+00:00"))


def now_between(now: dt.datetime, start: str, end: str) -> bool:
    return parse_instant(start) <= now < parse_instant(end)


def load_dataset(path: Path) -> dict:
    try:
        data = json.loads(path.read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError) as err:
        raise ValueError(f"cannot read the data set {path}: {type(err).__name__}") from None
    for section in ("staff", "buildings", "roomTypes", "rooms", "intakes", "reasons", "students"):
        if section not in data:
            raise ValueError(f"the data set has no '{section}' section")
    for student in data["students"]:
        if not student["email"].endswith("@example.com"):
            raise ValueError(f"{student['key']}: demo students must use example.com addresses")
        if "password" in json.dumps(student).lower():
            raise ValueError(f"{student['key']}: the data set must not hold passwords")
    return data


def main(argv: list[str] | None = None, env: dict[str, str] | None = None) -> int:
    cli = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    cli.add_argument("--base-url", required=True)
    cli.add_argument("--expect-url", required=True)
    cli.add_argument("--dataset", default=str(DEFAULT_DATASET))
    cli.add_argument("--dry-run", action="store_true")
    try:
        args = cli.parse_args(argv)
    except SystemExit:
        return EXIT_USAGE
    env = dict(os.environ if env is None else env)
    try:
        dataset = load_dataset(Path(args.dataset))
    except ValueError as err:
        print(f"usage: {err}", file=sys.stderr)
        return EXIT_USAGE
    try:
        base = check_target(args.base_url, args.expect_url)
        check_secrets(env)
        seeder = Seeder(base, dataset, env, args.dry_run)
        seeder.preflight()
        return seeder.run()
    except GuardError as err:
        print(f"refused: {err}", file=sys.stderr)
        return EXIT_GUARD
    except ApiError as err:
        print(f"failed: {err}", file=sys.stderr)
        return EXIT_API


if __name__ == "__main__":
    sys.exit(main())
