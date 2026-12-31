"""Self-tests for tools/docs/api_coverage.py (S3-F21 AC-S3-F21-002-04, 002-05)."""
import json
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import api_coverage  # noqa: E402

UID = "[engine:junit-jupiter]/[class:x.RoomIT]/[method:{}()]"

OPENAPI = {
    "paths": {
        "/api/rooms/{roomId}": {
            "get": {"tags": ["housing"], "parameters": [{"name": "roomId", "in": "path"}]},
        },
        "/api/auth/login": {"post": {"x-dms-public": True, "requestBody": {}}},
        "/api/me": {"get": {}},
    }
}


def junit(cases):
    body = "".join(
        f'<testcase classname="x.RoomIT" name="{n}">{"<" + o + "/>" if o else ""}</testcase>'
        for n, o in cases
    )
    return f'<testsuite name="x.RoomIT">{body}</testsuite>'


class ApiCoverageTest(unittest.TestCase):
    def run_report(self, calls, cases, mode="report"):
        d = Path(tempfile.mkdtemp())
        (d / "openapi.json").write_text(json.dumps(OPENAPI))
        (d / "calls").mkdir()
        (d / "calls" / "c.jsonl").write_text("\n".join(json.dumps(c) for c in calls))
        (d / "reports").mkdir()
        (d / "reports" / "TEST-x.RoomIT.xml").write_text(junit(cases))
        return api_coverage.build(d / "openapi.json", d / "calls", [d / "reports"], mode, "abc1234", "local")

    @staticmethod
    def call(test, method, pattern, status):
        return {"testId": UID.format(test), "method": method, "pattern": pattern, "status": status}

    def op(self, report, key):
        return next(o for o in report["operations"] if f"{o['method']} {o['path']}" == key)

    def test_required_categories_follow_security_and_input(self):
        r = self.run_report([], [])
        self.assertEqual(self.op(r, "GET /api/rooms/{roomId}")["required"],
                         ["positive", "unauthenticated", "forbidden", "invalidInput"])
        self.assertEqual(self.op(r, "POST /api/auth/login")["required"], ["positive", "invalidInput"])
        self.assertEqual(self.op(r, "GET /api/me")["required"], ["positive", "unauthenticated"])

    def test_only_passing_tests_count(self):
        calls = [
            self.call("ok", "GET", "/api/me", 200),
            self.call("ok", "GET", "/api/me", 401),
            self.call("broken", "GET", "/api/rooms/{roomId}", 200),
            self.call("skipped", "GET", "/api/rooms/{roomId}", 401),
            {"testId": None, "method": "GET", "pattern": "/api/rooms/{roomId}", "status": 403},
        ]
        r = self.run_report(calls, [("ok", None), ("broken", "failure"), ("skipped", "skipped")])
        self.assertEqual(self.op(r, "GET /api/me")["gaps"], [])
        self.assertEqual(self.op(r, "GET /api/rooms/{roomId}")["gaps"],
                         ["positive", "unauthenticated", "forbidden", "invalidInput"])

    def test_a_test_that_did_not_run_counts_for_nothing(self):
        r = self.run_report([self.call("ghost", "GET", "/api/me", 200)], [])
        self.assertIn("positive", self.op(r, "GET /api/me")["gaps"])

    def test_totals_and_result(self):
        calls = [self.call("a", "POST", "/api/auth/login", 200), self.call("a", "POST", "/api/auth/login", 400)]
        r = self.run_report(calls, [("a", None)])
        self.assertEqual(r["totals"]["operations"], 3)
        self.assertEqual(r["totals"]["covered"], 1)
        self.assertEqual(r["totals"]["result"], "not 100%")

    def test_enforce_mode_fails_on_a_gap(self):
        d = Path(tempfile.mkdtemp())
        (d / "openapi.json").write_text(json.dumps(OPENAPI))
        (d / "calls").mkdir()
        (d / "reports").mkdir()
        code = api_coverage.main([
            "--openapi", str(d / "openapi.json"), "--calls", str(d / "calls"),
            "--reports", str(d / "reports"), "--out", str(d / "out"), "--mode", "enforce",
        ])
        self.assertEqual(code, 1)
        self.assertTrue((d / "out" / "report.md").is_file())
        code = api_coverage.main([
            "--openapi", str(d / "openapi.json"), "--calls", str(d / "calls"),
            "--reports", str(d / "reports"), "--out", str(d / "out"),
        ])
        self.assertEqual(code, 0)

    def test_a_filter_refusal_is_matched_by_uri(self):
        calls = [{"testId": UID.format("t"), "method": "GET", "pattern": "UNMATCHED", "status": 401,
                  "uri": "/api/rooms/42"}]
        r = self.run_report(calls, [("t", None)])
        self.assertNotIn("unauthenticated", self.op(r, "GET /api/rooms/{roomId}")["gaps"])

    def test_exempt_operations_need_no_invalid_input_test(self):
        doc = {"paths": {"/api/auth/refresh": {"post": {"parameters": [{"name": "refresh_token", "in": "cookie"}]}}}}
        d = Path(tempfile.mkdtemp())
        (d / "o.json").write_text(json.dumps(doc))
        op = api_coverage.load_operations(d / "o.json")[0]
        self.assertNotIn("invalidInput", op["required"])
        self.assertIn("credential", op["exempt"])

    def test_unique_id_parsing_handles_nested_and_templates(self):
        self.assertEqual(
            api_coverage.test_key_from_unique_id(
                "[engine:junit-jupiter]/[class:a.B]/[nested-class:C]/[test-template:m(int)]/[test-template-invocation:#1]"),
            ("a.B$C", "m"))


if __name__ == "__main__":
    unittest.main()
