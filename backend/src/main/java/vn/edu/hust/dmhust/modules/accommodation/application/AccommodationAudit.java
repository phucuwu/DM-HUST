package vn.edu.hust.dmhust.modules.accommodation.application;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.accommodation.domain.AllocationSkip;
import vn.edu.hust.dmhust.modules.accommodation.domain.CancellationRequest;
import vn.edu.hust.dmhust.modules.accommodation.domain.CancellationRequestStatus;
import vn.edu.hust.dmhust.modules.accommodation.domain.RoomAssignment;
import vn.edu.hust.dmhust.platform.audit.AuditContext;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
import vn.edu.hust.dmhust.platform.audit.AuditedOperations;

/**
 * Audit rows of the accommodation writes (AC-S2-F14-009-03). Event types and targets are D's
 * proposal, sent to A for confirmation (15-approval-record-s2-f14 Q-A-1, pending):
 *
 * <ul>
 *   <li>a success targets the request ({@code CANCELLATION_REQUEST});
 *   <li>a refused submit targets the assignment ({@code ROOM_ASSIGNMENT}), because no request
 *       exists;
 *   <li>a refused withdrawal targets the request;
 *   <li>an allocation targets its assignment, and a refused one the room ({@code ROOM}).
 * </ul>
 *
 * <p>Every row carries the business context of 2.08's audit-history review (platform {@link
 * AuditContext}, PR #125): domain {@code RESIDENCY}, the role the actor used, and the effective
 * time. A student's own request takes effect when it is recorded, so the effective time is the
 * recording instant: the request's own time on a success, the refusal's time on a rejection (tasks
 * T018, T043).
 */
public final class AccommodationAudit {

  public static final String CANCELLATION_REQUEST_SUBMITTED = "CANCELLATION_REQUEST_SUBMITTED";
  public static final String CANCELLATION_REQUEST_WITHDRAWN = "CANCELLATION_REQUEST_WITHDRAWN";

  public static final String ROOM_ALLOCATED = "ROOM_ALLOCATED";

  public static final String TARGET_REQUEST = "CANCELLATION_REQUEST";
  public static final String TARGET_ASSIGNMENT = "ROOM_ASSIGNMENT";

  /** The target of a refused allocation: no assignment exists. */
  public static final String TARGET_ROOM = "ROOM";

  /** The domain of every 2.05 audit row ({@link AuditContext#DOMAINS}). */
  public static final String DOMAIN = "RESIDENCY";

  /** The role a student acts in, as the {@code role} table names it. */
  public static final String ROLE_STUDENT = "STUDENT";

  /** The role staff commands need (S2-F12 operations), as the {@code role} table names it. */
  public static final String ROLE_STAFF = "ACCOMMODATION_STAFF";

  private AccommodationAudit() {}

  /** The context of a student's own write, effective when recorded. */
  // TRACE: US-S2-F14-009 AC-S2-F14-009-03
  static AuditContext studentContext(Instant effectiveAt) {
    return new AuditContext(DOMAIN, ROLE_STUDENT, effectiveAt, null);
  }

  public static AuditEntry submitted(UUID student, CancellationRequest request) {
    Map<String, Object> values = new LinkedHashMap<>();
    values.put("assignmentId", request.assignmentId().toString());
    values.put("status", request.status().name());
    values.put("reason", request.reason());
    return AuditEntry.byUser(
            student,
            CANCELLATION_REQUEST_SUBMITTED,
            TARGET_REQUEST,
            request.id().toString(),
            null,
            values)
        .withContext(studentContext(request.submittedAt()));
  }

  public static AuditedOperations.Rejection submitRefused(
      UUID student, UUID assignmentId, String reason, String code, Instant refusedAt) {
    Map<String, Object> values = new LinkedHashMap<>();
    values.put("assignmentId", assignmentId.toString());
    values.put("status", CancellationRequestStatus.PENDING.name());
    values.put("reason", reason);
    return new AuditedOperations.Rejection(
        AuditEntry.byUser(
                student,
                CANCELLATION_REQUEST_SUBMITTED,
                TARGET_ASSIGNMENT,
                assignmentId.toString(),
                null,
                values)
            .withContext(studentContext(refusedAt)),
        code);
  }

  public static AuditEntry withdrawn(UUID student, CancellationRequest withdrawn) {
    Map<String, Object> values = new LinkedHashMap<>();
    values.put("assignmentId", withdrawn.assignmentId().toString());
    values.put("status", withdrawn.status().name());
    return AuditEntry.byUser(
            student,
            CANCELLATION_REQUEST_WITHDRAWN,
            TARGET_REQUEST,
            withdrawn.id().toString(),
            Map.of("status", CancellationRequestStatus.PENDING.name()),
            values)
        .withContext(studentContext(withdrawn.withdrawnAt()));
  }

  public static AuditedOperations.Rejection withdrawRefused(
      UUID student, UUID requestId, String code, Instant refusedAt) {
    return new AuditedOperations.Rejection(
        AuditEntry.byUser(
                student,
                CANCELLATION_REQUEST_WITHDRAWN,
                TARGET_REQUEST,
                requestId.toString(),
                null,
                Map.of("status", CancellationRequestStatus.WITHDRAWN.name()))
            .withContext(studentContext(refusedAt)),
        code);
  }

  /** An allocation, effective when recorded; the skips are references and codes only. */
  // TRACE: US-S2-F14-001 AC-S2-F14-001-01 AC-S2-F14-001-02
  public static AuditEntry allocated(
      UUID staff, RoomAssignment assignment, List<AllocationSkip> skips, Instant at) {
    Map<String, Object> values = new LinkedHashMap<>();
    values.put("status", assignment.status().name());
    values.put("roomId", assignment.roomId().toString());
    values.put("applicationId", assignment.applicationId().toString());
    values.put("startDate", assignment.startDate().toString());
    values.put("expectedEndDate", assignment.expectedEndDate().toString());
    values.put(
        "skips",
        skips.stream()
            .map(s ->
                Map.of("applicationId", s.applicationId().toString(), "reason", s.reason().name()))
            .toList());
    return AuditEntry.byUser(
            staff, ROOM_ALLOCATED, TARGET_ASSIGNMENT, assignment.id().toString(), null, values)
        .withContext(staffContext(at));
  }

  // TRACE: US-S2-F14-001 AC-S2-F14-001-10
  public static AuditedOperations.Rejection allocationRefused(
      UUID staff, UUID roomId, UUID applicationId, String code, Instant refusedAt) {
    return new AuditedOperations.Rejection(
        AuditEntry.byUser(
                staff,
                ROOM_ALLOCATED,
                TARGET_ROOM,
                roomId.toString(),
                null,
                Map.of("applicationId", applicationId.toString()))
            .withContext(staffContext(refusedAt)),
        code);
  }

  private static AuditContext staffContext(Instant effectiveAt) {
    return new AuditContext(DOMAIN, ROLE_STAFF, effectiveAt, null);
  }
}
