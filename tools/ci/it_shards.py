"""Deterministic, zero-gap LPT sharding for backend Failsafe integration tests."""

import argparse
import re
from pathlib import Path
from xml.etree import ElementTree as ET

CONTAINER_IMAGE_IT = "vn.edu.hust.dmhust.platform.ContainerImageIT"
OPENAPI_CONTENT_IT = "vn.edu.hust.dmhust.platform.web.OpenApiContentIT"
DEFAULT_WEIGHT = 1.2
OPENAPI_LINT_OVERHEAD = 10.0

# Measured seconds from backend-ci run 52902138275, adjusted for template DB cloning.
# Any class not listed here receives DEFAULT_WEIGHT and is still assigned to a shard.
WEIGHTS: dict[str, float] = {
    OPENAPI_CONTENT_IT: 1.05 + OPENAPI_LINT_OVERHEAD,
    "vn.edu.hust.dmhust.modules.identity.application.BootstrapIT": 15.36,
    "vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.AccommodationMigrationIT": 14.5,
    "vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.FinanceMasterActivationIT": 14.0,
    "vn.edu.hust.dmhust.modules.identity.application.ChangePasswordConcurrencyIT": 13.38,
    "vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.BillingIssueWriteRepositoryIT": 12.6,
    "vn.edu.hust.dmhust.modules.finance.application.clearance.FinancialReadinessQueryIT": 11.59,
    "vn.edu.hust.dmhust.platform.persistence.MigrationIT": 10.42,
    "vn.edu.hust.dmhust.modules.accommodation.api.CancellationRequestContentionIT": 10.34,
    "vn.edu.hust.dmhust.modules.identity.infrastructure.config.StaffSeedIT": 10.13,
    "vn.edu.hust.dmhust.modules.finance.payment.ReceiptVerificationIT": 10.1,
    "vn.edu.hust.dmhust.platform.security.DocumentationExposureIT": 9.26,
    "vn.edu.hust.dmhust.modules.identity.application.LoginLockoutConcurrencyIT": 9.19,
    "vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.CorrectionBuildingBlocksIT": 8.4,
    "vn.edu.hust.dmhust.platform.security.HealthProbeIT": 7.91,
    "vn.edu.hust.dmhust.modules.student.application.ProfileSubmissionConcurrencyIT": 7.08,
    "vn.edu.hust.dmhust.modules.identity.application.PasswordResetConcurrencyIT": 6.85,
    "vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.UnissuedUtilityCorrectionTargetRepositoryIT": 6.8,
    "vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.InvoicePaymentMigrationIT": 6.7,
    "vn.edu.hust.dmhust.modules.student.application.CorrectionRequestConcurrencyIT": 6.65,
    "vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.PostedBalanceQueryIT": 6.2,
    "vn.edu.hust.dmhust.modules.identity.application.LastAdministratorIT": 6.19,
    "vn.edu.hust.dmhust.platform.management.PrometheusManagementIT": 5.92,
    "vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.MeterAssignmentRepositoryIT": 5.8,
    "vn.edu.hust.dmhust.modules.finance.payment.PaymentClaimIT": 5.3,
    "vn.edu.hust.dmhust.modules.identity.application.google.GoogleIdentityIT": 5.21,
    "vn.edu.hust.dmhust.modules.identity.infrastructure.security.SessionLockContentionIT": 5.15,
    "vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.GeneratedObligationGuardIT": 5.1,
    "vn.edu.hust.dmhust.modules.finance.payment.PaymentOwnerIT": 5.1,
    "vn.edu.hust.dmhust.modules.identity.application.IdentityAuditIT": 4.67,
    "vn.edu.hust.dmhust.modules.accommodation.application.ResidencyRaceIT": 4.47,
    "vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.RoomUtilitySourceRepositoryIT": 4.3,
    "vn.edu.hust.dmhust.system.PostedBalanceConsumersIT": 4.24,
    "vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.ReadingImportProcessorIT": 4.2,
    "vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.MeterSchemaIT": 4.1,
    "vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.ChargeHistorySchemaIT": 3.8,
    "vn.edu.hust.dmhust.modules.student.application.CorrectionConcurrencyIT": 3.75,
    "vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.MeterReplacementCommandIT": 3.6,
    "vn.edu.hust.dmhust.modules.finance.api.PaymentOpenApiIT": 3.6,
    "vn.edu.hust.dmhust.modules.finance.payment.ReceivingInstructionsIT": 3.1,
    "vn.edu.hust.dmhust.modules.finance.api.FinanceRouteSecurityMatrixHttpIT": 2.9,
    "vn.edu.hust.dmhust.modules.finance.api.FinanceEvidenceHttpIT": 2.8,
    "vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.FinancialReadinessIT": 2.8,
    "vn.edu.hust.dmhust.modules.finance.api.FinanceResidencyCorrectionHttpIT": 2.7,
    "vn.edu.hust.dmhust.modules.finance.api.FinanceAdjustmentReadHttpIT": 2.7,
    "vn.edu.hust.dmhust.modules.finance.api.FinanceBillingBatchHttpIT": 2.7,
    "vn.edu.hust.dmhust.modules.finance.api.FinanceCorrectionWritesHttpIT": 2.6,
    "vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.FinancialReferenceSchemaIT": 2.5,
    "vn.edu.hust.dmhust.modules.notification.application.reminder.ReminderPostedBalanceIT": 2.4,
    "vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.ReadingSnapshotRepositoryIT": 2.3,
}


