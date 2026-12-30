# TRACE: US-S3-F22-002 AC-S3-F22-002-01 AC-S3-F22-002-02 AC-S3-F22-002-03 AC-S3-F22-002-04 AC-S3-F22-002-05
"""TC-S3-F22-002-01 to 002-05: the report helper (tasks T017, T018).

Run from the repository root: python -m unittest discover -s qa/report/tests -p 'test_*.py'
"""
import json
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import pass_rate as pr  # noqa: E402

ALL_CI = ["backend-verify=PASS", "frontend-lint=PASS", "frontend-build=PASS", "frontend-test=PASS", "trace-strict=PASS"]

CATALOGUE = """# Contract
## Part (a): system cases, counted in the pass rate
| ID | Step |
| --- | --- |
| TC-S3-F22-001-01 | J1.1 register |
| TC-S3-F22-001-06 | J1.6 billing |
## Part (b): AC-level cases
| TC-S3-F22-001-25 | not part (a) |
"""


def junit(cases):
    """cases: [(classname, name, outcome)]"""
    body = []
    for cls, name, outcome in cases:
        inner = {"PASS": "", "FAIL": "<failure message='x'/>", "SKIPPED": "<skipped/>"}[outcome]
        body.append(f'<testcase classname="{cls}" name="{name}">{inner}</testcase>')
    return f'<testsuite name="s">{"".join(body)}</testsuite>'


class Fixture:
    def __init__(self, n_pass_acs, n_fail_acs=0, security_fail=False, frontend=False):
        self.dir = Path(tempfile.mkdtemp())
        acs, links, tests = [], [], []
        idx = 0
        for i in range(n_pass_acs + n_fail_acs):
            idx += 1
            ac = f"AC-S1-F02-001-{idx:02d}" if idx < 100 else f"AC-S1-F02-{idx // 100 + 1:03d}-{idx % 100:02d}"
            kind = "security" if (security_fail and i == n_pass_acs) else "positive"
            acs.append({"id": ac, "story_id": "US-S1-F02-001", "kind": kind, "status": "implemented", "title": ac})
            links.append({"id": f"TC-S1-F02-001-{idx:03d}", "class_name": "x.T", "method": f"m{idx}", "ac_ids": [ac]})
            tests.append(("x.T", f"m{idx}", "PASS" if i < n_pass_acs else "FAIL"))
        acs.append({"id": "AC-S1-F02-099-01", "story_id": "US-S1-F02-001", "kind": "positive", "status": "blocked"})
        acs.append({"id": "AC-S3-F22-001-01", "story_id": "US-S3-F22-001", "kind": "positive", "status": "ready"})
        links.append({"id": "TC-S3-F22-001-01", "class_name": "s.J", "method": "j11", "ac_ids": ["AC-S3-F22-001-01"]})
        links.append({"id": "TC-S3-F22-001-06", "class_name": "s.J", "method": "j16", "ac_ids": ["AC-S3-F22-001-01"]})
        tests += [("s.J", "j11", "PASS"), ("s.J", "j16", "SKIPPED")]
        features = [{"id": "S1-F02", "spec_path": "specs/002-identity-session/spec.md"}]
        stories = [{"id": "US-S1-F02-001", "feature": "S1-F02"}, {"id": "US-S3-F22-001", "feature": "S3-F22"}]
        if frontend:
            features.append({"id": "S1-F06", "spec_path": "specs/006-frontend-auth-shell/spec.md"})
            stories.append({"id": "US-S1-F06-001", "feature": "S1-F06"})
            acs.append({"id": "AC-S1-F06-001-01", "story_id": "US-S1-F06-001", "kind": "positive", "status": "implemented"})
        reg = {"features": features, "stories": stories, "acceptance_criteria": acs, "test_links": links}
        (self.dir / "registry.json").write_text(json.dumps(reg), encoding="utf-8")
        (self.dir / "cat.md").write_text(CATALOGUE, encoding="utf-8")
        (self.dir / "TEST-x.xml").write_text(junit(tests), encoding="utf-8")
        steps = [
            {"case_id": "TC-S3-F22-001-01", "outcome": "PASS", "missing": [], "depends_on": []},
            {"case_id": "TC-S3-F22-001-06", "outcome": "BLOCKED", "missing": ["POST /api/finance/billing-batches"], "depends_on": []},
        ]
        (self.dir / "steps.json").write_text(json.dumps(steps), encoding="utf-8")
        (self.dir / "vitest.xml").write_text(junit([("v", "AC-S1-F06-001-01 renders", "PASS")]), encoding="utf-8")

    def args(self, *extra):
        d = self.dir
        base = ["--registry", str(d / "registry.json"), "--catalogue", str(d / "cat.md"),
                "--junit", str(d), "--vitest", str(d / "vitest.xml"), "--steps", str(d / "steps.json"),
                "--commit", "abc123", "--date", "2026-12-31", "--command", "./mvnw verify"]
        return pr.parser().parse_args(base + list(extra))


