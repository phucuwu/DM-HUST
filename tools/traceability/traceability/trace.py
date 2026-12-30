#!/usr/bin/env python3
"""HUST DMS traceability validation, impact analysis and JUnit XML evidence.

Standard-library only. This verifies referential integrity and execution evidence,
NOT the semantic correctness of a requirement or assertion.
"""
from __future__ import annotations

import argparse
import hashlib
import json
import re
import sys
import xml.etree.ElementTree as ET
from collections import Counter, defaultdict
from pathlib import Path

# Sprint 1, 2 and 3 feature IDs (Sprint 3: backend/docs/reviews/sprint3/01-approval-record-s3.md).
# Sprint 2 business rules keep their source IDs (BR-S2-ACC/APP/PAY/NOT-nn) beside the
# original BR-<AREA>-nn form. Decision L-3, backend/docs/reviews/sprint2/01-approval-record-s2-f05.md.
US_RE = re.compile(r"^US-S[1-3]-F\d{2}-\d{3}$")
AC_RE = re.compile(r"^AC-S[1-3]-F\d{2}-\d{3}-\d{2}$")
BR_RE = re.compile(r"^(?:BR-[A-Z]{2,10}-\d{2,3}|BR-S2-(?:ACC|APP|PAY|NOT)-\d{2,3})$")
TEST_RE = re.compile(r"^TC-S[1-3]-F\d{2}-\d{3}-\d{2,3}$")
ALLOWED_AC_STATUS = {"draft", "ready", "in_progress", "implemented", "blocked", "deferred", "superseded"}
ALLOWED_BASIS = {"BR", "WBS", "TECHNICAL", "DECISION"}
# Original sources must live under these repo-relative prefixes. Default keeps the
# single-project layout; monorepos opt in with --source-prefix (e.g. backend/docs/).
SOURCE_PREFIXES: tuple[str, ...] = ("docs/",)
REQUIRED_ARRAYS = ("business_rules", "stories", "acceptance_criteria", "code_links", "test_links", "db_links", "design_links", "delivery_links")


def parse_registry(path: Path) -> dict:
    with path.open(encoding="utf-8") as f:
        value = json.load(f)
    if not isinstance(value, dict):
        raise ValueError("Registry root must be a JSON object")
    return value


def unique_index(entries: list, kind: str, problems: list[str]) -> dict:
    out = {}
    for entry in entries:
        if not isinstance(entry, dict) or not isinstance(entry.get("id"), str):
            problems.append(f"{kind}: every entry needs string id")
            continue
        key = entry["id"]
        if key in out:
            problems.append(f"{kind}: duplicate id {key}")
        out[key] = entry
    return out


def inside(root: Path, relative: str) -> Path:
    if not isinstance(relative, str) or not relative.strip():
        raise ValueError(f"Empty or invalid path: {relative!r}")
    candidate = (root / relative).resolve()
    if candidate != root and root not in candidate.parents:
        raise ValueError(f"Path escapes repo root: {relative}")
    return candidate


def path_check(root: Path, rel: str, problems: list[str], label: str, *, required=True) -> Path | None:
    try:
        file = inside(root, rel)
        if required and not file.is_file():
            problems.append(f"{label}: file missing: {rel}")
        return file
    except (ValueError, OSError) as exc:
        problems.append(f"{label}: {exc}")
        return None


def check_source_refs(root: Path, owner: str, refs: object, problems: list[str]) -> None:
    if not isinstance(refs, list) or not refs:
        problems.append(f"{owner}: source_refs must be a nonempty list")
        return
    for ref in refs:
        if not isinstance(ref, dict):
            problems.append(f"{owner}: source_ref is not an object")
            continue
        path = ref.get("path", "")
        locator = ref.get("locator", "")
        if not isinstance(path, str) or not path.startswith(SOURCE_PREFIXES):
            allowed = ", ".join(SOURCE_PREFIXES)
            problems.append(f"{owner}: source path must point into existing docs ({allowed}): {path!r}")
        file = path_check(root, path, problems, owner)
        if not isinstance(locator, str) or not locator.strip():
            problems.append(f"{owner}: source locator/section/ID missing in {path}")
        elif file and file.is_file():
            if file.suffix.lower() in {".md", ".txt", ".csv", ".json", ".yaml", ".yml", ".xml", ".drawio", ".puml", ".mmd"}:
                # Raw text locators are verifiable. A compressed draw.io label may not be.
                content = file.read_text(encoding="utf-8", errors="replace")
                if locator not in content:
                    problems.append(f"{owner}: locator {locator!r} not found in {path}; inspect original")
            else:
                # Images/PDFs require human visual verification, not false machine attestation.
                print(f"UNVERIFIED_VISUAL {owner}: {path} locator={locator!r}")


