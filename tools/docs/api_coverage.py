#!/usr/bin/env python3
"""API test-coverage report for DM-HUST (S3-F21, US-S3-F21-002).

Joins the MockMvc calls recorded by the backend tests (backend/target/api-coverage/*.jsonl) with the
JUnit XML of the same run, keeps only the calls of tests that passed, and checks each operation of
the published OpenAPI document against the categories it needs:

* positive        a 2xx or 3xx response, for every operation;
* unauthenticated a 401, for every operation not marked x-dms-public;
* forbidden       a 403, for every protected operation except those any signed-in account may call;
* invalidInput    a 400, for every operation with parameters or a request body.

Output: report.json (specs/021-s3-documentation/contracts/api-coverage-report.schema.json) and
report.md. In --mode enforce the exit status is 1 when any operation has a gap (AC-S3-F21-002-05).
"""
from __future__ import annotations

import argparse
import datetime as dt
import glob
import json
import os
import re
import subprocess
import sys
import xml.etree.ElementTree as ET
from collections import defaultdict
from pathlib import Path

CATEGORIES = ("positive", "unauthenticated", "forbidden", "invalidInput")
METHODS = ("get", "post", "put", "patch", "delete")

# Protected operations that any signed-in account may call: no permission can be missing, so no 403
# test is required (an unsafe one still answers 403 without CSRF, which the 401/400 tests exercise).
ANY_SIGNED_IN = {
    "GET /api/me",
    "POST /api/me/password",
    "POST /api/auth/logout",
    "GET /api/me/google-identity",
    "POST /api/me/google-identity/link-requests",
}


# Operations whose documented input has no invalid form the client controls; the reason is printed in
# the report. Reviewed in S3-F21 (specs/021-s3-documentation/api-coverage-baseline.md).
NO_INVALID_INPUT = {
    "GET /api/auth/csrf": "the only parameter is the CSRF token Spring injects, not client input",
    "POST /api/auth/refresh": "the only input is the refresh cookie, a credential: a missing or bad one is 401",
    "GET /api/auth/google/callback": "answers every input, valid or not, with a 302 to the frontend result page",
    "POST /api/me/profile/evidence-files/{slot}/remove": "an unknown slot is a resource that does not exist (404)",
}


def load_operations(openapi_path: Path) -> list[dict]:
    doc = json.loads(openapi_path.read_text(encoding="utf-8"))
    ops = []
    for path, item in sorted(doc.get("paths", {}).items()):
        for method in METHODS:
            op = item.get(method)
            if op is None:
                continue
            key = f"{method.upper()} {path}"
            protected = not op.get("x-dms-public", False)
            takes_input = bool(op.get("parameters")) or "requestBody" in op
            required = ["positive"]
            if protected:
                required.append("unauthenticated")
                if key not in ANY_SIGNED_IN:
                    required.append("forbidden")
            if takes_input and key not in NO_INVALID_INPUT:
                required.append("invalidInput")
            module = (op.get("tags") or ["untagged"])[0]
            ops.append(
                {
                    "method": method.upper(),
                    "path": path,
                    "module": module,
                    "optInProperty": op.get("x-dms-opt-in"),
                    "required": required,
                    **({"exempt": NO_INVALID_INPUT[key]} if key in NO_INVALID_INPUT else {}),
                }
            )
    return ops


def test_key_from_unique_id(unique_id: str) -> tuple[str, str] | None:
    """('pkg.Outer$Inner', 'method') from a JUnit Platform unique ID."""
    if not unique_id:
        return None
    classes = re.findall(r"\[(?:class|nested-class):([^\]]+)\]", unique_id)
    method = re.search(r"\[(?:method|test-template|test-factory):([^\](]+)", unique_id)
    if not classes or not method:
        return None
    outer = classes[0]
    name = outer + "".join("$" + c for c in classes[1:])
    return name, method.group(1)


def load_outcomes(report_dirs: list[Path]) -> dict[tuple[str, str], bool]:
    """(class, method) -> passed. A method passes only if every run of it passed."""
    outcome: dict[tuple[str, str], bool] = {}
    for d in report_dirs:
        for f in glob.glob(str(d / "TEST-*.xml")):
            try:
                root = ET.parse(f).getroot()
            except ET.ParseError:
                continue
            for case in root.iter("testcase"):
                cls = case.get("classname", "")
                name = re.split(r"[(\[]", case.get("name", ""), maxsplit=1)[0]
                ok = not any(case.find(t) is not None for t in ("failure", "error", "skipped"))
                key = (cls, name)
                outcome[key] = outcome.get(key, True) and ok
    return outcome


def path_regex(path: str) -> re.Pattern:
    return re.compile("^" + re.sub(r"\\\{[^}]*\\\}", "[^/]+", re.escape(path)) + "/?$")


def match_uri(method: str, uri: str, ops: list[dict]) -> dict | None:
    """The operation a URI addresses when no handler matched (a filter answered 401 or 403).

    The most specific template wins: the one with the most literal segments.
    """
    uri = (uri or "").split("?")[0]
    best = None
    for o in ops:
        if o["method"] == method and o["_re"].match(uri):
            literal = sum(1 for seg in o["path"].split("/") if seg and not seg.startswith("{"))
            if best is None or literal > best[0]:
                best = (literal, o)
    return best[1] if best else None


def category(status: int) -> str | None:
    if 200 <= status < 400:
        return "positive"
    return {401: "unauthenticated", 403: "forbidden", 400: "invalidInput"}.get(status)


