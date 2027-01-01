"""Deterministic, context-clustered LPT sharding for backend Failsafe integration tests."""

import argparse
import re
from collections import defaultdict
from pathlib import Path
from xml.etree import ElementTree as ET

CONTAINER_IMAGE_IT = "vn.edu.hust.dmhust.platform.ContainerImageIT"
OPENAPI_CONTENT_IT = "vn.edu.hust.dmhust.platform.web.OpenApiContentIT"
DEFAULT_WEIGHT = 1.6
OPENAPI_LINT_OVERHEAD = 10.0

_CONTEXT_OVERRIDE_RE = re.compile(
    r"@(Import|TestPropertySource|ActiveProfiles|DynamicPropertySource|MockitoBean|MockBean)\b"
)
_EXTENDS_RE = re.compile(r"\bclass\s+\w+\s+extends\s+(\w+)")

# Post-template measured seconds from backend-ci run 52946232860 (falling back to run 52902138275
# for shard-first tests that paid the one-time container pull). Any unlisted class uses DEFAULT_WEIGHT.
WEIGHTS: dict[str, float] = {
    OPENAPI_CONTENT_IT: 6.09 + OPENAPI_LINT_OVERHEAD,
    "vn.edu.hust.dmhust.modules.accommodation.infrastructure.persistence.AccommodationMigrationIT": 29.95,
    "vn.edu.hust.dmhust.modules.identity.application.BootstrapIT": 25.3,
    "vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.FinanceMasterActivationIT": 22.28,
    "vn.edu.hust.dmhust.modules.finance.acceptance.FinanceOutcomeDeliveryReplayIT": 16.46,
    "vn.edu.hust.dmhust.modules.identity.application.LoginLockoutConcurrencyIT": 15.1,
    "vn.edu.hust.dmhust.platform.security.DocumentationExposureIT": 14.99,
    "vn.edu.hust.dmhust.modules.identity.infrastructure.config.StaffSeedIT": 13.53,
    "vn.edu.hust.dmhust.modules.notification.application.reminder.ReminderPostedBalanceIT": 12.18,
    "vn.edu.hust.dmhust.modules.finance.application.clearance.FinancialReadinessQueryIT": 11.59,
    "vn.edu.hust.dmhust.modules.identity.application.ChangePasswordConcurrencyIT": 11.19,
    "vn.edu.hust.dmhust.modules.finance.payment.ReceiptVerificationIT": 11.04,
    "vn.edu.hust.dmhust.system.PostedBalanceConsumersIT": 11.01,
    "vn.edu.hust.dmhust.modules.occupancy.api.OccupancyContractConformanceIT": 10.92,
    "vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.InvoicePaymentMigrationIT": 10.82,
    "vn.edu.hust.dmhust.platform.persistence.MigrationIT": 10.78,
    "vn.edu.hust.dmhust.modules.accommodation.api.CancellationRequestContentionIT": 10.37,
    "vn.edu.hust.dmhust.modules.student.application.CorrectionRequestConcurrencyIT": 10.25,
    "vn.edu.hust.dmhust.modules.student.application.ProfileSubmissionConcurrencyIT": 10.15,
    "vn.edu.hust.dmhust.modules.finance.payment.PaymentOwnerIT": 10.1,
    "vn.edu.hust.dmhust.platform.management.PrometheusManagementIT": 9.53,
    "vn.edu.hust.dmhust.modules.identity.application.PasswordResetConcurrencyIT": 9.36,
    "vn.edu.hust.dmhust.modules.finance.infrastructure.FinanceActorGuardIT": 9.33,
    "vn.edu.hust.dmhust.modules.finance.payment.PaymentClaimIT": 9.2,
    "vn.edu.hust.dmhust.modules.accommodation.application.ResidencyRaceIT": 8.77,
    "vn.edu.hust.dmhust.modules.identity.application.LastAdministratorIT": 8.68,
    "vn.edu.hust.dmhust.modules.finance.api.FinanceMeterReplacementHttpIT": 8.08,
    "vn.edu.hust.dmhust.modules.identity.infrastructure.security.SessionLockContentionIT": 7.92,
    "vn.edu.hust.dmhust.platform.security.HealthProbeIT": 7.83,
    "vn.edu.hust.dmhust.modules.finance.api.FinanceEvidenceHttpIT": 7.46,
    "vn.edu.hust.dmhust.modules.identity.application.IdentityAuditIT": 7.06,
    "vn.edu.hust.dmhust.modules.student.application.ProfileReviewConcurrencyIT": 7.01,
    "vn.edu.hust.dmhust.modules.finance.payment.PaymentRetentionIT": 6.34,
    "vn.edu.hust.dmhust.modules.finance.api.FinanceImportReadHttpIT": 6.32,
    "vn.edu.hust.dmhust.modules.finance.acceptance.ReceiptPostingIT": 6.21,
    "vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.UnissuedUtilityCorrectionTargetRepositoryIT": 6.09,
    "vn.edu.hust.dmhust.modules.finance.api.FinanceImportAcceptHttpIT": 5.91,
    "vn.edu.hust.dmhust.system.LoadSeedSchemaIT": 5.69,
    "vn.edu.hust.dmhust.modules.finance.api.FinanceTariffCreateHttpIT": 5.66,
    "vn.edu.hust.dmhust.modules.finance.payment.PaymentReconciliationIT": 5.6,
    "vn.edu.hust.dmhust.modules.student.application.CorrectionConcurrencyIT": 5.56,
    "vn.edu.hust.dmhust.modules.identity.infrastructure.web.ContractConformanceIT": 5.5,
    "vn.edu.hust.dmhust.modules.housing.application.RoomInventoryQueryIT": 5.44,
    "vn.edu.hust.dmhust.modules.identity.application.google.GoogleIdentityIT": 5.43,
    "vn.edu.hust.dmhust.modules.occupancy.api.OccupancyHttpIT": 5.27,
    "vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.BillingIssueWriteRepositoryIT": 4.06,
    "vn.edu.hust.dmhust.modules.finance.payment.ReceivingInstructionsIT": 4.02,
    "vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.CorrectionBuildingBlocksIT": 3.63,
    "vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.MeterAssignmentRepositoryIT": 3.04,
    "vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.PostedBalanceQueryIT": 2.81,
    "vn.edu.hust.dmhust.system.RegistrationToPaymentJourneyIT": 2.64,
    "vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.GeneratedObligationGuardIT": 2.4,
    "vn.edu.hust.dmhust.system.JourneyBlockedStepIT": 1.77,
}


