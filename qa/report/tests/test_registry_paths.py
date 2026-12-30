# TRACE: US-S3-F22-002 AC-S3-F22-002-01
"""Every path in docs/traceability/registry.json uses forward slashes (Codex finding 1 on PR #312).

A backslash path written on Windows resolves there but not on the Linux CI runner, so trace.py
cannot find the file. Run from the repository root:
python -m unittest discover -s qa/report/tests -p 'test_*.py'
"""
import json
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[3]
REGISTRY = ROOT / "docs" / "traceability" / "registry.json"


def paths(node, where="$"):
    if isinstance(node, dict):
        for key, value in node.items():
            if key == "path" and isinstance(value, str):
                yield where, value
            else:
                yield from paths(value, f"{where}.{key}")
    elif isinstance(node, list):
        for i, value in enumerate(node):
            yield from paths(value, f"{where}[{i}]")


class RegistryPaths(unittest.TestCase):
    def test_no_registry_path_contains_a_backslash(self):
        registry = json.loads(REGISTRY.read_text(encoding="utf-8"))
        bad = [f"{where}: {value}" for where, value in paths(registry) if "\\" in value]
        self.assertEqual(bad, [], "\n".join(bad[:20]))

    def test_every_s3_f22_link_path_exists_with_that_exact_spelling(self):
        registry = json.loads(REGISTRY.read_text(encoding="utf-8"))
        for collection in ("test_links", "delivery_links"):
            for link in registry[collection]:
                if "S3-F22" in link["id"]:
                    self.assertTrue((ROOT / link["path"]).is_file(), f"{link['id']}: {link['path']}")
                    self.assertNotIn("\\", link["path"])


if __name__ == "__main__":
    unittest.main()
