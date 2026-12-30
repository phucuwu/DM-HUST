"""Self-tests for tools/docs/srs.py (S3-F21 AC-S3-F21-004-01 to 004-03)."""
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import srs  # noqa: E402

REG = {
    "features": [{"id": "S1-F01", "title": "Base", "wbs": ["1.03"], "spec_path": "specs/x/spec.md"}],
    "stories": [{"id": "US-S1-F01-001", "feature": "S1-F01", "title": "Build", "status": "ready", "persona": "Dev"}],
    "acceptance_criteria": [
        {"id": "AC-S1-F01-001-01", "story_id": "US-S1-F01-001", "kind": "positive", "status": "implemented",
         "br_ids": ["BR-AUTH-01"], "given_when_then": "Given a, then b."},
        {"id": "AC-S1-F01-001-02", "story_id": "US-S1-F01-001", "kind": "negative", "status": "blocked",
         "br_ids": [], "given_when_then": "Given c, then d.", "blocked_by": ["needs the BA"]},
    ],
    "business_rules": [{"id": "BR-AUTH-01", "source_refs": [{"path": "backend/docs/ba/a b.md", "locator": "| BR-AUTH-01 |"}],
                        "text_never_copied": "SECRET RULE WORDING"}],
}


class SrsTest(unittest.TestCase):
    def render(self):
        root = Path(tempfile.mkdtemp())
        (root / "specs/x").mkdir(parents=True)
        (root / "specs/x/spec.md").write_text("#### AC-S1-F01-001-01 · Build it · `implemented`\n", encoding="utf-8")
        return srs.render(REG, root)

    def test_every_ac_once_with_status_and_delivery(self):
        text = self.render()
        self.assertEqual(text.count("| AC-S1-F01-001-01 |"), 1)
        self.assertIn("| AC-S1-F01-001-01 | Build it | positive | `implemented` | yes |", text)
        self.assertIn("| `blocked` | no |", text)

    def test_business_rules_are_linked_not_quoted(self):
        text = self.render()
        self.assertIn("[BR-AUTH-01](../../backend/docs/ba/a%20b.md)", text)
        self.assertNotIn("SECRET RULE WORDING", text)

    def test_blocked_section_names_the_blocker(self):
        self.assertIn("| AC-S1-F01-001-02 | `blocked` | needs the BA |", self.render())

    def test_title_falls_back_to_the_ac_text(self):
        self.assertIn("| AC-S1-F01-001-02 | Given c, then d. |", self.render())


if __name__ == "__main__":
    unittest.main()