def discover_classes(test_root: Path) -> tuple[list[str], set[str]]:
    """Return (runnable_it_classes, performance_only_it_classes)."""
    runnable: list[str] = []
    performance_only: set[str] = set()
    for path in sorted(test_root.rglob("*IT.java")):
        fqcn = path.relative_to(test_root).with_suffix("").as_posix().replace("/", ".")
        if fqcn == CONTAINER_IMAGE_IT:
            continue
        text = path.read_text(encoding="utf-8")
        if re.search(rf"\babstract\s+class\s+{re.escape(path.stem)}\b", text):
            continue
        runnable.append(fqcn)
        test_count = len(re.findall(r"@Test\b", text))
        perf_count = len(re.findall(r'@Tag\("performance"\)', text))
        if test_count > 0 and perf_count >= test_count:
            performance_only.add(fqcn)
    return runnable, performance_only


def assign_shards(classes: list[str], total: int) -> list[list[str]]:
    if total < 1:
        raise ValueError(f"total must be >= 1, got {total}")
    shards: list[list[str]] = [[] for _ in range(total)]
    loads = [0.0] * total
    ordered = sorted(classes, key=lambda c: (-WEIGHTS.get(c, DEFAULT_WEIGHT), c))
    for cls in ordered:
        idx = min(range(total), key=lambda i: (loads[i], i))
        shards[idx].append(cls)
        loads[idx] += WEIGHTS.get(cls, DEFAULT_WEIGHT)
    for shard in shards:
        shard.sort()
    return shards


def verify_reports(test_root: Path, reports_dir: Path, total: int) -> list[str]:
    runnable, perf_only = discover_classes(test_root)
    shards = assign_shards(runnable, total)
    union = [cls for shard in shards for cls in shard]
    if sorted(union) != sorted(runnable) or len(union) != len(set(union)):
        raise ValueError("Shard partition does not match discovered IT classes 1:1")
    if any(not shard for shard in shards):
        raise ValueError("At least one shard is empty")

    reported: set[str] = set()
    for path in sorted(reports_dir.rglob("TEST-*.xml")):
        root = ET.parse(path).getroot()
        for case in root.iter("testcase"):
            cls = case.attrib.get("classname", "")
            if cls:
                reported.add(cls)
    missing = sorted((set(runnable) - perf_only) - reported)
    return missing


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--test-root", type=Path, default=Path("backend/src/test/java"))
    sub = parser.add_subparsers(dest="command", required=True)

    lst = sub.add_parser("list")
    lst.add_argument("--shard", type=int, required=True)
    lst.add_argument("--total", type=int, required=True)

    ver = sub.add_parser("verify")
    ver.add_argument("--reports", type=Path, required=True)
    ver.add_argument("--total", type=int, required=True)

    args = parser.parse_args()
    if args.command == "list":
        if not 1 <= args.shard <= args.total:
            raise SystemExit(f"--shard must be between 1 and {args.total}")
        runnable, _ = discover_classes(args.test_root)
        shards = assign_shards(runnable, args.total)
        selected = shards[args.shard - 1]
        if not selected:
            raise SystemExit(f"Shard {args.shard}/{args.total} is empty")
        print(f"tests={','.join(selected)}")
        print(f"openapi={'true' if OPENAPI_CONTENT_IT in selected else 'false'}")
    else:
        missing = verify_reports(args.test_root, args.reports, args.total)
        if missing:
            raise SystemExit(f"Missing JUnit reports for IT classes: {', '.join(missing)}")


if __name__ == "__main__":
    main()