class OutcomeMapping(unittest.TestCase):
    # TC-S3-F22-002-02
    def test_blocked_step_log_with_skipped_junit_is_blocked_and_counts_as_not_passed(self):
        r = pr.compute(Fixture(10).args("--ci", "backend-verify=PASS"))
        by = {c["id"]: c for c in r["cases"]}
        self.assertEqual(by["TC-S3-F22-001-06"]["outcome"], "BLOCKED")
        self.assertIn("billing-batches", by["TC-S3-F22-001-06"]["detail"])
        self.assertEqual(by["TC-S3-F22-001-01"]["outcome"], "PASS")
        self.assertEqual(r["total"], 12)  # 2 system cases + 10 in-scope ACs; blocked AC is a gap
        self.assertEqual(r["counts"]["PASS"], 11)
        self.assertEqual(r["scope"]["gaps"], {"blocked": 1})
        self.assertNotIn("TC-S3-F22-001-25", by)  # outside part (a)

    def test_ac_with_no_linked_test_is_not_run(self):
        f = Fixture(1)
        reg = json.loads((f.dir / "registry.json").read_text())
        reg["acceptance_criteria"].append({"id": "AC-S1-F02-050-01", "story_id": "US-S1-F02-001", "kind": "positive", "status": "ready"})
        (f.dir / "registry.json").write_text(json.dumps(reg))
        by = {c["id"]: c for c in pr.compute(f.args())["cases"]}
        self.assertEqual(by["AC-S1-F02-050-01"]["outcome"], "NOT RUN")

    def test_linked_test_absent_from_xml_is_not_run(self):
        f = Fixture(1)
        (f.dir / "TEST-x.xml").write_text(junit([("s.J", "j11", "PASS")]))
        by = {c["id"]: c for c in pr.compute(f.args())["cases"]}
        self.assertEqual(by["AC-S1-F02-001-01"]["outcome"], "NOT RUN")

    def test_junit_pass_without_step_log_pass_is_not_trusted(self):
        f = Fixture(1)
        (f.dir / "steps.json").write_text("[]")
        by = {c["id"]: c for c in pr.compute(f.args())["cases"]}
        self.assertEqual(by["TC-S3-F22-001-01"]["outcome"], "NOT RUN")

    def test_frontend_ac_reads_vitest_names(self):
        by = {c["id"]: c for c in pr.compute(Fixture(1, frontend=True).args())["cases"]}
        self.assertEqual(by["AC-S1-F06-001-01"]["outcome"], "PASS")


