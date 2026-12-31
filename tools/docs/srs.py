#!/usr/bin/env python3
"""Render the generated sections of SRS version 3 (S3-F21, US-S3-F21-004).

Reads docs/traceability/registry.json and the AC headings of each feature's spec, and rewrites the
text between the GENERATED markers of docs/srs/srs-v3.md: per feature, its stories and ACs with
kind, status, business-rule IDs (linked to their BA source, never quoted) and spec link; then the
blocked and deferred ACs; then the status counts. Hand-written sections are kept.
"""
from __future__ import annotations

import argparse
import json
import re
import subprocess
import sys
from collections import Counter, defaultdict
from pathlib import Path

BEGIN = "<!-- BEGIN GENERATED: tools/docs/srs.py -->"
END = "<!-- END GENERATED -->"
DELIVERED = "implemented"
STATUS_ORDER = ["implemented", "in_progress", "ready", "draft", "blocked", "deferred", "superseded"]


def spec_titles(root: Path, spec_path: str) -> dict[str, str]:
    """AC id -> title from its heading in the spec, where the heading carries one."""
    f = root / spec_path
    if not f.is_file():
        return {}
    out = {}
    for line in f.read_text(encoding="utf-8").splitlines():
        m = re.match(r"^#+\s+(AC-S\d-F\d{2}-\d{3}-\d{2})\b(.*)$", line)
        if not m:
            continue
        rest = re.sub(r"`[^`]*`", "", m.group(2))
        rest = re.sub(r"\([^)]*\)", "", rest)
        rest = rest.strip(" ·:-—")
        rest = rest.split(" · ")[0].strip(" ·")
        if rest:
            out[m.group(1)] = rest
    return out


def cell(text: str) -> str:
    return text.replace("|", "\\|").replace("\n", " ").strip()


def short(text: str, n: int = 140) -> str:
    text = " ".join(text.split())
    return text if len(text) <= n else text[: n - 1].rstrip() + "…"


def rel(path: str) -> str:
    """Link from docs/srs/ to a repository path."""
    return "../../" + path.replace(" ", "%20").replace("(", "%28").replace(")", "%29")


def render(registry: dict, root: Path) -> str:
    rules = {b["id"]: b for b in registry.get("business_rules", [])}
    stories_by_feature = defaultdict(list)
    for s in registry["stories"]:
        stories_by_feature[s["feature"]].append(s)
    acs_by_story = defaultdict(list)
    for a in registry["acceptance_criteria"]:
        acs_by_story[a["story_id"]].append(a)
    out = ["## 4 Requirements by feature", ""]
    out.append("Each AC row: ID, title (from the spec heading, or the start of the AC text where the heading has none), kind, status, business rules. "
               "Only `implemented` counts as delivered (AC-S3-F21-004-03). Business rules are linked to their BA source, never quoted (AC-S3-F21-004-02).")
    out.append("")
    for f in registry["features"]:
        titles = spec_titles(root, f["spec_path"])
        stories = sorted(stories_by_feature[f["id"]], key=lambda s: s["id"])
        n_ac = sum(len(acs_by_story[s["id"]]) for s in stories)
        out += [f"### {f['id']} {f['title']}", "",
                f"WBS {', '.join(f.get('wbs', []))} · spec [`{f['spec_path']}`]({rel(f['spec_path'])}) · {len(stories)} stories, {n_ac} ACs", ""]
        for s in stories:
            out += [f"#### {s['id']} {s['title']}", "",
                    f"Persona: {s.get('persona', '—')} · status `{s['status']}`", "",
                    "| AC | Title | Kind | Status | Delivered | Business rules |",
                    "| --- | --- | --- | --- | --- | --- |"]
            for a in sorted(acs_by_story[s["id"]], key=lambda x: x["id"]):
                title = a.get("title") or titles.get(a["id"]) or short(a.get("given_when_then", ""))
                brs = []
                for br in a.get("br_ids", []):
                    ref = (rules.get(br, {}).get("source_refs") or [{}])[0]
                    brs.append(f"[{br}]({rel(ref['path'])})" if ref.get("path") else br)
                out.append(f"| {a['id']} | {cell(title)} | {a.get('kind', '')} | `{a['status']}` | "
                           f"{'yes' if a['status'] == DELIVERED else 'no'} | {', '.join(brs) or '—'} |")
            out.append("")
    out += ["## 5 Open, blocked and deferred items", "",
            "| AC | Status | Blocker or note |", "| --- | --- | --- |"]
    for a in sorted(registry["acceptance_criteria"], key=lambda x: x["id"]):
        if a["status"] in ("blocked", "deferred"):
            note = "; ".join(a.get("blocked_by") or []) or a.get("reason") or a.get("notes") or "—"
            out.append(f"| {a['id']} | `{a['status']}` | {cell(short(note, 200))} |")
    out += ["", "## Appendix A Status counts", "",
            "| Feature | " + " | ".join(STATUS_ORDER) + " | Total |",
            "| --- | " + " | ".join("---" for _ in STATUS_ORDER) + " | --- |"]
    feature_of = {s["id"]: s["feature"] for s in registry["stories"]}
    counts = defaultdict(Counter)
    for a in registry["acceptance_criteria"]:
        counts[feature_of.get(a["story_id"], "?")][a["status"]] += 1
    total = Counter()
    for f in registry["features"]:
        c = counts[f["id"]]
        total.update(c)
        out.append(f"| {f['id']} | " + " | ".join(str(c[s]) for s in STATUS_ORDER) + f" | {sum(c.values())} |")
    out.append("| **All** | " + " | ".join(f"**{total[s]}**" for s in STATUS_ORDER) + f" | **{sum(total.values())}** |")
    return "\n".join(out) + "\n"


def baseline() -> str:
    try:
        return subprocess.check_output(["git", "rev-parse", "--short", "HEAD"], text=True).strip()
    except (OSError, subprocess.CalledProcessError):
        return "unknown"


def main(argv: list[str] | None = None) -> int:
    p = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    p.add_argument("--registry", default="docs/traceability/registry.json", type=Path)
    p.add_argument("--srs", default="docs/srs/srs-v3.md", type=Path)
    p.add_argument("--root", default=".", type=Path)
    args = p.parse_args(argv)
    registry = json.loads(args.registry.read_text(encoding="utf-8"))
    text = args.srs.read_text(encoding="utf-8")
    if BEGIN not in text or END not in text:
        print(f"{args.srs}: GENERATED markers missing", file=sys.stderr)
        return 2
    head, rest = text.split(BEGIN, 1)
    _, tail = rest.split(END, 1)
    head = re.sub(r"^Baseline: `[^`]*`", f"Baseline: `{baseline()}`", head, count=1, flags=re.M)
    args.srs.write_text(head + BEGIN + "\n\n" + render(registry, args.root) + "\n" + END + tail,
                        encoding="utf-8", newline="\n")
    print(f"{args.srs}: {len(registry['stories'])} stories, {len(registry['acceptance_criteria'])} ACs rendered")
    return 0


if __name__ == "__main__":
    sys.exit(main())