def check_source_approval(root: Path, owner: str, reference: object, problems: list[str]) -> None:
    label = f"{owner}: approval_ref"
    path, separator, anchor = reference.partition("#") if isinstance(reference, str) else ("", "", "")
    if (not separator or not path.strip() or Path(path).is_absolute()
            or Path(path).suffix.lower() != ".md" or not re.fullmatch(r"[\w-]+", anchor)):
        problems.append(f"{label}: expected a recorded human decision reference as path.md#heading-anchor")
        return
    file = path_check(root, path, problems, label)
    if file is None or not file.is_file():
        return
    fence = ""
    for line in file.read_text(encoding="utf-8", errors="replace").splitlines():
        marker = re.match(r"^ {0,3}(`{3,}|~{3,})(.*)$", line)
        if marker:
            run, rest = marker.groups()
            if not fence:
                fence = run
            elif run.startswith(fence) and not rest.strip():
                fence = ""
            continue
        if fence:
            continue
        heading = re.match(r"^ {0,3}#{1,6}[ \t]+(.+)$", line)
        if heading:
            title = re.sub(r"[ \t]+#+[ \t]*$", "", heading[1]).strip().lower()
            slug = re.sub(r"[^\w -]", "", title).replace(" ", "-")
            if slug == anchor:
                return
    problems.append(f"{label}: heading anchor {anchor!r} not found in {path}")


def method_annotation_tags(text: str, method: str) -> tuple[set[str], bool] | None:
    method = re.escape(method)
    # Deliberately support simple, named JUnit 5 test methods; complex annotations
    # should use explicit wrappers and should not be silently counted.
    regex = re.compile(
        rf"(?m)((?:^[ \t]*@[A-Za-z][^\n]*\n)+)^[ \t]*"
        rf"(?:(?:public|protected|private|static|final|synchronized)\s+)*"
        rf"[\w<>\[\], ?]+\s+{method}\s*\("
    )
    for m in regex.finditer(text):
        block = m.group(1)
        return set(re.findall(r'@Tag\s*\(\s*"([^"]+)"\s*\)', block)), bool(re.search(r"@(Test|ParameterizedTest|RepeatedTest|TestFactory)\b", block))
    return None


