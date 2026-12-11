package vn.edu.hust.dmhust.modules.accommodation.application;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.accommodation.domain.CancellationRequest;
import vn.edu.hust.dmhust.modules.accommodation.domain.CancellationRequestStatus;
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
 *   <li>a refused withdrawal targets the request.
 * </ul>
 */
public final class AccommodationAudit {

  public static final String CANCELLATION_REQUEST_SUBMITTED = "CANCELLATION_REQUEST_SUBMITTED";
  public static final String CANCELLATION_REQUEST_WITHDRAWN = "CANCELLATION_REQUEST_WITHDRAWN";

  public static final String TARGET_REQUEST = "CANCELLATION_REQUEST";
  public static final String TARGET_ASSIGNMENT = "ROOM_ASSIGNMENT";

  private AccommodationAudit() {}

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
        values);
  }

  public static AuditedOperations.Rejection submitRefused(
      UUID student, UUID assignmentId, String reason, String code) {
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
            values),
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
        values);
  }

  public static AuditedOperations.Rejection withdrawRefused(
      UUID student, UUID requestId, String code) {
    return new AuditedOperations.Rejection(
        AuditEntry.byUser(
            student,
            CANCELLATION_REQUEST_WITHDRAWN,
            TARGET_REQUEST,
            requestId.toString(),
            null,
            Map.of("status", CancellationRequestStatus.WITHDRAWN.name())),
        code);
  }
}