class RateAndVerdict(unittest.TestCase):
    # TC-S3-F22-002-02: strict "> 95 %" and the critical rule
    def _rate(self, passing, failing, **kw):
        f = Fixture(passing, failing, **kw)
        # Without blocked system cases: mark J1.6 PASS too so only AC cases move the rate.
        (f.dir / "steps.json").write_text(json.dumps([
            {"case_id": "TC-S3-F22-001-01", "outcome": "PASS"},
            {"case_id": "TC-S3-F22-001-06", "outcome": "PASS"}]))
        (f.dir / "TEST-x.xml").write_text((f.dir / "TEST-x.xml").read_text().replace(
            '<testcase classname="s.J" name="j16"><skipped/></testcase>',
            '<testcase classname="s.J" name="j16"></testcase>'))
        defects = {c: "DEF-1" for c in [f"AC-S1-F02-001-{i:02d}" for i in range(1, 100)]}
        (f.dir / "def.json").write_text(json.dumps(defects))
        return pr.compute(f.args("--ci", "backend-verify=PASS", "frontend-lint=PASS", "frontend-build=PASS", "frontend-test=PASS", "trace-strict=PASS", "--defects", str(f.dir / "def.json")))

    def test_exactly_95_percent_is_not_met(self):
        r = self._rate(93, 5)  # 95 of 100 pass (2 system + 93 AC)
        self.assertEqual(r["rate"], 95.0)
        self.assertEqual(r["verdict"], "not met")

    def test_above_95_percent_is_met(self):
        r = self._rate(95, 4)  # 97 of 101 = 96.0
        self.assertGreater(r["rate"], 95.0)
        self.assertEqual(r["verdict"], "met", r["reasons"])

    def test_one_critical_failure_at_99_percent_is_not_met(self):
        r = self._rate(97, 1, security_fail=True)  # 99 of 100, the failing AC is security
        self.assertEqual(r["rate"], 99.0)
        self.assertEqual(r["verdict"], "not met")
        self.assertTrue(any("critical" in x for x in r["reasons"]))

    def test_blocked_system_case_is_critical(self):
        r = pr.compute(Fixture(200).args("--ci", "backend-verify=PASS"))
        self.assertIn("TC-S3-F22-001-06", r["critical_not_pass"])
        self.assertEqual(r["verdict"], "not met")


class ReportHeaderAndGates(unittest.TestCase):
    # TC-S3-F22-002-01
    def test_header_names_commit_commands_and_hashed_files(self):
        f = Fixture(1)
        text = pr.markdown(pr.compute(f.args("--ci", "backend-verify=PASS")))
        self.assertIn("`abc123`", text)
        self.assertIn("`./mvnw verify`", text)
        self.assertRegex(text, r"TEST-x\.xml` `[0-9a-f]{64}`")
        self.assertRegex(text, r"steps\.json` `[0-9a-f]{64}`")

    # TC-S3-F22-002-03
    def test_missing_or_red_ci_makes_the_criterion_not_met(self):
        f = Fixture(1)
        for ci in ([], ["backend-verify=FAIL"]):
            r = pr.compute(f.args("--ci", *ci) if ci else f.args())
            self.assertEqual(r["verdict"], "not met")
            self.assertTrue(any(x.startswith("CI precondition not recorded as PASS") for x in r["reasons"]))

    def test_every_required_ci_component_must_be_present_and_pass(self):
        # Codex finding 6: a partial or wrongly labelled CI list must not satisfy the precondition.
        f = Fixture(200)
        cases = {
            "only backend": ["backend-verify=PASS"],
            "other labels": ["verify=PASS", "frontend=PASS", "trace=PASS"],
            "one red": [*ALL_CI[:-1], "trace-strict=FAIL"],
            "extra label does not replace a missing one": [*ALL_CI[:-1], "lint=PASS"],
        }
        for label, ci in cases.items():
            r = pr.compute(f.args("--ci", *ci))
            self.assertTrue(any(x.startswith("CI precondition") for x in r["reasons"]), label)
        r = pr.compute(f.args("--ci", *ALL_CI))
        self.assertFalse(any(x.startswith("CI precondition") for x in r["reasons"]))
        text = pr.markdown(pr.compute(f.args("--ci", "backend-verify=PASS")))
        self.assertIn("- frontend-lint: NOT RECORDED", text)

    # TC-S3-F22-002-04
    def test_fail_without_defect_link_stops_the_report(self):
        f = Fixture(1, 1)
        with self.assertRaises(pr.ReportError):
            pr.compute(f.args("--ci", "backend-verify=PASS"))
        self.assertEqual(pr.main([*map(str, [])] + self._argv(f)), 2)
        pr.compute(f.args("--ci", "backend-verify=PASS", "--draft"))  # working copy only

    def _argv(self, f):
        d = f.dir
        return ["--registry", str(d / "registry.json"), "--catalogue", str(d / "cat.md"), "--junit", str(d),
                "--steps", str(d / "steps.json"), "--commit", "c", "--date", "d", "--out", str(d / "r.md")]

    # TC-S3-F22-002-05
    def test_benchmarks_listed_or_not_tested(self):
        f = Fixture(1)
        text = pr.markdown(pr.compute(f.args()))
        self.assertIn("NOT TESTED: no benchmark results given", text)
        (f.dir / "b.json").write_text(json.dumps([
            {"name": "SignInPerformanceIT", "figure": "p95 410 ms", "target": "500 ms", "result": "PASS"},
            {"name": "StudentPerformanceIT", "result": "NOT TESTED", "figure": "", "target": "200 ms"}]))
        text = pr.markdown(pr.compute(f.args("--benchmarks", str(f.dir / "b.json"))))
        self.assertIn("| SignInPerformanceIT | p95 410 ms | 500 ms | PASS |", text)
        self.assertIn("NOT TESTED", text)


