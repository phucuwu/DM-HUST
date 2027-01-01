import base64
import contextlib
import gzip
import io
import tempfile
import unittest
from pathlib import Path
from xml.etree import ElementTree as ET

from tools.ci.junit_output import F16_SUITES, MAX_OUTPUT_BYTES, bundle, print_f16_summary
from tools.traceability.traceability.trace import junit_testcases


class JUnitOutputTest(unittest.TestCase):
    def test_round_trip_preserves_all_verdicts_and_duplicates(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            for i, status in enumerate(("", "<failure/>", "<error/>", "<skipped/>")):
                (root / f"TEST-{i}.xml").write_text(
                    "<testsuite><properties>private</properties>"
                    '<testcase classname="Example" name="same">'
                    f"{status}<system-out>private</system-out></testcase>"
                    "<system-err>private</system-err></testsuite>",
                    encoding="utf-8",
                )
            xml = gzip.decompress(base64.b64decode(bundle(root)))
            self.assertNotIn(b"private", xml)
            merged = root / "merged.xml"
            merged.write_bytes(xml)
            cases, issues = junit_testcases([merged])
            self.assertFalse(issues)
            self.assertEqual(
                [case["status"] for case in cases],
                ["PASSED", "FAILED", "FAILED", "SKIPPED"],
            )
            self.assertTrue(
                all(
                    case["class_name"] == "Example" and case["name"] == "same"
                    for case in cases
                )
            )

    def test_missing_or_invalid_reports_fail(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            with self.assertRaises(ValueError):
                bundle(root)
            (root / "TEST-broken.xml").write_text("<testsuite>", encoding="utf-8")
            with self.assertRaises(ET.ParseError):
                bundle(root)

    def test_oversized_output_fails_closed(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            # Incompressible pseudo-random characters exceed MAX_OUTPUT_BYTES even after gzip.
            import random

            rng = random.Random(0)
            alphabet = "abcdefghijklmnopqrstuvwxyz0123456789"
            payload = "".join(rng.choice(alphabet) for _ in range(MAX_OUTPUT_BYTES + 20_000))
            (root / "TEST-big.xml").write_text(
                f'<testsuite><testcase classname="Big" name="{payload}"/></testsuite>',
                encoding="utf-8",
            )
            with self.assertRaises(ValueError):
                bundle(root)

    def test_f16_summary_reads_merged_shard_xml(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            owner = F16_SUITES[0]
            (root / "TEST-it-shard-1.xml").write_text(
                f'<testsuites><testsuite><testcase classname="{owner}" name="readsOwnInvoice"/>'
                f'</testsuite></testsuites>',
                encoding="utf-8",
            )
            buf = io.StringIO()
            with contextlib.redirect_stdout(buf):
                print_f16_summary(root)
            lines = buf.getvalue().splitlines()
            self.assertIn("PaymentOwnerIT readsOwnInvoice pass", lines)
            self.assertIn("PaymentClaimIT JUnit report unavailable", lines)


if __name__ == "__main__":
    unittest.main()
