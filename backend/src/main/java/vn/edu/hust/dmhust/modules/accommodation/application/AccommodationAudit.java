package vn.edu.hust.dmhust.modules.accommodation.application;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.accommodation.domain.AllocationSkip;
import vn.edu.hust.dmhust.modules.accommodation.domain.CancellationRequest;
import vn.edu.hust.dmhust.modules.accommodation.domain.CancellationRequestStatus;
import vn.edu.hust.dmhust.modules.accommodation.domain.Clearance;
import vn.edu.hust.dmhust.modules.accommodation.domain.ClearanceReviewItem;
import vn.edu.hust.dmhust.modules.accommodation.domain.ResidencyEvent;
import vn.edu.hust.dmhust.modules.accommodation.domain.RoomAssignment;
import vn.edu.hust.dmhust.platform.audit.ActorType;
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
 *   <li>an allocation targets its assignment, and a refused one the room ({@code ROOM});
 *   <li>an arrival, a departure and a staff cancellation target the assignment, also when refused;
 *   <li>a transfer or continuation targets its residency event ({@code RESIDENCY_EVENT}), and a
 *       refused one the assignment;
 *   <li>a decision targets the request;
 *   <li>a correction or reversal targets the event it appends, and a refused one the event it was
 *       about;
 *   <li>a finalized clearance and its review items target the clearance ({@code CLEARANCE}). The
 *       system finalizes and raises, so those rows have no account and no role.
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

  public static final String CHECK_IN_RECORDED = "CHECK_IN_RECORDED";
  public static final String STAY_CONTINUED = "STAY_CONTINUED";
  public static final String ROOM_TRANSFERRED = "ROOM_TRANSFERRED";
  public static final String CHECK_OUT_RECORDED = "CHECK_OUT_RECORDED";
  public static final String ASSIGNMENT_CANCELLED = "ASSIGNMENT_CANCELLED";
  public static final String CANCELLATION_REQUEST_APPROVED = "CANCELLATION_REQUEST_APPROVED";
  public static final String CANCELLATION_REQUEST_REJECTED = "CANCELLATION_REQUEST_REJECTED";

  public static final String RESIDENCY_EVENT_CORRECTED = "RESIDENCY_EVENT_CORRECTED";
  public static final String RESIDENCY_EVENT_REVERSED = "RESIDENCY_EVENT_REVERSED";

  public static final String CLEARANCE_FINALIZED = "CLEARANCE_FINALIZED";
  public static final String CLEARANCE_REVIEW_ITEM_RAISED = "CLEARANCE_REVIEW_ITEM_RAISED";
  public static final String CLEARANCE_REVIEW_ITEM_RESOLVED = "CLEARANCE_REVIEW_ITEM_RESOLVED";

  public static final String TARGET_REQUEST = "CANCELLATION_REQUEST";
  public static final String TARGET_ASSIGNMENT = "ROOM_ASSIGNMENT";

  /** The target of a refused allocation: no assignment exists. */
  public static final String TARGET_ROOM = "ROOM";

  /**
   * The target of a move: its arriving side's residency event, which leads to both rooms, so that
   * staff of either building can review it (AC-S2-F14-009-06).
   */
  public static final String TARGET_EVENT = "RESIDENCY_EVENT";

  /** The target of everything about a clearance, its review items included. */
  public static final String TARGET_CLEARANCE = "CLEARANCE";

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

  /** What an audit entry shows of an assignment: its state, its room and its effective times. */
  public static Map<String, Object> values(RoomAssignment assignment) {
    Map<String, Object> values = new LinkedHashMap<>();
    values.put("assignmentId", assignment.id().toString());
    values.put("roomId", assignment.roomId().toString());
    values.put("status", assignment.status().name());
    put(values, "expectedEndDate", assignment.expectedEndDate());
    put(values, "reservedUntil", assignment.reservation().until());
    put(values, "checkedInAt", assignment.checkedInAt());
    put(values, "checkedOutAt", assignment.checkedOutAt());
    put(values, "endReason", assignment.endReason());
    put(values, "cancelledAt", assignment.cancelledAt());
    put(values, "cancellationKind", assignment.cancellationKind());
    put(values, "stayId", assignment.stayId());
    return values;
  }

  private static void put(Map<String, Object> values, String key, Object value) {
    if (value != null) {
      values.put(key, value.toString());
    }
  }

  /** A staff change of one assignment, effective at {@code at}. */
  // TRACE: US-S2-F14-009 AC-S2-F14-009-03
  public static AuditEntry assignmentChanged(
      UUID staff,
      String event,
      UUID assignmentId,
      Map<String, Object> oldValues,
      Map<String, Object> newValues,
      String reason,
      Instant at) {
    return byStaff(staff, event, TARGET_ASSIGNMENT, assignmentId, oldValues, newValues, reason, at);
  }

  /** A transfer or continuation: the ended side is the old value, the arriving side the new. */
  // TRACE: US-S2-F14-009 AC-S2-F14-009-03
  public static AuditEntry moved(
      UUID staff,
      String event,
      UUID eventId,
      RoomAssignment ended,
      RoomAssignment arrived,
      String reason) {
    return byStaff(
        staff,
        event,
        TARGET_EVENT,
        eventId,
        values(ended),
        values(arrived),
        reason,
        arrived.checkedInAt());
  }

  /** A CORRECTED or REVERSED event, with the values it keeps from before and after. */
  // TRACE: US-S2-F14-007 AC-S2-F14-007-01 US-S2-F14-009 AC-S2-F14-009-03
  public static AuditEntry eventAmended(UUID staff, String name, ResidencyEvent event) {
    Map<String, Object> values = new LinkedHashMap<>(event.newValues());
    values.put("assignmentId", event.assignmentId().toString());
    values.put("targetEventId", event.targetEventId().toString());
    return byStaff(
        staff,
        name,
        TARGET_EVENT,
        event.id(),
        new LinkedHashMap<>(event.oldValues()),
        values,
        event.reason(),
        event.effectiveAt());
  }

  /** A decided request; an approval also shows what became of the assignment. */
  // TRACE: US-S2-F14-004 AC-S2-F14-004-04
  public static AuditEntry decided(
      UUID staff, CancellationRequest request, RoomAssignment assignment) {
    Map<String, Object> values = values(assignment);
    values.put("status", request.status().name());
    values.put("assignmentStatus", assignment.status().name());
    return byStaff(
        staff,
        request.status() == CancellationRequestStatus.APPROVED
            ? CANCELLATION_REQUEST_APPROVED
            : CANCELLATION_REQUEST_REJECTED,
        TARGET_REQUEST,
        request.id(),
        Map.of("status", CancellationRequestStatus.PENDING.name()),
        values,
        request.decisionReason(),
        request.decidedAt());
  }

  /** A clearance the system finalized. */
  // TRACE: US-S2-F14-006 AC-S2-F14-006-03 US-S2-F14-009 AC-S2-F14-009-03
  public static AuditEntry clearanceFinalized(Clearance clearance) {
    Map<String, Object> values = new LinkedHashMap<>();
    values.put("status", clearance.status().name());
    values.put("stayId", clearance.stayId().toString());
    values.put("financeReferenceAt", clearance.evaluation().referenceAt().toString());
    return bySystem(
        CLEARANCE_FINALIZED,
        clearance.id(),
        Map.of("status", Clearance.Status.PENDING.name()),
        values,
        clearance.finalizedAt());
  }

  /** A review item the system raised after a finance change. */
  // TRACE: US-S2-F14-006 AC-S2-F14-006-07 US-S2-F14-009 AC-S2-F14-009-03
  public static AuditEntry reviewItemRaised(ClearanceReviewItem item) {
    return bySystem(
        CLEARANCE_REVIEW_ITEM_RAISED,
        item.clearanceId(),
        null,
        Map.of(
            "reviewItemId",
            item.id().toString(),
            "blockingCategories",
            item.blocks().stream().map(Enum::name).toList()),
        item.raisedAt());
  }

  /** A review item staff marked as reviewed. */
  // TRACE: US-S2-F14-006 AC-S2-F14-006-08 US-S2-F14-009 AC-S2-F14-009-03
  public static AuditEntry reviewItemResolved(UUID staff, ClearanceReviewItem item) {
    return byStaff(
        staff,
        CLEARANCE_REVIEW_ITEM_RESOLVED,
        TARGET_CLEARANCE,
        item.clearanceId(),
        null,
        Map.of("reviewItemId", item.id().toString()),
        item.note(),
        item.resolvedAt());
  }

  private static AuditEntry bySystem(
      String event,
      UUID clearanceId,
      Map<String, Object> oldValues,
      Map<String, Object> newValues,
      Instant at) {
    return AuditEntry.withoutAccount(
            ActorType.SYSTEM, event, TARGET_CLEARANCE, clearanceId.toString(), oldValues, newValues)
        .withContext(new AuditContext(DOMAIN, null, at, null));
  }

  /** The REJECTED entry of a refused staff command, with what it asked for. */
  // TRACE: US-S2-F14-009 AC-S2-F14-009-03
  public static AuditedOperations.Rejection refused(
      UUID staff,
      String event,
      String targetType,
      UUID targetId,
      Map<String, Object> attempt,
      String code,
      Instant refusedAt) {
    return new AuditedOperations.Rejection(
        byStaff(staff, event, targetType, targetId, null, attempt, null, refusedAt), code);
  }

  private static AuditEntry byStaff(
      UUID staff,
      String event,
      String targetType,
      UUID targetId,
      Map<String, Object> oldValues,
      Map<String, Object> newValues,
      String reason,
      Instant at) {
    return new AuditEntry(
        ActorType.USER,
        staff,
        event,
        targetType,
        targetId.toString(),
        oldValues,
        newValues,
        reason,
        staffContext(at));
  }

  private static AuditContext staffContext(Instant effectiveAt) {
    return new AuditContext(DOMAIN, ROLE_STAFF, effectiveAt, null);
  }
}
