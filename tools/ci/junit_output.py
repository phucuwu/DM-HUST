"""Bundle Maven JUnit suites for GitHub job outputs without logs or JVM properties."""

import argparse
import base64
import gzip
from pathlib import Path
from xml.etree import ElementTree as ET

MAX_OUTPUT_BYTES = 120_000

F16_SUITES = (
    "vn.edu.hust.dmhust.modules.finance.payment.PaymentOwnerIT",
    "vn.edu.hust.dmhust.modules.finance.payment.PaymentClaimIT",
    "vn.edu.hust.dmhust.modules.finance.payment.ReceivingInstructionsIT",
    "vn.edu.hust.dmhust.modules.finance.payment.StaticTransferInstructionsIT",
    "vn.edu.hust.dmhust.modules.finance.payment.ReceiptVerificationIT",
    "vn.edu.hust.dmhust.modules.finance.payment.PaymentReconciliationIT",
    "vn.edu.hust.dmhust.modules.finance.payment.PaymentRetentionIT",
    "vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.FinanceMasterActivationIT",
)


def bundle(directory: Path) -> str:
    suites = ET.Element("testsuites")
    for path in sorted(directory.rglob("TEST-*.xml")):
        suite = ET.parse(path).getroot()
        for parent in suite.iter():
            for child in list(parent):
                if child.tag in {"properties", "system-out", "system-err"}:
                    parent.remove(child)
        suites.append(suite)
    if suites.find(".//testcase") is None:
        raise ValueError(f"No JUnit cases in {directory}")
    compressed = gzip.compress(ET.tostring(suites, encoding="utf-8"), mtime=0)
    encoded = base64.b64encode(compressed)
    # Each job output becomes one environment variable on the Linux runner.
    if len(encoded) > MAX_OUTPUT_BYTES:
        raise ValueError(
            f"JUnit output too large ({len(encoded)} bytes > {MAX_OUTPUT_BYTES}) in {directory}"
        )
    return encoded.decode("ascii")


def print_f16_summary(reports_dir: Path) -> None:
    by_class: dict[str, list[tuple[str, str]]] = {}
    for path in sorted(reports_dir.rglob("TEST-*.xml")):
        root = ET.parse(path).getroot()
        for case in root.iter("testcase"):
            cls = case.attrib.get("classname", "")
            verdict = next(
                (node.tag for node in case if node.tag in {"error", "failure", "skipped"}),
                "pass",
            )
            by_class.setdefault(cls, []).append((case.attrib.get("name", ""), verdict))
    for qualified in F16_SUITES:
        suite = qualified.rsplit(".", 1)[-1]
        cases = by_class.get(qualified)
        if not cases:
            print(f"{suite} JUnit report unavailable")
            continue
        for name, verdict in cases:
            print(f"{suite} {name} {verdict}")


def main() -> None:
    parser = argparse.ArgumentParser()
    sub = parser.add_subparsers(dest="command", required=True)

    enc = sub.add_parser("encode")
    enc.add_argument("--dir", type=Path, required=True)
    enc.add_argument("--name", required=True)

    f16 = sub.add_parser("f16-summary")
    f16.add_argument("--reports", type=Path, required=True)

    args = parser.parse_args()
    if args.command == "encode":
        print(f"{args.name}={bundle(args.dir)}")
    else:
        print_f16_summary(args.reports)


if __name__ == "__main__":
    main()