def validate(root: Path, reg: dict, strict: bool) -> list[str]:
    errors = []
    if reg.get("schema_version") != 1:
        errors.append("schema_version must be integer 1")
    for key in REQUIRED_ARRAYS:
        if not isinstance(reg.get(key), list):
            errors.append(f"Missing array: {key}")
    if errors:
        return errors
    # Sources can be reviewed before implementation stories/ACs are derived.
    # Keep them in the drift gate without inventing acceptance or delivery evidence.
    documents = reg.get("source_documents", [])
    if not isinstance(documents, list):
        errors.append("source_documents must be an array")
    else:
        for sid, item in unique_index(documents, "SOURCE", errors).items():
            check_source_refs(root, sid, item.get("source_refs"), errors)
            if item.get("status") not in {"approved", "scope_confirmed", "historical"}:
                errors.append(f"{sid}: source status must be approved/scope_confirmed/historical")
            if item.get("status") in {"approved", "scope_confirmed"}:
                check_source_approval(root, sid, item.get("approval_ref"), errors)
    br = unique_index(reg["business_rules"], "BR", errors)
    us = unique_index(reg["stories"], "US", errors)
    ac = unique_index(reg["acceptance_criteria"], "AC", errors)
    code = unique_index(reg["code_links"], "CODE", errors)
    tests = unique_index(reg["test_links"], "TEST", errors)
    unique_index(reg["db_links"], "DB", errors)
    unique_index(reg["design_links"], "DESIGN", errors)
    unique_index(reg["delivery_links"], "DELIVERY", errors)
    if strict and (not us or not ac):
        errors.append("Strict: empty US/AC registry cannot assert traceability completeness")

    for rid, item in br.items():
        if not BR_RE.fullmatch(rid):
            errors.append(f"Invalid BR ID format: {rid}")
        check_source_refs(root, rid, item.get("source_refs"), errors)
        if item.get("status") not in {"confirmed", "draft", "disputed", "retired"}:
            errors.append(f"{rid}: status must be confirmed/draft/disputed/retired")
    for sid, item in us.items():
        if strict and not any(a.get("story_id") == sid for a in ac.values()):
            errors.append(f"{sid}: US has no AC (missing acceptance criteria)")
        if not US_RE.fullmatch(sid):
            errors.append(f"Invalid US ID format: {sid}")
        if not isinstance(item.get("wbs"), list) or not item["wbs"]:
            errors.append(f"{sid}: wbs list is required")
        check_source_refs(root, sid, item.get("source_refs"), errors)
        path = item.get("spec_path", "")
        p = path_check(root, path, errors, sid, required=strict)
        if p and p.is_file() and sid not in p.read_text(encoding="utf-8", errors="replace"):
            errors.append(f"{sid}: US ID not found in spec_path {path}")
    for aid, item in ac.items():
        if not AC_RE.fullmatch(aid):
            errors.append(f"Invalid AC ID format: {aid}")
        story = item.get("story_id")
        if story not in us:
            errors.append(f"{aid}: unknown story {story}")
        elif aid.rsplit("-", 1)[0].replace("AC-", "US-", 1) != story:
            errors.append(f"{aid}: ID must nest under story_id {story}")
        status, basis = item.get("status"), item.get("basis")
        if status not in ALLOWED_AC_STATUS:
            errors.append(f"{aid}: unknown status {status!r}")
        if basis not in ALLOWED_BASIS:
            errors.append(f"{aid}: unknown basis {basis!r}")
        if not isinstance(item.get("given_when_then"), str) or not item["given_when_then"].strip():
            errors.append(f"{aid}: Given/When/Then behavior is missing")
        refs = item.get("br_ids")
        if not isinstance(refs, list):
            errors.append(f"{aid}: br_ids must be an array")
            refs = []
        if basis == "BR" and not refs:
            errors.append(f"{aid}: basis BR requires an actual BR ID; do not fabricate it")
        for rid in refs:
            if rid not in br:
                errors.append(f"{aid}: unknown BR ID {rid}")
            elif br[rid].get("status") in {"draft", "retired", "disputed"} and status in {"ready", "in_progress", "implemented"}:
                errors.append(f"{aid}: cannot implement {br[rid].get('status')} BR {rid} without confirmed approval")
        if status in {"ready", "in_progress", "implemented"} and not item.get("approval_ref"):
            errors.append(f"{aid}: {status} requires human/source-grounded approval_ref")
        if status == "blocked" and not item.get("blocked_by"):
            errors.append(f"{aid}: blocked item requires blocked_by decision/finding IDs")
        if status == "deferred" and not item.get("reason"):
            errors.append(f"{aid}: deferred item requires reason")
        check_source_refs(root, aid, item.get("source_refs"), errors)
        if story in us:
            spec = us[story].get("spec_path", "")
            spec_file = path_check(root, spec, errors, aid, required=strict)
            if spec_file and spec_file.is_file() and aid not in spec_file.read_text(encoding="utf-8", errors="replace"):
                errors.append(f"{aid}: AC ID not found in spec_path {spec}")

    def check_link_ids(item: dict, label: str):
        aids = item.get("ac_ids")
        if not isinstance(aids, list) or not aids:
            errors.append(f"{label}: needs at least one ac_ids link")
            aids = []
        for a in aids:
            if a not in ac:
                errors.append(f"{label}: unknown AC {a}")
        brs = item.get("br_ids")
        if not isinstance(brs, list):
            errors.append(f"{label}: br_ids must be an array (may be empty for technical AC)")
            brs = []
        allowed = {r for a in aids if a in ac for r in ac[a].get("br_ids", [])}
        for r in brs:
            if r not in br:
                errors.append(f"{label}: unknown BR {r}")
            if r not in allowed:
                errors.append(f"{label}: BR {r} missing from linked AC business rules")
        return aids, brs

    if strict:
        linked_brs = {rid for item in ac.values() for rid in item.get("br_ids", [])}
        for rid, rule in br.items():
            if rule.get("status") == "confirmed" and rid not in linked_brs:
                errors.append(f"{rid}: registered confirmed BR is orphaned (not mapped to any AC)")

    for cid, item in code.items():
        aids, brs = check_link_ids(item, cid)
        path = item.get("path", "")
        file = path_check(root, path, errors, cid)
        sym = item.get("symbol", "")
        if not isinstance(sym, str) or not sym.strip():
            errors.append(f"{cid}: missing class/method symbol")
        if file and file.is_file():
            data = file.read_text(encoding="utf-8", errors="replace")
            name = sym.split("#")[-1]
            if name not in data:
                errors.append(f"{cid}: symbol name {name!r} not found in {path}")
            source_lines = data.splitlines()
            symbol_positions = [i for i, line in enumerate(source_lines)
                                if re.search(r"\b" + re.escape(name) + r"\s*\(", line)]
            marker_found = any(
                "TRACE:" in line and all(x in line for x in aids + brs)
                for i in symbol_positions
                for line in source_lines[max(0, i - 12): i + 7]
            )
            if not marker_found:
                errors.append(f"{cid}: TRACE: marker with linked AC/BR IDs must appear near {sym} in {path}")

    for tid, item in tests.items():
        aids, brs = check_link_ids(item, tid)
        if not TEST_RE.fullmatch(tid):
            errors.append(f"{tid}: malformed test case ID")
        path = item.get("path", "")
        file = path_check(root, path, errors, tid)
        cls, method = item.get("class_name"), item.get("method")
        if not isinstance(cls, str) or not cls or not isinstance(method, str) or not method:
            errors.append(f"{tid}: require class_name and method to map JUnit XML")
        if file and file.is_file() and isinstance(cls, str) and isinstance(method, str):
            content = file.read_text(encoding="utf-8", errors="replace")
            if file.name != cls.split(".")[-1] + ".java":
                errors.append(f"{tid}: Java filename does not match class_name {cls}")
            tags = method_annotation_tags(content, method)
            if tags is None:
                errors.append(f"{tid}: @Test/@Tag annotation block for {cls}#{method} not found")
            else:
                tags, annotated_test = tags
                if not annotated_test:
                    errors.append(f"{tid}: no JUnit test annotation on {method}")
                for expected in aids + brs:
                    if expected not in tags:
                        errors.append(f"{tid}: missing method-level @Tag(\"{expected}\") for {method}")

    for collection in ("db_links", "design_links", "delivery_links"):
        for item in reg[collection]:
            if isinstance(item, dict):
                check_link_ids(item, f"{collection}/{item.get('id')}")
                path_check(root, item.get("path", ""), errors, item.get("id", collection))
                if collection == "db_links" and item.get("changeset"):
                    p = inside(root, item["path"])
                    if p.is_file() and item["changeset"] not in p.read_text(encoding="utf-8", errors="replace"):
                        errors.append(f"{item['id']}: changeset {item['changeset']} not found")

    for aid, item in ac.items():
        if item.get("status") != "implemented":
            continue
        covered_code = [c for c in code.values() if aid in c.get("ac_ids", [])]
        covered_tests = [t for t in tests.values() if aid in t.get("ac_ids", [])]
        if not covered_code and item.get("basis") != "BR":
            # A non-BR (technical) AC may be implemented by configuration, CI or a migration:
            # a delivery or db link then stands in for the code link (06-approval-record.md Q6 A).
            covered_code = [x for collection in ("delivery_links", "db_links") for x in reg[collection]
                            if isinstance(x, dict) and aid in x.get("ac_ids", [])]
        if not covered_code:
            errors.append(f"{aid}: IMPLEMENTED AC has no linked code")
        if not covered_tests:
            errors.append(f"{aid}: IMPLEMENTED AC has no linked automated test")
        accounted_brs = {r for t in covered_tests for r in t.get("br_ids", [])}
        for r in item.get("br_ids", []):
            if r not in accounted_brs:
                errors.append(f"{aid}: BR {r} has no linked automated test")
    return errors


