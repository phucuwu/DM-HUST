import base64
import gzip
import tempfile
import unittest
from pathlib import Path
from xml.etree import ElementTree as ET

from tools.ci.junit_output import bundle
from tools.traceability.traceability.trace import junit_testcases


class JUnitOutputTest(unittest.TestCase):
    def test_round_trip_preserves_all_verdicts_and_duplicates(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            for i, status in enumerate(("", "<failure/>", "<error/>", "<skipped/>")):
                (root / f"TEST-{i}.xml").write_text(
                    '<testsuite><properties>private</properties>'
                    '<testcase classname="Example" name="same">'
                    f'{status}<system-out>private</system-out></testcase>'
                    '<system-err>private</system-err></testsuite>'
                )
            xml = gzip.decompress(base64.b64decode(bundle(root)))
            self.assertNotIn(b"private", xml)
            merged = root / "merged.xml"
            merged.write_bytes(xml)
            cases, issues = junit_testcases([merged])
            self.assertFalse(issues)
            self.assertEqual([case["status"] for case in cases],
                             ["PASSED", "FAILED", "FAILED", "SKIPPED"])
            self.assertTrue(all(case["class_name"] == "Example" and case["name"] == "same"
                                for case in cases))

    def test_missing_or_invalid_reports_fail(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            with self.assertRaises(ValueError):
                bundle(root)
            (root / "TEST-broken.xml").write_text("<testsuite>")
            with self.assertRaises(ET.ParseError):
                bundle(root)
