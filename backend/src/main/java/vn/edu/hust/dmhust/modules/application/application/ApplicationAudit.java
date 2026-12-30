package vn.edu.hust.dmhust.modules.application.application;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import vn.edu.hust.dmhust.platform.audit.ActorType;
import vn.edu.hust.dmhust.platform.audit.AuditContext;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;

/**
 * The audit rows of 2.04 (contracts/notification-producer.md §2). Every row names the domain {@code
 * APPLICATION} and the role the actor used, so that 2.08's history review finds it (009-03).
 */
public final class ApplicationAudit {

  /** The domain of every 2.04 audit row ({@link AuditContext#DOMAINS}). */
  public static final String DOMAIN = "APPLICATION";

  public static final String TARGET_APPLICATION = "APPLICATION";
  public static final String TARGET_APPEAL = "APPEAL";
  public static final String TARGET_INTAKE = "INTAKE";

  public static final String APPLICATION_REJECTED = "APPLICATION_REJECTED";

  static final String ROLE_STUDENT = "STUDENT";
  static final String ROLE_STAFF = "ACCOMMODATION_STAFF";
  static final String ROLE_SYSTEM = "SYSTEM";

  private ApplicationAudit() {}

  /** A student's write on their own record. */
  // TRACE: US-S2-F13-009 AC-S2-F13-009-03
  public static AuditEntry byStudent(
      UUID student,
      String event,
      String targetType,
      UUID target,
      Map<String, Object> oldValues,
      Map<String, Object> newValues) {
    return AuditEntry.byUser(student, event, targetType, target.toString(), oldValues, newValues)
        .withContext(new AuditContext(DOMAIN, ROLE_STUDENT, null, null));
  }

  /** A write by Accommodation Staff. */
  // TRACE: US-S2-F13-009 AC-S2-F13-009-03
  public static AuditEntry byStaff(
      UUID staff,
      String event,
      String targetType,
      UUID target,
      Map<String, Object> oldValues,
      Map<String, Object> newValues) {
    return correcting(staff, event, targetType, target, oldValues, newValues, null);
  }

  /** A staff write that overturns what the audit row {@code corrects} recorded. */
  // TRACE: US-S2-F13-009 AC-S2-F13-009-03
  public static AuditEntry correcting(
      UUID staff,
      String event,
      String targetType,
      UUID target,
      Map<String, Object> oldValues,
      Map<String, Object> newValues,
      UUID corrects) {
    return AuditEntry.byUser(staff, event, targetType, target.toString(), oldValues, newValues)
        .withContext(new AuditContext(DOMAIN, ROLE_STAFF, null, corrects));
  }

  /** A write by a job; {@code effectiveAt} is null when it takes effect when recorded. */
  // TRACE: US-S2-F13-009 AC-S2-F13-009-03
  public static AuditEntry bySystem(
      String event,
      String targetType,
      UUID target,
      Map<String, Object> oldValues,
      Map<String, Object> newValues,
      Instant effectiveAt) {
    return AuditEntry.withoutAccount(
            ActorType.SYSTEM, event, targetType, target.toString(), oldValues, newValues)
        .withContext(new AuditContext(DOMAIN, ROLE_SYSTEM, effectiveAt, null));
  }
}
