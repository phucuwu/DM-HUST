"""Self-tests for tools/docs/erd.py (S3-F21 AC-S3-F21-003-01)."""
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
import erd  # noqa: E402


class ErdTest(unittest.TestCase):
    def test_render_groups_by_owner_and_keeps_cross_module_keys_in_the_child_module(self):
        schema = {
            "tables": {"user_account": {"id": "uuid PK"}, "student": {"account_id": "uuid PK FK", "code": "varchar UK"}},
            "foreignKeys": ["student(account_id) -> user_account"],
        }
        text = erd.render(schema, {"user_account": "identity", "student": "student"})
        self.assertIn("### Module `identity` (1 tables)", text)
        self.assertIn("    uuid account_id PK, FK", text)
        self.assertIn('  user_account ||--o{ student : "account_id"', text)
        self.assertIn("  student --> identity", text)
        student_part = text.split("### Module `student`")[1]
        self.assertIn('user_account ||--o{ student', student_part)

    def test_owners_reads_changelog_folders(self):
        d = Path(tempfile.mkdtemp())
        (d / "housing").mkdir()
        (d / "housing" / "001.xml").write_text('<createTable tableName="building">')
        self.assertEqual(erd.owners(d), {"building": "housing"})

    def test_main_keeps_prose_outside_the_markers(self):
        d = Path(tempfile.mkdtemp())
        (d / "schema.json").write_text('{"tables": {"t": {"id": "uuid PK"}}, "foreignKeys": []}')
        (d / "cl").mkdir()
        md = d / "erd.md"
        md.write_text(f"intro\n{erd.BEGIN}\nold\n{erd.END}\noutro\n")
        self.assertEqual(erd.main(["--schema", str(d / "schema.json"), "--changelog", str(d / "cl"), "--erd", str(md)]), 0)
        text = md.read_text()
        self.assertTrue(text.startswith("intro\n"))
        self.assertTrue(text.endswith("outro\n"))
        self.assertNotIn("old", text)


if __name__ == "__main__":
    unittest.main()
