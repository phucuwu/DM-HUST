"""Executable self-tests for the traceability checker (stdlib unittest)."""
import importlib.util
import json
import os
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

MODULE = Path(__file__).resolve().parents[1] / "trace.py"
spec = importlib.util.spec_from_file_location("dms_trace", MODULE)
trace = importlib.util.module_from_spec(spec)
spec.loader.exec_module(trace)


class TraceCheckerTests(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.root = Path(self.tmp.name)
        self.write("docs/RoomBA.md", "# PR-RM-01\nBR-RM-03 Room numbers must be unique per building\n")
        self.write("docs/Sprint.csv", "WBS,AC\n1.08,Room number uniqueness\n")
        self.write("specs/004-room/spec.md", "# US-S1-F04-001\n## AC-S1-F04-001-01\nGiven ... When ... Then ...\n")
        self.write("src/main/java/RoomService.java", "class RoomService {\n  // TRACE: US-S1-F04-001 AC-S1-F04-001-01 BR-RM-03\n  void createRoom() {}\n}\n")
        self.write("src/test/java/RoomServiceTest.java", '''package vn.edu.hust.dmhust;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
class RoomServiceTest {
  @Test
  @Tag("AC-S1-F04-001-01")
  @Tag("BR-RM-03")
  void duplicateRoomNumberRejected() {}
}
''')
        self.write("target/surefire-reports/TEST-RoomServiceTest.xml", '''<testsuite tests="1" failures="0">
<testcase classname="vn.edu.hust.dmhust.RoomServiceTest" name="duplicateRoomNumberRejected" time="0.12"/>
</testsuite>''')
        self.registry = {
            "schema_version": 1, "features": [],
            "business_rules": [{"id": "BR-RM-03", "status": "confirmed", "source_refs": [
                {"path": "docs/RoomBA.md", "locator": "BR-RM-03"}]}],
            "stories": [{"id": "US-S1-F04-001", "wbs": ["1.08"], "spec_path": "specs/004-room/spec.md",
                         "source_refs": [{"path": "docs/Sprint.csv", "locator": "1.08"}]}],
            "acceptance_criteria": [{"id": "AC-S1-F04-001-01", "story_id": "US-S1-F04-001",
                                     "given_when_then": "Given a room exists, when same number same building, then reject",
                                     "status": "implemented", "basis": "BR", "br_ids": ["BR-RM-03"],
                                     "approval_ref": "Owner review 123", "source_refs": [
                {"path": "docs/RoomBA.md", "locator": "BR-RM-03"}]}],
            "code_links": [{"id": "CODE-RM-001", "path": "src/main/java/RoomService.java",
                            "symbol": "RoomService#createRoom", "ac_ids": ["AC-S1-F04-001-01"],
                            "br_ids": ["BR-RM-03"]}],
            "test_links": [{"id": "TC-S1-F04-001-01", "path": "src/test/java/RoomServiceTest.java",
                            "class_name": "vn.edu.hust.dmhust.RoomServiceTest", "method": "duplicateRoomNumberRejected",
                            "level": "unit", "ac_ids": ["AC-S1-F04-001-01"], "br_ids": ["BR-RM-03"]}],
            "db_links": [], "design_links": [], "delivery_links": []
        }
        self.write("docs/traceability/registry.json", json.dumps(self.registry))

    def tearDown(self):
        self.tmp.cleanup()

    def write(self, rel, content):
        path = self.root / rel
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(content, encoding="utf-8")

    def test_valid_registry_and_junit_success(self):
        self.assertEqual(trace.validate(self.root, self.registry, strict=True), [])
        ev = trace.evidence(self.registry, [self.root / "target/surefire-reports"])
        self.assertEqual(ev["ac_results"]["AC-S1-F04-001-01"]["verdict"], "PASSED")
        self.assertEqual(ev["br_results"]["BR-RM-03"]["verdict"], "PASSED")

    def test_failed_junit_test_maps_back_to_br_and_source(self):
        self.write("target/surefire-reports/TEST-RoomServiceTest.xml", '''<testsuite><testcase classname="vn.edu.hust.dmhust.RoomServiceTest" name="duplicateRoomNumberRejected">
<failure message="expected 409 but got 201"/></testcase></testsuite>''')
        ev = trace.evidence(self.registry, [self.root / "target/surefire-reports"])
        self.assertEqual(ev["ac_results"]["AC-S1-F04-001-01"]["verdict"], "FAILED")
        trace.save_evidence(ev, self.registry, self.root / "target/traceability")
        report = (self.root / "target/traceability/trace-evidence.md").read_text()
        self.assertIn("BR-RM-03", report)
        self.assertIn("docs/RoomBA.md", report)
        self.assertIn("src/main/java/RoomService.java", report)
        self.assertIn("expected 409", report)

    def test_missing_method_tag_is_not_counted(self):
        test_file = self.root / "src/test/java/RoomServiceTest.java"
        test_file.write_text(test_file.read_text().replace('@Tag("BR-RM-03")\n', ''), encoding="utf-8")
        errors = trace.validate(self.root, self.registry, strict=True)
        self.assertTrue(any("missing method-level @Tag" in error for error in errors), errors)

    def test_incomplete_implemented_ac_is_blocked(self):
        self.registry["test_links"] = []
        errors = trace.validate(self.root, self.registry, strict=True)
        self.assertTrue(any("no linked automated test" in error for error in errors), errors)

    def test_impact_reverse_lookup(self):
        result = trace.impact(self.registry, "br", "BR-RM-03")
        self.assertEqual(result["us_ids"], ["US-S1-F04-001"])
        self.assertEqual(result["ac_ids"], ["AC-S1-F04-001-01"])
        self.assertEqual(result["affected_links"]["test_links"][0]["id"], "TC-S1-F04-001-01")
        result2 = trace.impact(self.registry, "test", "vn.edu.hust.dmhust.RoomServiceTest#duplicateRoomNumberRejected")
        self.assertEqual(result2["ac_ids"], ["AC-S1-F04-001-01"])

    def test_source_lock_detects_changed_ba_file(self):
        lock = self.root / "docs/traceability/source-lock.json"
        trace.lock_sources(self.root, self.registry, lock, "Owner-approved baseline")
        self.assertEqual(trace.check_lock(self.root, self.registry, lock), [])
        self.write("docs/RoomBA.md", "# Changed\nBR-RM-03 New wording\n")
        self.assertTrue(any("SOURCE_DRIFT" in issue for issue in trace.check_lock(self.root, self.registry, lock)))

    def _add_sprint2_source(self):
        self.write("docs/Sprint2.md", "# Approved scope\n## Approval record\nBA approved the business scope.\n")
        self.registry["source_documents"] = [{
            "id": "SRC-S2-ACC", "status": "approved",
            "approval_ref": "docs/Sprint2.md#approval-record",
            "source_refs": [{"path": "docs/Sprint2.md", "locator": "# Approved scope"}]
        }]

    def test_source_without_implementation_acs_is_validated_and_locked(self):
        self._add_sprint2_source()
        self.assertEqual(trace.validate(self.root, self.registry, strict=True), [])
        self.assertIn("docs/Sprint2.md", trace.source_paths(self.registry))
        matrix = trace.render_matrix(self.registry)
        self.assertIn("SRC-S2-ACC | approved | `docs/Sprint2.md`", matrix)
        self.assertIn("no implementation coverage", matrix)
        lock = self.root / "docs/traceability/source-lock.json"
        trace.lock_sources(self.root, self.registry, lock, "Reviewed source snapshot")
        self.assertEqual(trace.check_lock(self.root, self.registry, lock), [])
        self.write("docs/Sprint2.md", "# Approved scope\nChanged policy\n")
        self.assertTrue(any("SOURCE_DRIFT docs/Sprint2.md" in e
                            for e in trace.check_lock(self.root, self.registry, lock)))

    def test_adding_source_document_requires_a_lock_update(self):
        lock = self.root / "docs/traceability/source-lock.json"
        trace.lock_sources(self.root, self.registry, lock, "Reviewed source snapshot")
        self._add_sprint2_source()
        self.assertTrue(any("Source path set changed" in e
                            for e in trace.check_lock(self.root, self.registry, lock)))

    def test_source_document_rejects_missing_file_locator_and_approval(self):
        self._add_sprint2_source()
        doc = self.registry["source_documents"][0]
        doc["source_refs"][0]["locator"] = "Absent heading"
        del doc["approval_ref"]
        errors = trace.validate(self.root, self.registry, strict=True)
        self.assertTrue(any("locator" in e for e in errors), errors)
        self.assertTrue(any("human decision reference" in e for e in errors), errors)
        (self.root / "docs/Sprint2.md").unlink()
        self.assertTrue(any("file missing" in e
                            for e in trace.validate(self.root, self.registry, strict=True)))

    def test_source_approval_must_resolve_to_a_markdown_heading(self):
        self._add_sprint2_source()
        self.write("docs/Sprint 2 decisions.md",
                   "## 6. Revision history ##\n"
                   "The phrase missing-decision is ordinary text.\n"
                   "```md\n## Example approval\n```\n")
        doc = self.registry["source_documents"][0]
        for status in ("approved", "scope_confirmed"):
            doc["status"] = status
            for reference, expected in (
                (True, "expected a recorded human decision reference"),
                ({"path": "docs/Sprint2.md"}, "expected a recorded human decision reference"),
                ("docs/Sprint2.md", "expected a recorded human decision reference"),
                ("docs/does-not-exist.md#nonexistent-decision", "file missing"),
                ("docs/Sprint 2 decisions.md#missing-decision", "heading anchor"),
                ("docs/Sprint 2 decisions.md#example-approval", "heading anchor"),
            ):
                with self.subTest(status=status, reference=reference):
                    doc["approval_ref"] = reference
                    errors = trace.validate(self.root, self.registry, strict=True)
                    self.assertTrue(any(e.startswith("SRC-S2-ACC: approval_ref:") and expected in e
                                        for e in errors), errors)
            doc["approval_ref"] = "docs/Sprint 2 decisions.md#6-revision-history"
            self.assertEqual(trace.validate(self.root, self.registry, strict=True), [])

    def test_source_document_rejects_invalid_collection_duplicate_id_and_status(self):
        self.registry["source_documents"] = {}
        self.assertIn("source_documents must be an array",
                      trace.validate(self.root, self.registry, strict=True))
        self._add_sprint2_source()
        self.registry["source_documents"][0]["status"] = "implemented"
        self.registry["source_documents"].append(self.registry["source_documents"][0].copy())
        errors = trace.validate(self.root, self.registry, strict=True)
        self.assertTrue(any("duplicate id" in e for e in errors), errors)
        self.assertTrue(any("source status must be" in e for e in errors), errors)

    def test_source_lock_ignores_line_endings_but_not_content(self):
        # A checkout with CRLF (Windows autocrlf) and one with LF (Linux CI) hold the same
        # reviewed text; the lock must agree on both, and still catch a real edit.
        lock = self.root / "docs/traceability/source-lock.json"
        (self.root / "docs/RoomBA.md").write_bytes(
            b"# PR-RM-01\nBR-RM-03 Room numbers must be unique per building\n")
        trace.lock_sources(self.root, self.registry, lock, "Owner-approved baseline")
        (self.root / "docs/RoomBA.md").write_bytes(
            b"# PR-RM-01\r\nBR-RM-03 Room numbers must be unique per building\r\n")
        self.assertEqual(trace.check_lock(self.root, self.registry, lock), [])
        (self.root / "docs/RoomBA.md").write_bytes(
            b"# PR-RM-01\r\nBR-RM-03 Room numbers may repeat per building\r\n")
        self.assertTrue(any("SOURCE_DRIFT" in issue for issue in trace.check_lock(self.root, self.registry, lock)))

    def test_non_br_wbs_acceptance_without_fake_rule(self):
        ac = self.registry["acceptance_criteria"][0]
        ac.update({"basis": "WBS", "br_ids": [], "source_refs": [{"path": "docs/Sprint.csv", "locator": "1.08"}]})
        self.registry["code_links"][0]["br_ids"] = []
        self.registry["test_links"][0]["br_ids"] = []
        self.registry["business_rules"] = []
        self.assertEqual(trace.validate(self.root, self.registry, strict=True), [])



    def _technical_ac_without_code(self):
        """A TECHNICAL AC whose implementation is configuration, linked by a delivery link only."""
        ac = self.registry["acceptance_criteria"][0]
        ac.update({"basis": "TECHNICAL", "br_ids": [], "source_refs": [{"path": "docs/Sprint.csv", "locator": "1.08"}]})
        self.registry["code_links"] = []
        self.registry["test_links"][0]["br_ids"] = []
        self.registry["business_rules"] = []
        self.write("src/main/resources/application.yml", "dms:\n  docs:\n    public: false\n")

    def test_implemented_technical_ac_without_any_implementation_link_is_blocked(self):
        # Decision 06-approval-record.md Q6 A: configuration links replace code links, but some
        # implementation link is still required.
        self._technical_ac_without_code()
        errors = trace.validate(self.root, self.registry, strict=True)
        self.assertTrue(any("no linked code" in error for error in errors), errors)

    def test_implemented_technical_ac_accepts_a_delivery_link_instead_of_code(self):
        self._technical_ac_without_code()
        self.registry["delivery_links"].append({"id": "DELIVERY-RM-002", "path": "src/main/resources/application.yml",
                                               "kind": "profile", "ac_ids": ["AC-S1-F04-001-01"], "br_ids": []})
        self.assertEqual(trace.validate(self.root, self.registry, strict=True), [])

    def test_implemented_technical_ac_accepts_a_db_link_instead_of_code(self):
        self._technical_ac_without_code()
        self.write("db/changelog/001.xml", '<changeSet id="room-001" author="t"/>\n')
        self.registry["db_links"].append({"id": "DB-RM-001", "path": "db/changelog/001.xml", "changeset": "room-001",
                                         "ac_ids": ["AC-S1-F04-001-01"], "br_ids": []})
        self.assertEqual(trace.validate(self.root, self.registry, strict=True), [])

    def test_implemented_br_ac_still_needs_code_even_with_a_delivery_link(self):
        self.write(".github/workflows/room-ci.yml", "name: Room checks\n")
        self.registry["code_links"] = []
        self.registry["delivery_links"].append({"id": "DELIVERY-RM-003", "path": ".github/workflows/room-ci.yml",
                                               "kind": "ci", "ac_ids": ["AC-S1-F04-001-01"], "br_ids": []})
        errors = trace.validate(self.root, self.registry, strict=True)
        self.assertTrue(any("no linked code" in error for error in errors), errors)

    def test_delivery_asset_can_be_traced_back_to_ac(self):
        self.write(".github/workflows/room-ci.yml", "name: Room checks\n")
        self.registry["delivery_links"].append({"id": "DELIVERY-RM-001", "path": ".github/workflows/room-ci.yml",
                                               "kind": "ci", "ac_ids": ["AC-S1-F04-001-01"],
                                               "br_ids": ["BR-RM-03"]})
        self.assertEqual(trace.validate(self.root, self.registry, strict=True), [])
        result = trace.impact(self.registry, "file", ".github/workflows/room-ci.yml")
        self.assertEqual(result["ac_ids"], ["AC-S1-F04-001-01"])
        self.assertEqual(result["affected_links"]["delivery_links"][0]["kind"], "ci")


    def test_skipped_junit_does_not_count_as_passed(self):
        self.write("target/surefire-reports/TEST-RoomServiceTest.xml", '''<testsuite><testcase classname="vn.edu.hust.dmhust.RoomServiceTest" name="duplicateRoomNumberRejected">
<skipped message="disabled"/></testcase></testsuite>''')
        ev = trace.evidence(self.registry, [self.root / "target/surefire-reports"])
        self.assertEqual(ev["ac_results"]["AC-S1-F04-001-01"]["verdict"], "SKIPPED")

    def test_not_run_junit_does_not_count_as_passed(self):
        (self.root / "target/surefire-reports/TEST-RoomServiceTest.xml").unlink()
        ev = trace.evidence(self.registry, [self.root / "target/surefire-reports"])
        self.assertEqual(ev["ac_results"]["AC-S1-F04-001-01"]["verdict"], "NOT_RUN")
        self.assertTrue(ev["issues"])

    def test_orphan_business_rule_is_rejected_in_strict_mode(self):
        self.registry["business_rules"].append({"id": "BR-RM-02", "status": "confirmed", "source_refs": [
            {"path": "docs/RoomBA.md", "locator": "BR-RM-03"}]})
        errors = trace.validate(self.root, self.registry, strict=True)
        self.assertTrue(any("registered confirmed BR is orphaned" in x for x in errors), errors)

    def test_generated_matrix_and_reverse_exact_source_locator(self):
        md = trace.render_matrix(self.registry)
        self.assertIn("US-S1-F04-001", md)
        self.assertIn("AC-S1-F04-001-01", md)
        self.assertIn("BR-RM-03", md)
        self.assertIn("src/main/java/RoomService.java", md)
        rev = trace.impact(self.registry, "br", "BR-RM-03")
        self.assertTrue(any(x["locator"] == "BR-RM-03" and x["path"] == "docs/RoomBA.md"
                            for x in rev["source_references"]))

    def test_cli_evidence_fails_and_writes_report_on_failed_test(self):
        self.write("target/surefire-reports/TEST-RoomServiceTest.xml", '''<testsuite><testcase classname="vn.edu.hust.dmhust.RoomServiceTest" name="duplicateRoomNumberRejected">
<failure message="expected 409 but got 201"/></testcase></testsuite>''')
        trace.lock_sources(self.root, self.registry, self.root / "docs/traceability/source-lock.json", "reviewed PR")
        cmd = [sys.executable, str(MODULE), "evidence", "--root", str(self.root), "--strict"]
        result = subprocess.run(cmd, capture_output=True, text=True, check=False)
        self.assertEqual(result.returncode, 1)
        report = self.root / "target/traceability/trace-evidence.md"
        self.assertTrue(report.is_file())
        self.assertIn("FAILED", report.read_text(encoding="utf-8"))

    def test_cli_matrix_check_detects_staleness(self):
        self.write("docs/traceability/registry.json", json.dumps(self.registry))
        out = self.root / "docs/traceability"
        cmd = [sys.executable, str(MODULE), "matrix", "--root", str(self.root), "--out", "docs/traceability"]
        self.assertEqual(subprocess.run(cmd, capture_output=True, text=True).returncode, 0)
        self.assertEqual(subprocess.run(cmd + ["--check"], capture_output=True, text=True).returncode, 0)
        (out / "TRACEABILITY.md").write_text("stale!", encoding="utf-8")
        self.assertEqual(subprocess.run(cmd + ["--check"], capture_output=True, text=True).returncode, 1)


    def _monorepo_registry(self):
        self.write("backend/docs/RoomBA.md", "BR-RM-03 Room numbers must be unique per building\n")
        reg = json.loads(json.dumps(self.registry))
        reg["business_rules"][0]["source_refs"] = [{"path": "backend/docs/RoomBA.md", "locator": "BR-RM-03"}]
        reg["acceptance_criteria"][0]["source_refs"] = [{"path": "backend/docs/RoomBA.md", "locator": "BR-RM-03"}]
        return reg

    def test_monorepo_source_rejected_by_default(self):
        errors = trace.validate(self.root, self._monorepo_registry(), strict=False)
        self.assertTrue(any("source path must point into existing docs" in e for e in errors), errors)

    def test_monorepo_source_prefix_opt_in(self):
        reg = self._monorepo_registry()
        old = trace.SOURCE_PREFIXES
        try:
            trace.SOURCE_PREFIXES = ("docs/", "backend/docs/")
            self.assertEqual(trace.validate(self.root, reg, strict=False), [])
            reg["business_rules"][0]["source_refs"][0]["locator"] = "BR-RM-99"
            errors = trace.validate(self.root, reg, strict=False)
            self.assertTrue(any("not found" in e for e in errors), errors)
        finally:
            trace.SOURCE_PREFIXES = old

    def test_cli_impact_prints_vietnamese_on_a_non_utf8_console(self):
        # A Windows console defaults to a legacy code page; cp1252 reproduces that on any OS.
        reg = json.loads(json.dumps(self.registry))
        reg["business_rules"][0]["source_refs"][0]["locator"] = "BR-RM-03 Số phòng"
        self.write("docs/traceability/registry.json", json.dumps(reg))
        cmd = [sys.executable, str(MODULE), "impact", "--root", str(self.root), "--br", "BR-RM-03"]
        env = dict(os.environ, PYTHONIOENCODING="cp1252")
        result = subprocess.run(cmd, capture_output=True, env=env)
        self.assertEqual(result.returncode, 0, result.stderr.decode("utf-8", "replace"))
        self.assertIn("Số phòng", result.stdout.decode("utf-8"))

    def test_cli_source_prefix_rejects_escaping_path(self):
        cmd = [sys.executable, str(MODULE), "validate", "--root", str(self.root), "--source-prefix", "../x/"]
        result = subprocess.run(cmd, capture_output=True, text=True)
        self.assertEqual(result.returncode, 2)


    def test_sprint2_story_ac_and_test_ids_validate(self):
        for rel in ("specs/004-room/spec.md", "src/main/java/RoomService.java",
                    "src/test/java/RoomServiceTest.java"):
            path = self.root / rel
            path.write_text(path.read_text(encoding="utf-8").replace("S1-F04", "S2-F12"), encoding="utf-8")
        registry = json.loads(json.dumps(self.registry).replace("S1-F04", "S2-F12"))
        self.assertEqual(trace.validate(self.root, registry, strict=True), [])

    def test_sprint3_story_ac_and_test_ids_validate(self):
        for rel in ("specs/004-room/spec.md", "src/main/java/RoomService.java",
                    "src/test/java/RoomServiceTest.java"):
            path = self.root / rel
            path.write_text(path.read_text(encoding="utf-8").replace("S1-F04", "S3-F19"), encoding="utf-8")
        registry = json.loads(json.dumps(self.registry).replace("S1-F04", "S3-F19"))
        self.assertEqual(trace.validate(self.root, registry, strict=True), [])

    def test_feature_id_patterns_accept_sprints_1_to_3_only(self):
        for good in ("US-S1-F04-001", "US-S2-F12-009", "US-S3-F19-001"):
            self.assertIsNotNone(trace.US_RE.fullmatch(good), good)
        for good in ("AC-S1-F04-001-01", "AC-S2-F12-009-02", "AC-S3-F23-001-01"):
            self.assertIsNotNone(trace.AC_RE.fullmatch(good), good)
        for good in ("TC-S1-F04-001-01", "TC-S2-F12-009-01", "TC-S2-F12-009-001", "TC-S3-F22-001-01"):
            self.assertIsNotNone(trace.TEST_RE.fullmatch(good), good)
        for bad in ("US-S4-F01-001", "US-S0-F01-001", "US-S2-F1-001", "US-S02-F12-001"):
            self.assertIsNone(trace.US_RE.fullmatch(bad), bad)
        for bad in ("AC-S4-F01-001-01", "AC-S2-F12-009-2", "AC-S2-F12-9-01"):
            self.assertIsNone(trace.AC_RE.fullmatch(bad), bad)
        self.assertIsNone(trace.TEST_RE.fullmatch("TC-S4-F01-001-01"))

    def test_business_rule_ids_accept_sprint2_source_ids_only(self):
        for good in ("BR-RM-03", "BR-AUTH-195", "BR-S2-ACC-01", "BR-S2-APP-01", "BR-S2-PAY-02",
                     "BR-S2-NOT-01", "BR-S2-ACC-123"):
            self.assertIsNotNone(trace.BR_RE.fullmatch(good), good)
        for bad in ("BR-S2-XYZ-01", "BR-S2-ACC-1", "BR-S2-ACC-1234", "BR-S3-ACC-01", "BR-S2-acc-01",
                    "BR-S2-ACC", "BR-S2-RES-01"):
            self.assertIsNone(trace.BR_RE.fullmatch(bad), bad)

    def test_sprint2_business_rule_validates_and_bad_one_is_reported(self):
        self.write("docs/RoomBA.md", (self.root / "docs/RoomBA.md").read_text(encoding="utf-8")
                   + "BR-S2-ACC-01 Email the initial temporary password\n")
        self.registry["business_rules"].append({"id": "BR-S2-ACC-01", "status": "draft", "source_refs": [
            {"path": "docs/RoomBA.md", "locator": "BR-S2-ACC-01"}]})
        self.assertEqual(trace.validate(self.root, self.registry, strict=False), [])
        self.registry["business_rules"].append({"id": "BR-S2-XYZ-01", "status": "draft", "source_refs": [
            {"path": "docs/RoomBA.md", "locator": "BR-S2-ACC-01"}]})
        self.assertIn("Invalid BR ID format: BR-S2-XYZ-01",
                      trace.validate(self.root, self.registry, strict=False))

if __name__ == "__main__":
    unittest.main()
