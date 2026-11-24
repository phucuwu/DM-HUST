package vn.edu.hust.dmhust.modules.student.application.history.query;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.modules.student.application.ProfileAudit;
import vn.edu.hust.dmhust.modules.student.application.error.ProfileErrors;
import vn.edu.hust.dmhust.modules.student.domain.repository.write.StudentProfileWriteRepository;
import vn.edu.hust.dmhust.platform.audit.AuditQuery;
import vn.edu.hust.dmhust.platform.audit.AuditQuery.AuditView;

/**
 * A student reads the change history of their own profile (US-S1-F03-009; DEC §4.11 P-2). The
 * target is always the signed-in account. Only profile events are read, through an allowlist of
 * event types, so sign-in, lockout, password and session events never appear (AC-S1-F03-009-03).
 * Each entry names the role that acted, never the person: no name, email or account id
 * (AC-S1-F03-009-02). Opening the history records the time, which clears the administrator-change
 * notice (US-S1-F03-010).
 */
// TRACE: US-S1-F03-009 AC-S1-F03-009-01 AC-S1-F03-009-02 AC-S1-F03-009-03 AC-S1-F03-009-04
// TRACE: AC-S1-F03-009-05 BR-AUTH-04
@Service
public class ReadOwnHistoryHandler {

  /** The profile events a student sees, in the contract's {@code HistoryEntry.event} list. */
  static final Set<String> EVENTS =
      Set.of(
          ProfileAudit.SUBMITTED,
          ProfileAudit.APPROVED,
          ProfileAudit.REJECTED,
          ProfileAudit.CORRECTED,
          ProfileAudit.PHONE_UPDATED,
          ProfileAudit.CORRECTION_REQUESTED,
          ProfileAudit.CORRECTION_REQUEST_APPROVED,
          ProfileAudit.CORRECTION_REQUEST_REJECTED);

  /** Keys of the audit values that are not field changes. */
  private static final Set<String> NOT_FIELDS =
      Set.of(
          ProfileAudit.ACTOR_ROLE,
          "reason",
          "rejectionReason",
          "decisionReason",
          "requestId",
          "status");

  private static final Set<String> ROLES =
      Set.of("STUDENT", "HOUSING_MANAGER", "SYSTEM_ADMINISTRATOR");

  /** {@code HistoryEntry} of the contract. */
  public record HistoryEntry(
      Instant occurredAt, String event, String actorRole, List<Change> changes, String reason) {}

  public record Change(String field, String oldValue, String newValue) {}

  private final IdentityQueries identity;
  private final AuditQuery auditQuery;
  private final StudentProfileWriteRepository statements;
  private final TransactionTemplate transaction;
  private final Clock clock;

  public ReadOwnHistoryHandler(
      IdentityQueries identity,
      AuditQuery auditQuery,
      StudentProfileWriteRepository statements,
      PlatformTransactionManager transactions,
      Clock clock) {
    this.identity = identity;
    this.auditQuery = auditQuery;
    this.statements = statements;
    this.transaction = new TransactionTemplate(transactions);
    this.clock = clock;
  }

  // TRACE: US-S1-F03-009 AC-S1-F03-009-01 AC-S1-F03-009-02 AC-S1-F03-009-03 AC-S1-F03-009-04
  // TRACE: AC-S1-F03-009-05 BR-AUTH-04
  // TRACE: US-S1-F03-010 AC-S1-F03-010-02
  public Page<HistoryEntry> read(int page, int size) {
    CurrentAccount account = identity.current().orElseThrow(ProfileErrors::notSignedIn);
    if (!account.isStudent()) {
      throw ProfileErrors.forbidden("Only a Student account has a profile history");
    }
    UUID own = account.accountId();
    return transaction.execute(status -> {
      Page<AuditView> rows =
          auditQuery.forTarget(ProfileAudit.TARGET, own.toString(), EVENTS, page, size);
      statements.markHistoryViewed(own, clock.instant());
      return rows.map(ReadOwnHistoryHandler::entry);
    });
  }

  static HistoryEntry entry(AuditView row) {
    Map<String, Object> now = row.newValues() == null ? Map.of() : row.newValues();
    Map<String, Object> old = row.oldValues() == null ? Map.of() : row.oldValues();
    Set<String> fields = new LinkedHashSet<>(now.keySet());
    fields.addAll(old.keySet());
    fields.removeAll(NOT_FIELDS);
    List<Change> changes = new ArrayList<>();
    for (String field : fields) {
      changes.add(new Change(field, text(old.get(field)), text(now.get(field))));
    }
    Object status = now.get("status");
    if (status != null && row.eventType().startsWith("CORRECTION_REQUEST_")) {
      changes.add(new Change("requestStatus", text(old.get("status")), text(status)));
    }
    Object role = now.get(ProfileAudit.ACTOR_ROLE);
    String actorRole =
        role != null && ROLES.contains(role.toString()) ? role.toString() : "UNKNOWN";
    String reason = text(firstOf(now, "rejectionReason", "decisionReason", "reason"));
    return new HistoryEntry(row.occurredAt(), row.eventType(), actorRole, changes, reason);
  }

  private static Object firstOf(Map<String, Object> values, String... keys) {
    for (String key : keys) {
      if (values.get(key) != null) {
        return values.get(key);
      }
    }
    return null;
  }

  private static String text(Object value) {
    return value == null ? null : value.toString();
  }
}
