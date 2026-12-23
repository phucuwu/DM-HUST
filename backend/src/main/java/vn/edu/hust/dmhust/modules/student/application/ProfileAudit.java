package vn.edu.hust.dmhust.modules.student.application;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.student.domain.ProfileInput;
import vn.edu.hust.dmhust.modules.student.domain.ProfileStatus;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;

/**
 * The audit rows of a student profile, in the shape of specs/003-student-accounts/data-model.md
 * "Audit event shapes" (S1-F02 T097): target {@code STUDENT_PROFILE} with the account id,
 * field-level {@code old_values} and {@code new_values}, and {@code actorRole} (the role that
 * allowed the action) in {@code new_values}. The own-history page (US-S1-F03-009) reads them back;
 * it shows the role, never the actor's identity.
 */
// TRACE: US-S1-F03-009 AC-S1-F03-009-01 AC-S1-F03-009-02
@Component
public class ProfileAudit {

  public static final String TARGET = "STUDENT_PROFILE";
  public static final String ACTOR_ROLE = "actorRole";

  public static final String SUBMITTED = "PROFILE_SUBMITTED";
  public static final String APPROVED = "PROFILE_APPROVED";
  public static final String REJECTED = "PROFILE_REJECTED";
  public static final String PHONE_UPDATED = "PROFILE_PHONE_UPDATED";
  public static final String CORRECTED = "PROFILE_CORRECTED";
  public static final String CORRECTION_REQUESTED = "CORRECTION_REQUESTED";
  public static final String CORRECTION_REQUEST_APPROVED = "CORRECTION_REQUEST_APPROVED";
  public static final String CORRECTION_REQUEST_REJECTED = "CORRECTION_REQUEST_REJECTED";

  /**
   * Roles as the history shows them. Housing Manager reviewed profiles in Sprint 1; Accommodation
   * Staff review them since S2-F12 slice S8 (AC-S2-F12-009-01), and older entries keep their role.
   */
  public enum ActorRole {
    STUDENT,
    HOUSING_MANAGER,
    ACCOMMODATION_STAFF,
    SYSTEM_ADMINISTRATOR
  }

  /** The role that reviews profiles now (DEC BQ-29b, moved by S2-F12 slice S8). */
  // TRACE: US-S2-F12-009 AC-S2-F12-009-01
  public static final ActorRole REVIEWER = ActorRole.ACCOMMODATION_STAFF;

  private final AuditRecorder recorder;

  public ProfileAudit(AuditRecorder recorder) {
    this.recorder = recorder;
  }

  /** A submission or resubmission: the fields that differ from before, and the state. */
  public void submitted(
      UUID student, ProfileInput before, ProfileStatus statusBefore, ProfileInput after) {
    Map<String, Object> old = new LinkedHashMap<>();
    Map<String, Object> now = new LinkedHashMap<>();
    differences(fields(before), fields(after), old, now);
    if (statusBefore != null) {
      old.put("profileStatus", statusBefore.name());
    }
    now.put("profileStatus", ProfileStatus.PENDING.name());
    record(student, SUBMITTED, student, before == null ? null : old, now, ActorRole.STUDENT);
  }

  public void phoneUpdated(UUID student, String before, String after) {
    Map<String, Object> old = new LinkedHashMap<>();
    old.put("phone", before);
    Map<String, Object> now = new LinkedHashMap<>();
    now.put("phone", after);
    record(student, PHONE_UPDATED, student, old, now, ActorRole.STUDENT);
  }

  // TRACE: US-S2-F12-012 AC-S2-F12-012-02
  public void reviewed(UUID reviewer, UUID student, ProfileStatus decision, String reason) {
    Map<String, Object> now = new LinkedHashMap<>();
    now.put("profileStatus", decision.name());
    if (reason != null) {
      now.put("rejectionReason", reason);
    }
    Map<String, Object> values = new LinkedHashMap<>(now);
    values.put(ACTOR_ROLE, REVIEWER.name());
    AuditEntry entry =
        AuditEntry.byUser(
            reviewer,
            decision == ProfileStatus.APPROVED ? APPROVED : REJECTED,
            TARGET,
            student.toString(),
            Map.of("profileStatus", ProfileStatus.PENDING.name()),
            values);
    // C-11: a rejection's reason also goes to the audit reason column; the history keeps reading
    // it from the values.
    recorder.record(reason == null ? entry : entry.withReason(reason));
  }

  /**
   * An administrator correction: only the fields that changed. Returns false, writing nothing, when
   * nothing changed.
   */
  public boolean corrected(
      UUID admin,
      UUID student,
      Map<String, Object> before,
      Map<String, Object> after,
      UUID request) {
    Map<String, Object> old = new LinkedHashMap<>();
    Map<String, Object> now = new LinkedHashMap<>();
    differences(before, after, old, now);
    if (now.isEmpty()) {
      return false;
    }
    if (request != null) {
      now.put("requestId", request.toString());
    }
    record(admin, CORRECTED, student, old, now, ActorRole.SYSTEM_ADMINISTRATOR);
    return true;
  }

  public void correctionRequested(
      UUID student,
      UUID request,
      Map<String, Object> current,
      Map<String, Object> proposed,
      String reason) {
    Map<String, Object> old = new LinkedHashMap<>();
    proposed.keySet().forEach(field -> old.put(field, current.get(field)));
    Map<String, Object> now = new LinkedHashMap<>(proposed);
    now.put("reason", reason);
    now.put("requestId", request.toString());
    record(student, CORRECTION_REQUESTED, student, old, now, ActorRole.STUDENT);
  }

  /** {@code decisionReason} is null for an approval and required for a rejection. */
  public void correctionRequestDecided(
      UUID admin, UUID student, UUID request, String decisionReason) {
    Map<String, Object> now = new LinkedHashMap<>();
    now.put("requestId", request.toString());
    now.put("status", decisionReason == null ? "APPROVED" : "REJECTED");
    if (decisionReason != null) {
      now.put("decisionReason", decisionReason);
    }
    record(
        admin,
        decisionReason == null ? CORRECTION_REQUEST_APPROVED : CORRECTION_REQUEST_REJECTED,
        student,
        Map.of("status", "OPEN"),
        now,
        ActorRole.SYSTEM_ADMINISTRATOR);
  }

  /** The profile fields of {@code input} by their API names; empty for none. */
  public static Map<String, Object> fields(ProfileInput input) {
    Map<String, Object> values = new LinkedHashMap<>();
    if (input == null) {
      return values;
    }
    values.put("studentId", input.studentId());
    values.put("fullName", input.fullName());
    values.put("phone", input.phone());
    values.put("faculty", input.faculty());
    values.put("academicProgram", input.academicProgram());
    values.put("enrollmentStatus", input.enrollmentStatus());
    values.put("gender", input.gender());
    return values;
  }

  private static void differences(
      Map<String, Object> before,
      Map<String, Object> after,
      Map<String, Object> old,
      Map<String, Object> now) {
    after.forEach((field, value) -> {
      Object previous = before.get(field);
      if (!Objects.equals(previous, value)) {
        old.put(field, previous);
        now.put(field, value);
      }
    });
  }

  private void record(
      UUID actor,
      String event,
      UUID student,
      Map<String, Object> old,
      Map<String, Object> now,
      ActorRole role) {
    Map<String, Object> values = new LinkedHashMap<>(now);
    values.put(ACTOR_ROLE, role.name());
    recorder.record(AuditEntry.byUser(actor, event, TARGET, student.toString(), old, values));
  }
}