def junit_testcases(reports: list[Path]) -> tuple[list[dict], list[str]]:
    cases = []
    issues = []
    xmls = []
    for directory in reports:
        if directory.is_file() and directory.name.endswith(".xml"):
            xmls.append(directory)
        elif directory.is_dir():
            xmls.extend(sorted(directory.rglob("TEST-*.xml")))
    seen = set()
    for xml in xmls:
        if xml in seen:
            continue
        seen.add(xml)
        try:
            tree = ET.parse(xml)
        except ET.ParseError as exc:
            issues.append(f"Cannot parse JUnit XML {xml}: {exc}")
            continue
        for tc in tree.iter("testcase"):
            status = "PASSED"
            failure = ""
            for child in tc:
                typ = child.tag.rsplit("}", 1)[-1]
                if typ in {"failure", "error"}:
                    status = "FAILED"
                    failure = (child.attrib.get("message") or child.text or "").strip()[:1800]
                    break
                if typ == "skipped":
                    status = "SKIPPED"
            cases.append({"class_name": tc.get("classname", ""), "name": tc.get("name", ""),
                          "status": status, "failure": failure, "xml": str(xml)})
    if not xmls:
        issues.append("No TEST-*.xml JUnit reports found; NOT_RUN cannot be counted as PASSED")
    return cases, issues


def evaluate_test(test: dict, cases: list[dict]) -> dict:
    cls, method = test.get("class_name", ""), test.get("method", "")
    explicit = test.get("junit_case_name")
    matches = [x for x in cases if x["class_name"] == cls and (
        x["name"] == explicit if explicit else
        x["name"] == method or x["name"].startswith(method + "(") or x["name"].startswith(method + "["))]
    if not matches:
        return {"status": "NOT_RUN", "failure": "No matching JUnit XML testcase", "xml": []}
    if any(x["status"] == "FAILED" for x in matches):
        status = "FAILED"
    elif any(x["status"] == "SKIPPED" for x in matches):
        status = "SKIPPED"
    else:
        status = "PASSED"
    return {"status": status,
            "failure": "; ".join(x["failure"] for x in matches if x["failure"]),
            "xml": sorted({x["xml"] for x in matches})}


