#!/usr/bin/env python3
"""Render the generated part of ERD version 3 (S3-F21, US-S3-F21-003).

Input: backend/target/erd/schema.json, written by ErdV3ConformanceIT from a database migrated by
every changeset, and the Liquibase changelog folders, which give each table its owning module.
Output: the text between the GENERATED markers of docs/design/erd-v3.md is replaced; the
hand-written prose around it is kept.
"""
from __future__ import annotations

import argparse
import json
import re
import sys
from collections import defaultdict
from pathlib import Path

BEGIN = "<!-- BEGIN GENERATED: tools/docs/erd.py -->"
END = "<!-- END GENERATED -->"
MODULES = ["platform", "identity", "student", "housing", "application", "accommodation", "finance", "notification"]
CREATE = re.compile(r'createTable[^>]*tableName="(\w+)"|CREATE TABLE (?:IF NOT EXISTS )?(\w+)', re.I)


def owners(changelog: Path) -> dict[str, str]:
    out: dict[str, str] = {}
    for module in MODULES:
        folder = changelog / module
        if not folder.is_dir():
            continue
        for f in sorted(folder.rglob("*")):
            if f.suffix not in (".xml", ".sql", ".yaml", ".yml"):
                continue
            for m in CREATE.finditer(f.read_text(encoding="utf-8")):
                out.setdefault((m.group(1) or m.group(2)).lower(), module)
    return out


def attribute(column: str, spec: str) -> str:
    parts = spec.split()
    keys = ", ".join(parts[1:])
    return f"    {parts[0]} {column}" + (f" {keys}" if keys else "")


def render(schema: dict, owner: dict[str, str]) -> str:
    tables = schema["tables"]
    fks = schema["foreignKeys"]
    by_module: dict[str, list[str]] = defaultdict(list)
    for t in tables:
        by_module[owner.get(t, "unowned")].append(t)
    edges: dict[str, list[tuple[str, str, str]]] = defaultdict(list)
    module_edges = set()
    fk_re = re.compile(r"^(\w+)\(([\w,]+)\) -> (\w+)$")
    for fk in fks:
        child, cols, parent = fk_re.match(fk).groups()
        edges[owner.get(child, "unowned")].append((parent, child, cols))
        a, b = owner.get(child, "unowned"), owner.get(parent, "unowned")
        if a != b:
            module_edges.add((a, b))
    out = [
        f"Tables: {len(tables)}. Foreign keys: {len(fks)}. Modules: "
        + ", ".join(f"{m} {len(by_module[m])}" for m in MODULES + ["unowned"] if by_module.get(m)) + ".",
        "",
        "### Module dependencies (a foreign key from a table of one module to another)",
        "",
        "```mermaid",
        "flowchart LR",
    ]
    out += [f"  {a} --> {b}" for a, b in sorted(module_edges)]
    out += ["```", ""]
    for m in MODULES + ["unowned"]:
        if not by_module.get(m):
            continue
        out += [f"### Module `{m}` ({len(by_module[m])} tables)", ""]
        crossing = sorted({p for p, c, _ in edges[m] if owner.get(p) != m})
        if crossing:
            out += ["Tables of other modules referenced here (shown without columns): "
                    + ", ".join(f"`{p}`" for p in crossing) + ".", ""]
        out += ["```mermaid", "erDiagram"]
        for t in sorted(by_module[m]):
            out.append(f"  {t} {{")
            out += [attribute(c, s) for c, s in sorted(tables[t].items())]
            out.append("  }")
        for parent, child, cols in sorted(edges[m]):
            out.append(f'  {parent} ||--o{{ {child} : "{cols}"')
        out += ["```", ""]
    return "\n".join(out)


def main(argv: list[str] | None = None) -> int:
    p = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    p.add_argument("--schema", default="backend/target/erd/schema.json", type=Path)
    p.add_argument("--changelog", default="backend/src/main/resources/db/changelog", type=Path)
    p.add_argument("--erd", default="docs/design/erd-v3.md", type=Path)
    args = p.parse_args(argv)
    schema = json.loads(args.schema.read_text(encoding="utf-8"))
    text = args.erd.read_text(encoding="utf-8")
    if BEGIN not in text or END not in text:
        print(f"{args.erd}: GENERATED markers missing", file=sys.stderr)
        return 2
    head, rest = text.split(BEGIN, 1)
    _, tail = rest.split(END, 1)
    args.erd.write_text(head + BEGIN + "\n\n" + render(schema, owners(args.changelog)) + "\n" + END + tail,
                        encoding="utf-8", newline="\n")
    print(f"{args.erd}: {len(schema['tables'])} tables rendered")
    return 0


if __name__ == "__main__":
    sys.exit(main())