def build(openapi: Path, calls_dir: Path, report_dirs: list[Path], mode: str, commit: str, run_id: str):
    ops = load_operations(openapi)
    for o in ops:
        o["_re"] = path_regex(o["path"])
    index = {(o["method"], o["path"]): o for o in ops}
    outcomes = load_outcomes(report_dirs)
    tests: dict[tuple[str, str], dict[str, set[str]]] = defaultdict(lambda: defaultdict(set))
    unmatched = 0
    for f in sorted(glob.glob(str(calls_dir / "*.jsonl"))):
        for raw in Path(f).read_text(encoding="utf-8").splitlines():
            if not raw.strip():
                continue
            call = json.loads(raw)
            key = test_key_from_unique_id(call.get("testId") or "")
            if key is None or not outcomes.get(key, False):
                continue  # setup call, or a test that failed, was skipped or did not run
            op = index.get((call["method"], call["pattern"]))
            if op is None and call["pattern"] == "UNMATCHED" and call.get("uri"):
                op = match_uri(call["method"], call["uri"], ops)
            if op is None:
                if call["pattern"] == "UNMATCHED" or call["pattern"].startswith("/api/"):
                    unmatched += 1
                continue
            cat = category(int(call["status"]))
            if cat:
                tests[(op["method"], op["path"])][cat].add(f"{key[0]}#{key[1]}")
    out_ops = []
    for o in ops:
        t = tests.get((o["method"], o["path"]), {})
        entry = {k: v for k, v in o.items() if k != "_re"}
        entry["tests"] = {c: sorted(t.get(c, ())) for c in CATEGORIES if t.get(c)}
        entry["gaps"] = [c for c in o["required"] if not t.get(c)]
        if entry["optInProperty"] is None:
            entry["optInProperty"] = None
        out_ops.append(entry)
    gaps = sum(1 for o in out_ops if o["gaps"])
    return {
        "commit": commit,
        "runId": run_id,
        "generatedAt": dt.datetime.now(dt.timezone.utc).replace(microsecond=0).isoformat(),
        "mode": mode,
        "totals": {
            "operations": len(out_ops),
            "covered": len(out_ops) - gaps,
            "gaps": gaps,
            "result": "100%" if gaps == 0 and out_ops else "not 100%",
            "unmatchedCalls": unmatched,
        },
        "operations": out_ops,
    }


def markdown(report: dict) -> str:
    t = report["totals"]
    lines = [
        "# API test-coverage report",
        "",
        f"Commit `{report['commit']}` · run `{report['runId']}` · {report['generatedAt']} · mode `{report['mode']}`",
        "",
        f"**{t['covered']} of {t['operations']} operations covered; {t['gaps']} with gaps; result: {t['result']}.**",
        "",
        "Only calls of tests that passed in this run count (AC-S3-F21-002-04).",
        "",
    ]
    per_cat = defaultdict(int)
    for o in report["operations"]:
        for g in o["gaps"]:
            per_cat[g] += 1
    exempt = [o for o in report["operations"] if o.get("exempt")]
    if exempt:
        lines += ["## No invalid-input test required", "", "| Operation | Reason |", "| --- | --- |"]
        lines += [f"| `{o['method']} {o['path']}` | {o['exempt']} |" for o in exempt]
        lines.append("")
    if per_cat:
        lines += ["| Missing category | Operations |", "| --- | --- |"]
        lines += [f"| {c} | {per_cat[c]} |" for c in CATEGORIES if per_cat[c]]
        lines += ["", "## Gaps", "", "| Operation | Module | Missing |", "| --- | --- | --- |"]
        for o in report["operations"]:
            if o["gaps"]:
                lines.append(f"| `{o['method']} {o['path']}` | {o['module']} | {', '.join(o['gaps'])} |")
    return "\n".join(lines) + "\n"


def git_commit() -> str:
    try:
        return subprocess.check_output(["git", "rev-parse", "HEAD"], text=True).strip()
    except (OSError, subprocess.CalledProcessError):
        return "0000000"


def main(argv: list[str] | None = None) -> int:
    p = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    p.add_argument("--openapi", default="docs/api/openapi.json", type=Path)
    p.add_argument("--calls", default="backend/target/api-coverage", type=Path)
    p.add_argument(
        "--reports",
        nargs="+",
        default=["backend/target/surefire-reports", "backend/target/failsafe-reports"],
        type=Path,
    )
    p.add_argument("--out", default="backend/target/api-coverage", type=Path)
    p.add_argument("--mode", choices=("report", "enforce"), default="report")
    p.add_argument("--run-id", default=os.environ.get("GITHUB_RUN_ID", "local"))
    args = p.parse_args(argv)
    reports = [Path(r) for r in args.reports]
    report = build(args.openapi, args.calls, reports, args.mode, git_commit(), args.run_id)
    args.out.mkdir(parents=True, exist_ok=True)
    (args.out / "report.json").write_text(json.dumps(report, indent=2) + "\n", encoding="utf-8")
    (args.out / "report.md").write_text(markdown(report), encoding="utf-8")
    t = report["totals"]
    print(f"API coverage: {t['covered']}/{t['operations']} operations, {t['gaps']} with gaps ({t['result']})")
    return 1 if args.mode == "enforce" and t["gaps"] else 0


if __name__ == "__main__":
    sys.exit(main())