def evidence(reg: dict, reports: list[Path], commit: str = "") -> dict:
    cases, issues = junit_testcases(reports)
    test_results = {t["id"]: evaluate_test(t, cases) for t in reg.get("test_links", [])}
    ac_results = {}
    for item in reg.get("acceptance_criteria", []):
        aid = item["id"]
        linked = [t["id"] for t in reg["test_links"] if aid in t.get("ac_ids", [])]
        statuses = [test_results[tid]["status"] for tid in linked]
        if item.get("status") != "implemented":
            verdict = item.get("status", "NOT_SCOPED").upper()
        elif not statuses:
            verdict = "NOT_RUN"
        elif "FAILED" in statuses:
            verdict = "FAILED"
        elif "NOT_RUN" in statuses:
            verdict = "NOT_RUN"
        elif "SKIPPED" in statuses:
            verdict = "SKIPPED"
        else:
            verdict = "PASSED"
        ac_results[aid] = {"verdict": verdict, "test_ids": linked, "br_ids": item.get("br_ids", []),
                           "story_id": item.get("story_id"), "status": item.get("status")}
    us_results = {}
    for story in reg.get("stories", []):
        linked = [x for x in reg.get("acceptance_criteria", []) if x.get("story_id") == story["id"]]
        implemented = [ac_results[x["id"]]["verdict"] for x in linked if x.get("status") == "implemented"]
        noncomplete = [x["id"] for x in linked if x.get("status") != "implemented"]
        verdict = "PASSED" if implemented and all(x == "PASSED" for x in implemented) and not noncomplete else "PARTIAL"
        if any(x == "FAILED" for x in implemented):
            verdict = "FAILED"
        elif any(x in {"NOT_RUN", "SKIPPED"} for x in implemented):
            verdict = "UNVERIFIED"
        us_results[story["id"]] = {"verdict": verdict, "noncomplete_ac_ids": noncomplete}
    br_results = {}
    for rule in reg.get("business_rules", []):
        links = [a for a in reg.get("acceptance_criteria", []) if rule["id"] in a.get("br_ids", [])]
        br_results[rule["id"]] = {"ac_ids": [a["id"] for a in links],
                                   "verdict": "FAILED" if any(ac_results[a["id"]]["verdict"] == "FAILED" for a in links) else
                                   "PASSED" if links and all(ac_results[a["id"]]["verdict"] == "PASSED" for a in links) else "PARTIAL"}
    return {"schema_version": 1, "commit": commit, "junit_xml_case_count": len(cases), "issues": issues,
            "test_results": test_results, "ac_results": ac_results, "us_results": us_results, "br_results": br_results}