class JunitMatching(unittest.TestCase):
    # Codex finding 3: parameterized and repeated invocations aggregate like trace.py evaluate_test.
    def _with_cases(self, cases):
        f = Fixture(1)
        (f.dir / "TEST-x.xml").write_text(junit([*cases, ("s.J", "j11", "PASS"), ("s.J", "j16", "SKIPPED")]))
        return {c["id"]: c for c in pr.compute(f.args("--draft"))["cases"]}

    def test_parameterized_invocations_count_for_the_method(self):
        by = self._with_cases([("x.T", "m1(String)[1]", "PASS"), ("x.T", "m1(String)[2]", "PASS")])
        self.assertEqual(by["AC-S1-F02-001-01"]["outcome"], "PASS")

    def test_one_failing_invocation_fails_the_ac(self):
        by = self._with_cases([("x.T", "m1(String)[1]", "PASS"), ("x.T", "m1(String)[2]", "FAIL")])
        self.assertEqual(by["AC-S1-F02-001-01"]["outcome"], "FAIL")

    def test_repeated_invocations_and_no_prefix_collision(self):
        by = self._with_cases([("x.T", "m1[1]", "PASS"), ("x.T", "m10", "FAIL")])
        self.assertEqual(by["AC-S1-F02-001-01"]["outcome"], "PASS")


class VitestNames(unittest.TestCase):
    # Codex finding 4: the AC id is at the start of the leaf name, after any describe prefix.
    def _vitest_outcome(self, cases):
        f = Fixture(1, frontend=True)
        (f.dir / "vitest.xml").write_text(junit(cases))
        return {c["id"]: c for c in pr.compute(f.args("--draft"))["cases"]}["AC-S1-F06-001-01"]["outcome"]

    def test_describe_prefix_in_the_name(self):
        self.assertEqual(self._vitest_outcome([("src/a.test.tsx", "US-S1-F06-001 > AC-S1-F06-001-01 renders", "PASS")]), "PASS")

    def test_nested_describes_and_a_failure(self):
        self.assertEqual(self._vitest_outcome([
            ("src/a.test.tsx", "Shell > US-S1-F06-001 > AC-S1-F06-001-01 renders", "PASS"),
            ("src/a.test.tsx", "Shell > AC-S1-F06-001-01 keeps focus", "FAIL")]), "FAIL")

    def test_leaf_only_name_with_describe_in_classname(self):
        self.assertEqual(self._vitest_outcome([("US-S1-F06-001", "AC-S1-F06-001-01 renders", "PASS")]), "PASS")

    def test_an_ac_id_only_in_a_describe_does_not_count(self):
        self.assertEqual(self._vitest_outcome([("src/a.test.tsx", "AC-S1-F06-001-01 > renders", "PASS")]), "NOT RUN")


if __name__ == "__main__":
    unittest.main()