def discover_classes(
    test_root: Path,
) -> tuple[list[str], set[str], dict[str, str]]:
    """Return (runnable_it_classes, performance_only_it_classes, context_clusters)."""
    runnable: list[str] = []
    performance_only: set[str] = set()
    clusters: dict[str, str] = {}
    for path in sorted(test_root.rglob("*IT.java")):
        fqcn = path.relative_to(test_root).with_suffix("").as_posix().replace("/", ".")
        if fqcn == CONTAINER_IMAGE_IT:
            continue
        text = path.read_text(encoding="utf-8")
        if re.search(rf"\babstract\s+class\s+{re.escape(path.stem)}\b", text):
            continue
        runnable.append(fqcn)
        ext = _EXTENDS_RE.search(text)
        if ext and not _CONTEXT_OVERRIDE_RE.search(text):
            clusters[fqcn] = f"base:{ext.group(1)}"
        else:
            clusters[fqcn] = f"own:{fqcn}"
        test_count = len(re.findall(r"@(?:Parameterized)?Test\b", text))
        perf_count = len(re.findall(r'@Tag\("performance"\)', text))
        if test_count > 0 and perf_count >= test_count:
            performance_only.add(fqcn)
    return runnable, performance_only, clusters


def assign_shards(
    classes: list[str],
    total: int,
    clusters: dict[str, str] | None = None,
) -> list[list[str]]:
    if total < 1:
        raise ValueError(f"total must be >= 1, got {total}")
    grouped: dict[str, list[str]] = defaultdict(list)
    for cls in classes:
        key = clusters.get(cls, f"own:{cls}") if clusters else f"own:{cls}"
        grouped[key].append(cls)

    units = [
        (sum(WEIGHTS.get(c, DEFAULT_WEIGHT) for c in members), key, sorted(members))
        for key, members in grouped.items()
    ]
    units.sort(key=lambda item: (-item[0], item[1]))

    shards: list[list[str]] = [[] for _ in range(total)]
    loads = [0.0] * total
    for weight, _, members in units:
        idx = min(range(total), key=lambda i: (loads[i], i))
        shards[idx].extend(members)
        loads[idx] += weight
    for shard in shards:
        shard.sort()
    return shards


def verify_reports(test_root: Path, reports_dir: Path, total: int) -> list[str]:
    runnable, perf_only, clusters = discover_classes(test_root)
    shards = assign_shards(runnable, total, clusters)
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
                # A @Nested class reports as Outer$Inner; the source file is Outer.
                reported.add(cls.split("$", 1)[0])
    return sorted((set(runnable) - perf_only) - reported)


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
        runnable, _, clusters = discover_classes(args.test_root)
        shards = assign_shards(runnable, args.total, clusters)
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