def save_evidence(result: dict, reg: dict, directory: Path) -> None:
    directory.mkdir(parents=True, exist_ok=True)
    (directory / "trace-evidence.json").write_text(json.dumps(result, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    us = {x["id"]: x for x in reg["stories"]}
    ac = {x["id"]: x for x in reg["acceptance_criteria"]}
    br = {x["id"]: x for x in reg["business_rules"]}
    lines = ["# CI requirements trace evidence", "", f"Commit: `{result.get('commit') or 'unknown'}`", "",
             "A PASSED JUnit case is execution evidence only, not proof that assertions fully cover a business rule.", "",
             "| US | AC | BR | Tests | Verdict |", "| --- | --- | --- | --- | --- |"]
    for aid, ev in sorted(result["ac_results"].items()):
        lines.append(f"| {ev['story_id']} | {aid} | {', '.join(ev['br_ids']) or 'WBS/TECH/DECISION'} | "
                     f"{', '.join(ev['test_ids']) or 'MISSING'} | {ev['verdict']} |")
    lines.extend(["", "## Failed or not-run test -> source -> code", ""])
    for tid, ev in sorted(result["test_results"].items()):
        if ev["status"] == "PASSED":
            continue
        test = next(t for t in reg["test_links"] if t["id"] == tid)
        lines.append(f"### {tid}: {ev['status']}")
        lines.append(f"- JUnit: `{test['class_name']}#{test['method']}`")
        lines.append(f"- Test file: `{test['path']}`")
        lines.append(f"- AC: {', '.join(test.get('ac_ids', []))}")
        story_ids = {ac[a]["story_id"] for a in test.get("ac_ids", []) if a in ac}
        lines.append(f"- US: {', '.join(sorted(story_ids))}")
        related = {x for a in test.get("ac_ids", []) if a in ac for x in ac[a].get("br_ids", [])}
        lines.append(f"- BR: {', '.join(sorted(related)) or 'WBS/TECH/DECISION'}")
        for rid in sorted(related):
            if rid in br:
                lines.append("- BR source: " + ", ".join(f"`{r['path']}` [{r['locator']}]" for r in br[rid].get("source_refs", [])))
        for sid in sorted(story_ids):
            if sid in us:
                lines.append(f"- Spec: `{us[sid]['spec_path']}`")
        code_links = [c for c in reg["code_links"] if set(c.get("ac_ids", [])) & set(test.get("ac_ids", []))]
        for c in code_links:
            lines.append(f"- Code: `{c['path']}` ({c['symbol']})")
        lines.append(f"- Report: {', '.join(ev['xml']) or 'missing'}")
        if ev.get("failure"):
            lines.append(f"- Failure: {ev['failure'].replace('|', '/').replace(chr(10), ' ')[:500]}")
        lines.append("")
    if result.get("integrity_errors"):
        lines.extend(["## INTEGRITY ERRORS (report is diagnostic, NOT verification)", ""] +
                     [f"- {x}" for x in result["integrity_errors"]])
    if result["issues"]:
        lines.extend(["## Report limitations", ""] + [f"- {x}" for x in result["issues"]])
    (directory / "trace-evidence.md").write_text("\n".join(lines) + "\n", encoding="utf-8")


def impact(reg: dict, field: str, value: str) -> dict:
    ac_ids = set()
    br_ids = set()
    if field == "ac":
        ac_ids.add(value)
    elif field == "br":
        br_ids.add(value)
    elif field == "us":
        ac_ids.update(a["id"] for a in reg["acceptance_criteria"] if a["story_id"] == value)
    elif field == "test":
        ac_ids.update(a for t in reg["test_links"] if t["id"] == value or f"{t['class_name']}#{t['method']}" == value for a in t["ac_ids"])
    elif field == "file":
        ac_ids.update(a for collection in ("code_links", "test_links", "db_links", "design_links", "delivery_links")
                      for obj in reg.get(collection, []) if obj.get("path") == value for a in obj.get("ac_ids", []))
        ac_ids.update(a["id"] for a in reg["acceptance_criteria"]
                      if any(ref.get("path") == value for ref in a.get("source_refs", [])))
        br_ids.update(b["id"] for b in reg["business_rules"]
                      if any(ref.get("path") == value for ref in b.get("source_refs", [])))
    for a in reg["acceptance_criteria"]:
        if br_ids.intersection(a.get("br_ids", [])):
            ac_ids.add(a["id"])
    for a in reg["acceptance_criteria"]:
        if a["id"] in ac_ids:
            br_ids.update(a.get("br_ids", []))
    story_ids = sorted({a["story_id"] for a in reg["acceptance_criteria"] if a["id"] in ac_ids})
    affected = {}
    for collection in ("code_links", "test_links", "db_links", "design_links", "delivery_links"):
        affected[collection] = [x for x in reg[collection] if ac_ids.intersection(x.get("ac_ids", []))]
    source_refs = []
    for category, data, key_set in (("BR", reg["business_rules"], br_ids),
                                    ("AC", reg["acceptance_criteria"], ac_ids),
                                    ("US", reg["stories"], set(story_ids))):
        for item in data:
            if item["id"] in key_set:
                for ref in item.get("source_refs", []):
                    source_refs.append({"owner_id": item["id"], "path": ref["path"],
                                        "locator": ref.get("locator", ""), "category": category})
    source_refs.sort(key=lambda x: (x["path"], x["locator"], x["owner_id"]))
    sources = sorted({r["path"] for r in source_refs})
    specs = sorted({x["spec_path"] for x in reg["stories"] if x["id"] in story_ids})
    return {"query": {field: value}, "us_ids": story_ids, "ac_ids": sorted(ac_ids), "br_ids": sorted(br_ids),
            "source_files": sources, "source_references": source_refs,
            "spec_files": specs, "affected_links": affected}


def render_matrix(reg: dict) -> str:
    """Deterministic human-readable view. Never edit by hand; registry is canonical."""
    stories = {x["id"]: x for x in reg.get("stories", [])}
    brs = {x["id"]: x for x in reg.get("business_rules", [])}
    lines = ["# HUST DMS reverse traceability matrix", "",
             "> GENERATED from `docs/traceability/registry.json` by `trace.py matrix`. Do not hand-edit.", "",
             "| US | AC | BR or source basis | AC status | Spec | Code / DB / Delivery | Automated TC |",
             "| --- | --- | --- | --- | --- | --- | --- |"]
    for a in sorted(reg.get("acceptance_criteria", []), key=lambda x: x["id"]):
        aid = a["id"]
        sid = a.get("story_id", "")
        sr = stories.get(sid, {})
        code = [f"{c['path']}::{c.get('symbol', '')}" for c in reg.get("code_links", []) if aid in c.get("ac_ids", [])]
        db = [f"{d['path']}::{d.get('changeset', '')}" for d in reg.get("db_links", []) if aid in d.get("ac_ids", [])]
        delivery = [f"{d['path']}::{d.get('kind', 'delivery')}" for d in reg.get("delivery_links", []) if aid in d.get("ac_ids", [])]
        tests = [f"{t['id']} {t.get('class_name', '')}#{t.get('method', '')}" for t in reg.get("test_links", []) if aid in t.get("ac_ids", [])]
        basis = ', '.join(a.get('br_ids', [])) or a.get('basis', 'UNKNOWN')
        lines.append(f"| `{sid}` | `{aid}` | {basis} | {a.get('status', 'unknown')} | `{sr.get('spec_path', '?')}` | ")
        lines[-1] += "; ".join(code + db + delivery).replace("|", "/") or "NOT_LINKED"
        lines[-1] += " | " + ("; ".join(tests).replace("|", "/") or "NOT_LINKED") + " |"
    lines.extend(["", "## BR -> AC -> US reverse index", ""])
    for rid, rule in sorted(brs.items()):
        matching = [a for a in reg.get("acceptance_criteria", []) if rid in a.get("br_ids", [])]
        refs = ", ".join(f"`{r['path']}` ({r['locator']})" for r in rule.get('source_refs', []))
        links = ", ".join(f"{a['id']} ({a.get('story_id', '')})" for a in matching) or "UNMAPPED"
        lines.append(f"- **{rid}** [{rule.get('status', '')}]: {refs} -> {links}")
    if reg.get("source_documents"):
        lines.extend(["", "## Source document inventory", "",
                      "Source status and drift detection only. This inventory claims no implementation coverage.", "",
                      "| Source ID | Status | Source and locator |",
                      "| --- | --- | --- |"])
        for document in sorted(reg["source_documents"], key=lambda x: x["id"]):
            refs = "; ".join(f"`{r['path']}` ({r['locator']})" for r in document["source_refs"])
            lines.append(f"| {document['id']} | {document['status']} | {refs.replace('|', '/')} |")
    lines.extend(["", "## Interpretation", "",
                  "- This table proves navigable references only, not the correctness of a BA rule, an assertion, or an actual CI execution.",
                  "- Use `trace.py evidence --strict` and actual JUnit XML for PASS/FAILED/SKIPPED/NOT_RUN evidence.",
                  "- Deferred/blocked/unregistered source requirements must remain visible in sprint audit; a small matrix is not 100% scope coverage.", ""])
    return "\n".join(lines)


def source_paths(reg: dict) -> list[str]:
    paths = set()
    for group in ("source_documents", "business_rules", "stories", "acceptance_criteria"):
        entries = reg.get(group, [])
        if not isinstance(entries, list):
            continue  # validate() reports malformed collections before they can be accepted.
        for obj in entries:
            if not isinstance(obj, dict):
                continue
            paths.update(r["path"] for r in obj.get("source_refs", []) if isinstance(r.get("path"), str))
    return sorted(paths)


def source_digest(file: Path) -> str:
    """SHA-256 of a source with CRLF normalized to LF. The same reviewed text then has one
    digest on a Windows checkout (core.autocrlf) and on Linux CI; any real edit still changes it."""
    return hashlib.sha256(file.read_bytes().replace(b"\r\n", b"\n")).hexdigest()


def lock_sources(root: Path, reg: dict, path: Path, review_id: str):
    paths = source_paths(reg)
    if not paths:
        raise ValueError("Refuse to lock an empty requirements source set")
    hashed = {}
    for source in paths:
        file = inside(root, source)
        if not file.is_file():
            raise ValueError(f"Source not found: {source}")
        hashed[source] = source_digest(file)
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps({"schema_version": 1, "review_ref": review_id, "files": hashed}, indent=2) + "\n", encoding="utf-8")


def check_lock(root: Path, reg: dict, path: Path) -> list[str]:
    if not path.exists():
        return [f"Missing source lock: {path}"]
    doc = json.loads(path.read_text(encoding="utf-8"))
    expected = set(source_paths(reg))
    if expected != set(doc.get("files", {})):
        return ["Source path set changed; explicit re-review and lock update required"]
    problems = []
    for source, old in doc["files"].items():
        file = inside(root, source)
        if not file.is_file() or source_digest(file) != old:
            problems.append(f"SOURCE_DRIFT {source}: re-review affected US/AC/BR before updating lock")
    return problems


def main() -> int:
    # Registry and source text is Vietnamese. A Windows console defaults to a legacy code page,
    # which made every print of it fail with a 'charmap' error, so always write UTF-8.
    for stream in (sys.stdout, sys.stderr):
        if hasattr(stream, "reconfigure"):
            stream.reconfigure(encoding="utf-8")
    cli = argparse.ArgumentParser(description=__doc__)
    cli.add_argument("command", choices=["validate", "evidence", "impact", "matrix", "lock", "check-lock"])
    cli.add_argument("--root", default=".", help="Repository root")
    cli.add_argument("--registry", default="docs/traceability/registry.json")
    cli.add_argument("--source-prefix", action="append", default=None,
                     help="Allowed repo-relative prefix for original source paths (repeatable; default: docs/). "
                          "Each must end with '/' and stay inside --root.")
    cli.add_argument("--strict", action="store_true", help="Fail on missing/invalid traceability")
    cli.add_argument("--check", action="store_true", help="For matrix, fail if derived Markdown is stale")
    cli.add_argument("--reports", nargs="*", default=["target/surefire-reports", "target/failsafe-reports"])
    cli.add_argument("--out", default="target/traceability")
    cli.add_argument("--commit", default="", help="CI commit SHA, if available")
    cli.add_argument("--lockfile", default="docs/traceability/source-lock.json")
    cli.add_argument("--review-id", default="", help="Human-reviewed decision / PR reference required to lock sources")
    selection = cli.add_mutually_exclusive_group()
    selection.add_argument("--ac")
    selection.add_argument("--us")
    selection.add_argument("--br")
    selection.add_argument("--test")
    selection.add_argument("--file")
    args = cli.parse_args()
    root = Path(args.root).resolve()
    global SOURCE_PREFIXES
    if args.source_prefix:
        for prefix in args.source_prefix:
            if not prefix.endswith("/") or prefix.startswith(("/", "../")) or ".." in Path(prefix).parts:
                cli.error(f"--source-prefix must be a relative folder ending with '/': {prefix!r}")
        SOURCE_PREFIXES = tuple(args.source_prefix)
    registry_path = inside(root, args.registry)
    try:
        reg = parse_registry(registry_path)
        if args.command == "validate":
            errors = validate(root, reg, args.strict)
            if args.strict and Path(args.lockfile):
                errors.extend(check_lock(root, reg, inside(root, args.lockfile)))
            if errors:
                print("TRACE VALIDATION FAILED")
                for error in errors:
                    print(" -", error)
                return 1
            print("TRACE VALIDATION PASSED (structural links only; semantic review still required)")
            return 0
        if args.command == "matrix":
            text = render_matrix(reg)
            dest = inside(root, args.out) / "TRACEABILITY.md"
            if args.check:
                if not dest.is_file() or dest.read_text(encoding="utf-8") != text:
                    print(f"STALE TRACEABILITY MATRIX: {dest}")
                    return 1
                print("Matrix matches registry")
                return 0
            dest.parent.mkdir(parents=True, exist_ok=True)
            dest.write_text(text, encoding="utf-8")
            print("Derived matrix written:", dest)
            return 0
        if args.command == "lock":
            if not args.review_id.strip():
                raise ValueError("--review-id must identify the human-reviewed source baseline")
            lock_sources(root, reg, inside(root, args.lockfile), args.review_id)
            print("Source lock written:", args.lockfile)
            return 0
        if args.command == "check-lock":
            errors = check_lock(root, reg, inside(root, args.lockfile))
            if errors:
                print("\n".join(errors))
                return 1
            print("Source hashes match reviewed baseline")
            return 0
        if args.command == "impact":
            choice = next(((n, getattr(args, n)) for n in ("ac", "us", "br", "test", "file") if getattr(args, n)), None)
            if not choice:
                raise ValueError("impact requires --ac / --us / --br / --test / --file")
            result = impact(reg, *choice)
            print(json.dumps(result, indent=2, ensure_ascii=False))
            return 0 if result["ac_ids"] else 2
        if args.command == "evidence":
            errors = validate(root, reg, strict=True)
            errors.extend(check_lock(root, reg, inside(root, args.lockfile)))
            if errors:
                print("Trace registry invalid; generating UNTRUSTED diagnostic evidence (CI still fails):")
                for error in errors:
                    print(" -", error)
            result = evidence(reg, [inside(root, path) for path in args.reports], args.commit)
            result["integrity_errors"] = errors
            save_evidence(result, reg, inside(root, args.out))
            counted = Counter(x["verdict"] for x in result["ac_results"].values())
            print("AC result summary:", json.dumps(dict(counted), sort_keys=True))
            print("Evidence written to", args.out)
            if args.strict and (errors or result["issues"] or any(
                ev["status"] == "implemented" and ev["verdict"] != "PASSED"
                for ev in result["ac_results"].values())):
                print("TRACE EVIDENCE GATE FAILED: failed/skipped/not-run implemented AC or unreadable JUnit evidence")
                return 1
            return 0
    except (OSError, ValueError, json.JSONDecodeError) as exc:
        print(f"TRACE ERROR: {exc}", file=sys.stderr)
        return 2
    return 2


if __name__ == "__main__":
    raise SystemExit(main())
