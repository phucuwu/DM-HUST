package vn.edu.hust.dmhust.modules.notification.application.audithistory;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;
import vn.edu.hust.dmhust.modules.notification.domain.NoticeKind;

/**
 * Which audit event types document each producer outcome kind, for the gap marking of AC
 * S2-F17-008-06 (proposal P-08). B, C and D delegated the list to A, derived from the code on
 * {@code main} (record 22 X-6); the derivation is {@code
 * specs/017-s2-notifications-reports/contracts/audit-event-catalog.md}.
 *
 * <p>Only kinds whose owner writes a documenting audit entry on the notice's own record are
 * declared. A kind without a declaration (the two reminder kinds) has no expected entry, so it
 * never makes a gap; it joins this map when its owner records one. The four 2.05 kinds joined with
 * D's commands (S2-F14 S3 and S4) and the feed of record 22 D-2; a move's notice links to its
 * residency event, the target of its entry (record 34). The two 2.06 kinds joined with C's emission
 * (S2-F15 finance audit catalog, record 29 AU-7), the two 2.07 posting kinds with C's receipt
 * posting (record 29 P-5/AU-8), and the rejected claim with the claim decisions of S2-F16.
 */
final class AuditDeclarations {

  private static final Map<NoticeKind, SortedSet<String>> DECLARED =
      new EnumMap<>(NoticeKind.class);

  static {
    // 2.04 (B): ManageReviewHandler and ManageAppealHandler; S2-F13 notification-producer §2
    DECLARED.put(NoticeKind.APPLICATION_APPROVED, sorted("APPLICATION_APPROVED"));
    DECLARED.put(NoticeKind.APPLICATION_REJECTED, sorted("APPLICATION_REJECTED"));
    DECLARED.put(NoticeKind.APPEAL_DECIDED, sorted("APPEAL_UPHELD", "APPEAL_DISMISSED"));
    // 2.05 (D): AccommodationAudit#allocated, #moved, #assignmentChanged and #decided, on the
    // record the notice links to (ROOM_ASSIGNMENT / assignment id; RESIDENCY_EVENT / event id;
    // CANCELLATION_REQUEST / request id)
    DECLARED.put(NoticeKind.ROOM_ALLOCATED, sorted("ROOM_ALLOCATED"));
    // a move: RESIDENCY_EVENT / the transfer event id (AccommodationAudit#moved; record 34)
    DECLARED.put(NoticeKind.ROOM_TRANSFERRED, sorted("ROOM_TRANSFERRED"));
    DECLARED.put(NoticeKind.ASSIGNMENT_CANCELLED, sorted("ASSIGNMENT_CANCELLED"));
    DECLARED.put(
        NoticeKind.CANCELLATION_REQUEST_DECIDED,
        sorted("CANCELLATION_REQUEST_APPROVED", "CANCELLATION_REQUEST_REJECTED"));
    // 2.06 (C): ManageBillingIssueHandler (INVOICE / invoice id) and ManageAdjustmentHandler
    // (ADJUSTMENT / adjustment id); S2-F15 finance-audit-catalog-proposal §4, record 29 AU-7
    DECLARED.put(NoticeKind.INVOICE_ISSUED, sorted("INVOICE_ISSUED"));
    DECLARED.put(NoticeKind.CHARGE_ADJUSTED, sorted("CHARGE_ADJUSTED"));
    // 2.07 posting side (C): ManageReceiptPostingHandler (PAYMENT_ACTION / F16 action id); S2-F15
    // receipt-posting-handoff-v1 §7, record 29 P-5/AU-8.
    DECLARED.put(NoticeKind.PAYMENT_CLAIM_CONFIRMED, sorted("PAYMENT_POSTED"));
    DECLARED.put(NoticeKind.PAYMENT_POSTING_CORRECTED, sorted("PAYMENT_POSTING_CORRECTED"));
    // 2.07 claim side: ManagePaymentClaimRejectionHandler (PAYMENT_CLAIM / claim id)
    DECLARED.put(NoticeKind.PAYMENT_CLAIM_REJECTED, sorted("PAYMENT_CLAIM_REJECTED"));
  }

  private AuditDeclarations() {}

  /** The event types any one of which documents {@code kind}; empty when none is declared. */
  // TRACE: US-S2-F17-008 AC-S2-F17-008-06
  static SortedSet<String> documenting(NoticeKind kind) {
    SortedSet<String> types = DECLARED.get(kind);
    return types == null ? new TreeSet<>() : new TreeSet<>(types);
  }

  /** The declared kinds of the notice sources named {@code sources}, by name. */
  static Set<String> declaredKinds(Set<String> sources) {
    Set<String> kinds = new TreeSet<>();
    DECLARED.keySet().stream()
        .filter(kind -> sources.contains(kind.source().name()))
        .forEach(kind -> kinds.add(kind.name()));
    return kinds;
  }

  private static SortedSet<String> sorted(String... types) {
    return new TreeSet<>(Set.of(types));
  }
}
