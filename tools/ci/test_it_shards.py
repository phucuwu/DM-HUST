import tempfile
import unittest
from collections import defaultdict
from pathlib import Path

from tools.ci.it_shards import (
    CONTAINER_IMAGE_IT,
    OPENAPI_CONTENT_IT,
    assign_shards,
    discover_classes,
    verify_reports,
)


class ItShardsTest(unittest.TestCase):
    def test_partition_covers_every_repo_it_once_and_keeps_shared_contexts_together(self):
        test_root = Path("backend/src/test/java")
        runnable, perf_only, clusters = discover_classes(test_root)
        self.assertNotIn(CONTAINER_IMAGE_IT, runnable)
        self.assertIn(OPENAPI_CONTENT_IT, runnable)
        self.assertGreaterEqual(len(runnable), 290)
        self.assertIn(
            "vn.edu.hust.dmhust.modules.identity.SignInPerformanceIT",
            perf_only,
        )

        shards = assign_shards(runnable, 6, clusters)
        self.assertEqual(len(shards), 6)
        self.assertTrue(all(shards))
        union = [cls for shard in shards for cls in shard]
        self.assertEqual(sorted(union), sorted(runnable))
        self.assertEqual(len(union), len(set(union)))
        self.assertEqual(sum(OPENAPI_CONTENT_IT in s for s in shards), 1)

        cluster_shards: dict[str, set[int]] = defaultdict(set)
        for i, shard in enumerate(shards):
            for cls in shard:
                if clusters[cls].startswith("base:"):
                    cluster_shards[clusters[cls]].add(i)
        self.assertTrue(cluster_shards)
        self.assertTrue(
            all(len(indices) == 1 for indices in cluster_shards.values()),
            f"Shared Spring context split across shards: {cluster_shards}",
        )

    def test_verify_reports_detects_missing_class(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            test_root = root / "src"
            pkg = test_root / "example"
            pkg.mkdir(parents=True)
            (pkg / "AlphaIT.java").write_text("class AlphaIT { @Test void a() {} }", encoding="utf-8")
            (pkg / "BetaIT.java").write_text("class BetaIT { @Test void b() {} }", encoding="utf-8")
            (pkg / "PerfIT.java").write_text(
                'class PerfIT { @Test @Tag("performance") void p() {} }',
                encoding="utf-8",
            )
            (pkg / "BaseIT.java").write_text("abstract class BaseIT {}", encoding="utf-8")

            reports = root / "reports"
            reports.mkdir()
            (reports / "TEST-1.xml").write_text(
                '<testsuite><testcase classname="example.AlphaIT" name="a"/></testsuite>',
                encoding="utf-8",
            )
            self.assertEqual(verify_reports(test_root, reports, 2), ["example.BetaIT"])
            (reports / "TEST-2.xml").write_text(
                '<testsuite><testcase classname="example.BetaIT$Nested" name="b"/></testsuite>',
                encoding="utf-8",
            )
            self.assertEqual(verify_reports(test_root, reports, 2), [])


if __name__ == "__main__":
    unittest.main()
