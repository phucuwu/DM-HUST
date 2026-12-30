#!/usr/bin/env python3
# TRACE: US-S3-F22-002 AC-S3-F22-002-01 AC-S3-F22-002-02 AC-S3-F22-002-03 AC-S3-F22-002-04 AC-S3-F22-002-05
"""Test execution report and pass rate of one release-candidate run (S3-F22, WBS 3.04).

Rules (spec AC-S3-F22-002-02, record S3-02 Q-3; data-model.md "Outcome"):

* Catalogue = (a) the system cases of contracts/system-test-catalogue.md part (a)
  + (b) one AC-level case per AC in the release scope (default: S1 and S2 ACs whose registry
  status is ready, in_progress or implemented).
* Outcomes: PASS, FAIL, BLOCKED, SKIPPED, NOT RUN. Only PASS counts as passed; every case
  counts in the denominator.
* An AC-level case is PASS only if at least one test is linked and every linked test passed.
* Verdict "met" only if the CI precondition is PASS, the rate is strictly above 95 % and no
  critical case (every system case; every in-scope AC of kind security) is other than PASS.
* A FAIL without a defect link stops the report (AC-S3-F22-002-04) unless --draft.

Python standard library only. Usage: see qa/README.md.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import re
import sys
import xml.etree.ElementTree as ET
from dataclasses import dataclass, field
from pathlib import Path

PASS, FAIL, BLOCKED, SKIPPED, NOT_RUN = "PASS", "FAIL", "BLOCKED", "SKIPPED", "NOT RUN"
OUTCOMES = (PASS, FAIL, BLOCKED, SKIPPED, NOT_RUN)
DEFAULT_SCOPE_STATUSES = ("ready", "in_progress", "implemented")
DEFAULT_SCOPE_SPRINTS = ("S1", "S2")
THRESHOLD = 95.0
# The CI precondition of contracts/reports.md section 2: every component, each PASS. Any other
# label is recorded but never stands in for one of these.
REQUIRED_CI = ("backend-verify", "frontend-lint", "frontend-build", "frontend-test", "trace-strict")
SYSTEM_CASE_RE = re.compile(r"^\|\s*(TC-S3-F22-001-\d{2})\s*\|\s*([^|]+?)\s*\|")
AC_ID_RE = re.compile(r"\bAC-S\d-F\d{2}-\d{3}-\d{2}\b")


class ReportError(Exception):
    """The report cannot be produced as asked (for example a FAIL without a defect link)."""


@dataclass
class Case:
    id: str
    part: str  # "a" system case, "b" AC-level case
    title: str
    critical: bool
    outcome: str = NOT_RUN
    detail: str = ""
    defect: str | None = None
    tests: list[str] = field(default_factory=list)


# ---------------------------------------------------------------- inputs


def sha256(path: Path) -> str:
    return hashlib.sha256(path.read_bytes()).hexdigest()


def junit_results(paths: list[Path]) -> tuple[dict[str, str], list[Path]]:
    """{"class#method": PASS|FAIL|SKIPPED} from JUnit XML files or directories of them."""
    results: dict[str, str] = {}
    files: list[Path] = []
    for p in paths:
        if p.is_dir():
            files.extend(sorted(p.glob("TEST-*.xml")))
        elif p.is_file():
            files.append(p)
    for f in files:
        root = ET.parse(f).getroot()
        for tc in root.iter("testcase"):
            key = f"{tc.get('classname', '')}#{tc.get('name', '')}"
            if tc.find("failure") is not None or tc.find("error") is not None:
                outcome = FAIL
            elif tc.find("skipped") is not None:
                outcome = SKIPPED
            else:
                outcome = PASS
            # A method seen twice (re-run) keeps the worse outcome.
            prev = results.get(key)
            results[key] = outcome if prev is None else worst(prev, outcome)
    return results, files


def vitest_results(paths: list[Path]) -> tuple[dict[str, list[str]], list[Path]]:
    """{AC id: [outcomes]} from Vitest JUnit XML: a test counts for an AC when its own (leaf) name
    starts with the AC id (frontend/AGENTS.md). Vitest writes the describe chain into the
    testcase name, joined by " > " (``US-… > AC-… does x``); newer reporters may move it into
    ``classname`` and keep only the leaf. Both forms give the leaf, the text after the last " > "."""
    by_ac: dict[str, list[str]] = {}
    files = [p for p in paths if p.is_file()]
    for f in files:
        for tc in ET.parse(f).getroot().iter("testcase"):
            name = tc.get("name", "").strip()
            leaf = name.rsplit(" > ", 1)[-1].strip()
            m = AC_ID_RE.match(leaf)
            if not m:
                continue
            if tc.find("failure") is not None or tc.find("error") is not None:
                outcome = FAIL
            elif tc.find("skipped") is not None:
                outcome = SKIPPED
            else:
                outcome = PASS
            by_ac.setdefault(m.group(0), []).append(outcome)
    return by_ac, files


def junit_outcome(junit: dict[str, str], link: dict) -> str | None:
    """Outcome of one registry test link, aggregated like trace.py ``evaluate_test``: an explicit
    ``junit_case_name`` matches exactly; otherwise the method name matches itself and every
    parameterized or repeated invocation (``method(String)[1]``, ``method[2]``). Worst wins;
    ``None`` when no testcase matches."""
    cls, method, explicit = link["class_name"], link["method"], link.get("junit_case_name")
    found = None
    for key, outcome in junit.items():
        k_cls, _, name = key.partition("#")
        if k_cls != cls:
            continue
        if (name == explicit) if explicit else (
            name == method or name.startswith(method + "(") or name.startswith(method + "[")
        ):
            found = outcome if found is None else worst(found, outcome)
    return found


def worst(a: str, b: str) -> str:
    order = {FAIL: 0, BLOCKED: 1, SKIPPED: 2, NOT_RUN: 3, PASS: 4}
    return a if order[a] <= order[b] else b


def steps_log(path: Path | None) -> dict[str, dict]:
    if not path or not path.is_file():
        return {}
    return {e["case_id"]: e for e in json.loads(path.read_text(encoding="utf-8"))}


def system_cases(catalogue: Path) -> list[Case]:
    """Part (a) rows of the catalogue table, between '## Part (a)' and the next '## '."""
    cases, inside = [], False
    for line in catalogue.read_text(encoding="utf-8").splitlines():
        if line.startswith("## "):
            inside = line.startswith("## Part (a)")
            continue
        m = SYSTEM_CASE_RE.match(line) if inside else None
        if m:
            cases.append(Case(m.group(1), "a", m.group(2), critical=True))
    if not cases:
        raise ReportError(f"No part (a) system cases found in {catalogue}")
    return cases


# ---------------------------------------------------------------- outcomes


def system_outcome(case: Case, links: list[dict], junit: dict[str, str], steps: dict[str, dict]) -> None:
    mine = [l for l in links if l["id"] == case.id]
    tests = [f"{l['class_name']}#{l['method']}" for l in mine]
    case.tests = tests
    step = steps.get(case.id)
    results = [o for o in (junit_outcome(junit, l) for l in mine) if o is not None]
    if step and step.get("outcome") == BLOCKED:
        case.outcome = BLOCKED
        case.detail = "missing: " + ", ".join(step.get("missing") or ["(dependency)"])
        if FAIL in results:
            case.outcome, case.detail = FAIL, "JUnit failure after a BLOCKED log entry"
        return
    if not tests:
        case.outcome, case.detail = NOT_RUN, "no test linked in the registry"
        return
    if not results:
        case.outcome, case.detail = NOT_RUN, "linked test absent from every XML"
        return
    outcome = PASS
    for r in results:
        outcome = worst(outcome, r)
    if outcome == PASS and (not step or step.get("outcome") != PASS):
        # JUnit green without the step log saying PASS is not trusted as a system pass.
        outcome, case.detail = NOT_RUN, "no PASS entry in the step log"
    case.outcome = outcome


def ac_outcome(case: Case, links: list[dict], junit: dict[str, str], vitest: dict[str, list[str]], frontend: bool) -> None:
    if frontend:
        results = vitest.get(case.id, [])
        case.tests = [f"vitest:{case.id} ({len(results)})"] if results else []
    else:
        mine = [l for l in links if case.id in l.get("ac_ids", [])]
        tests = [f"{l['class_name']}#{l['method']}" for l in mine]
        case.tests = tests
        if not tests:
            case.outcome, case.detail = NOT_RUN, "no test linked in the registry"
            return
        found = [(t, junit_outcome(junit, l)) for t, l in zip(tests, mine)]
        results = [o for _, o in found if o is not None]
        missing = [t for t, o in found if o is None]
        if missing and not results:
            case.outcome, case.detail = NOT_RUN, "linked tests absent from every XML"
            return
        if missing:
            results.append(NOT_RUN)
            case.detail = f"{len(missing)} linked test(s) did not run"
    if not results:
        case.outcome, case.detail = NOT_RUN, case.detail or "no test linked"
        return
    outcome = PASS
    for r in results:
        outcome = worst(outcome, r)
    case.outcome = outcome


# ---------------------------------------------------------------- report


def compute(args) -> dict:
    registry = json.loads(Path(args.registry).read_text(encoding="utf-8"))
    links = registry.get("test_links", [])
    junit, junit_files = junit_results([Path(p) for p in args.junit])
    vitest, vitest_files = vitest_results([Path(p) for p in args.vitest])
    steps = steps_log(Path(args.steps) if args.steps else None)
    defects = json.loads(Path(args.defects).read_text(encoding="utf-8")) if args.defects else {}

    cases = system_cases(Path(args.catalogue))
    for c in cases:
        system_outcome(c, links, junit, steps)

    frontend_features = {
        f["id"] for f in registry.get("features", []) if "frontend" in f.get("spec_path", "")
    }
    story_feature = {s["id"]: s.get("feature") for s in registry.get("stories", [])}
    statuses = tuple(args.scope_status or DEFAULT_SCOPE_STATUSES)
    sprints = tuple(args.scope_sprint or DEFAULT_SCOPE_SPRINTS)
    gaps: dict[str, int] = {}
    for ac in registry.get("acceptance_criteria", []):
        sprint = ac["id"].split("-")[1]
        if sprint not in sprints:
            continue
        if ac["status"] not in statuses:
            gaps[ac["status"]] = gaps.get(ac["status"], 0) + 1
            continue
        c = Case(ac["id"], "b", ac.get("title") or ac["id"], critical=ac.get("kind") == "security")
        ac_outcome(c, links, junit, vitest, story_feature.get(ac["story_id"]) in frontend_features)
        cases.append(c)

    for c in cases:
        c.defect = defects.get(c.id)
        if c.outcome == FAIL and not c.defect and not args.draft:
            raise ReportError(f"{c.id} FAILED without a defect link (AC-S3-F22-002-04); give --defects")

    counts = {o: sum(1 for c in cases if c.outcome == o) for o in OUTCOMES}
    total = len(cases)
    rate = round(100.0 * counts[PASS] / total, 1) if total else 0.0
    critical_not_pass = [c.id for c in cases if c.critical and c.outcome != PASS]
    ci = dict(item.split("=", 1) for item in (args.ci or []))
    ci_missing = [c for c in REQUIRED_CI if ci.get(c) != PASS]
    reasons = []
    if ci_missing:
        reasons.append("CI precondition not recorded as PASS: " + ", ".join(ci_missing))
    if not (100.0 * counts[PASS] / total > THRESHOLD if total else False):
        reasons.append(f"pass rate {rate} % is not above {THRESHOLD} %")
    if critical_not_pass:
        reasons.append(f"{len(critical_not_pass)} critical case(s) not PASS")
    return {
        "commit": args.commit,
        "date": args.date,
        "environment": args.environment,
        "commands": args.command or [],
        "files": {str(p): sha256(p) for p in [*junit_files, *vitest_files] + ([Path(args.steps)] if args.steps and Path(args.steps).is_file() else [])},
        "ci": ci,
        "scope": {"statuses": list(statuses), "sprints": list(sprints), "gaps": gaps},
        "counts": counts,
        "counts_by_part": {
            part: {o: sum(1 for c in cases if c.part == part and c.outcome == o) for o in OUTCOMES}
            for part in ("a", "b")
        },
        "total": total,
        "rate": rate,
        "critical_not_pass": critical_not_pass,
        "verdict": "met" if not reasons else "not met",
        "reasons": reasons,
        "cases": [c.__dict__ for c in cases],
        "benchmarks": json.loads(Path(args.benchmarks).read_text(encoding="utf-8")) if args.benchmarks else None,
    }


def markdown(r: dict) -> str:
    out = [f"# Test execution report: S3-F22 (WBS 3.04), {r['date']}", ""]
    out += ["## 1. Run", "", f"- Commit: `{r['commit']}`", f"- Environment: {r['environment']}", "- Commands:"]
    out += [f"  - `{c}`" for c in r["commands"]] or ["  - (none given)"]
    out += ["- XML and log files (SHA-256):"]
    out += [f"  - `{p}` `{h}`" for p, h in r["files"].items()] or ["  - (none)"]
    out += ["", "## 2. CI precondition", ""]
    out += [f"- {k}: {r['ci'].get(k, 'NOT RECORDED')}" for k in REQUIRED_CI]
    out += [f"- {k}: {v} (not a required component)" for k, v in r["ci"].items() if k not in REQUIRED_CI]
    out += ["", "## 3. Release scope", "", f"- Rule: sprints {', '.join(r['scope']['sprints'])}, statuses {', '.join(r['scope']['statuses'])}"]
    out += ["- Known gaps (outside the scope): " + (", ".join(f"{k} {v}" for k, v in sorted(r["scope"]["gaps"].items())) or "none")]
    out += ["", "## 4. Counts", "", "| Part | PASS | FAIL | BLOCKED | SKIPPED | NOT RUN |", "| --- | ---: | ---: | ---: | ---: | ---: |"]
    for part, label in (("a", "(a) system cases"), ("b", "(b) AC-level cases")):
        c = r["counts_by_part"][part]
        out.append(f"| {label} | {c[PASS]} | {c[FAIL]} | {c[BLOCKED]} | {c[SKIPPED]} | {c[NOT_RUN]} |")
    c = r["counts"]
    out.append(f"| **all** | {c[PASS]} | {c[FAIL]} | {c[BLOCKED]} | {c[SKIPPED]} | {c[NOT_RUN]} |")
    out += ["", f"Pass rate = PASS ÷ all = {c[PASS]} ÷ {r['total']} = **{r['rate']} %**.", ""]
    out += [f"Critical cases not PASS: {len(r['critical_not_pass'])}" + (": " + ", ".join(r["critical_not_pass"][:40]) + (" …" if len(r["critical_not_pass"]) > 40 else "") if r["critical_not_pass"] else "")]
    out += ["", "## 5. Verdict", ""]
    out.append("3.04 pass-rate criterion **met**." if r["verdict"] == "met" else "3.04 pass-rate criterion **not met**: " + "; ".join(r["reasons"]) + ".")
    out += ["", "## 6. Failures and blocks", "", "| Case | Outcome | Detail | Defect |", "| --- | --- | --- | --- |"]
    for case in r["cases"]:
        if case["outcome"] in (FAIL, BLOCKED) or (case["part"] == "a" and case["outcome"] != PASS):
            out.append(f"| {case['id']} | {case['outcome']} | {case['detail']} | {case['defect'] or ''} |")
    out += ["", "## 7. Benchmarks", ""]
    if r["benchmarks"]:
        out += ["| Benchmark | Figure | Target | Result |", "| --- | --- | --- | --- |"]
        out += [f"| {b['name']} | {b.get('figure', '')} | {b.get('target', '')} | {b['result']} |" for b in r["benchmarks"]]
    else:
        out.append("NOT TESTED: no benchmark results given (AC-S3-F22-002-05); list each `performance` benchmark with its reason.")
    out += ["", "## 8. 2.09 evidence", "", "| Case | Outcome |", "| --- | --- |"]
    for case in r["cases"]:
        if case["id"] in {f"TC-S3-F22-001-0{i}" for i in range(1, 9)} | {"TC-S3-F22-001-23", "TC-S3-F22-001-24"}:
            out.append(f"| {case['id']} | {case['outcome']} |")
    out += ["", "## 9. Prepared by / reviewed by", "", "- Prepared by: ", "- Reviewed by (a human other than the preparer): ", ""]
    return "\n".join(out)


def parser() -> argparse.ArgumentParser:
    p = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    p.add_argument("--registry", required=True)
    p.add_argument("--catalogue", required=True)
    p.add_argument("--junit", nargs="*", default=[], help="JUnit XML files or directories")
    p.add_argument("--vitest", nargs="*", default=[], help="Vitest JUnit XML files")
    p.add_argument("--steps", help="backend/target/system-test/steps.json")
    p.add_argument("--defects", help='JSON {"case or AC id": "defect id"}')
    p.add_argument("--benchmarks", help='JSON [{"name","figure","target","result"}]')
    p.add_argument("--ci", nargs="*", help="name=PASS|FAIL for each of " + ", ".join(REQUIRED_CI))
    p.add_argument("--scope-status", nargs="*")
    p.add_argument("--scope-sprint", nargs="*")
    p.add_argument("--commit", required=True)
    p.add_argument("--date", required=True)
    p.add_argument("--environment", default="CI (GitHub Actions)")
    p.add_argument("--command", action="append", help="a command that produced the inputs")
    p.add_argument("--draft", action="store_true", help="allow FAIL without a defect link (working copy only)")
    p.add_argument("--out", help="markdown report path")
    p.add_argument("--json", help="machine-readable result path")
    return p


def main(argv: list[str] | None = None) -> int:
    args = parser().parse_args(argv)
    try:
        result = compute(args)
    except ReportError as e:
        print(f"REPORT STOPPED: {e}", file=sys.stderr)
        return 2
    text = markdown(result)
    if args.out:
        Path(args.out).write_text(text + "\n", encoding="utf-8")
    else:
        print(text)
    if args.json:
        Path(args.json).write_text(json.dumps(result, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(f"{result['verdict'].upper()}: rate {result['rate']} % over {result['total']} cases", file=sys.stderr)
    return 0 if result["verdict"] == "met" else 1


if __name__ == "__main__":
    sys.exit(main())
