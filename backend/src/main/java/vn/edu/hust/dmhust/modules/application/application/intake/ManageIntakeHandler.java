package vn.edu.hust.dmhust.modules.application.application.intake;

import java.time.Clock;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.application.application.ApplicationActor;
import vn.edu.hust.dmhust.modules.application.application.ApplicationAudit;
import vn.edu.hust.dmhust.modules.application.domain.ApplicationError;
import vn.edu.hust.dmhust.modules.application.domain.Intake;
import vn.edu.hust.dmhust.modules.application.domain.IntakeDraft;
import vn.edu.hust.dmhust.modules.application.domain.Versioned;
import vn.edu.hust.dmhust.modules.application.domain.repository.write.IntakeWriteRepository;
import vn.edu.hust.dmhust.modules.identity.contract.Operation;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ValidationError;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/**
 * Intake commands for Accommodation Staff (US-S2-F13-001). Edit, publish and cancel lock the intake
 * {@code FOR UPDATE} and check the version after the lock (plan.md, transactions and locks).
 * Publishing also takes the publication lock, so two overlapping intakes are never both published
 * (001-06). Every change is audited in the same transaction (009-03); a refused command rolls back
 * and leaves nothing.
 */
@Service
public class ManageIntakeHandler {

  private final ApplicationActor actor;
  private final IntakeWriteRepository intakes;
  private final AuditRecorder audit;
  private final TransactionTemplate transaction;
  private final Clock clock;
  private final BusinessCalendar calendar;

  public ManageIntakeHandler(
      ApplicationActor actor,
      IntakeWriteRepository intakes,
      AuditRecorder audit,
      PlatformTransactionManager transactions,
      Clock clock,
      BusinessCalendar calendar) {
    this.actor = actor;
    this.intakes = intakes;
    this.audit = audit;
    this.transaction = new TransactionTemplate(transactions);
    this.clock = clock;
    this.calendar = calendar;
  }

  // TRACE: US-S2-F13-001 AC-S2-F13-001-01 AC-S2-F13-001-05
  // TRACE: US-S2-F13-009 AC-S2-F13-009-03
  public IntakeResult create(IntakeInput input) {
    UUID by = actor.require(Operation.ACCOMMODATION_INTAKE_MANAGE);
    IntakeDraft draft = draft(input);
    return transaction.execute(status -> {
      Intake intake = Intake.create(UUID.randomUUID(), draft);
      long version = intakes.create(intake, by, clock.instant());
      audit.record(
          ApplicationAudit.byStaff(
              by,
              "INTAKE_CREATED",
              ApplicationAudit.TARGET_INTAKE,
              intake.id(),
              null,
              values(intake)));
      return IntakeResult.of(intake, version);
    });
  }

  // TRACE: US-S2-F13-001 AC-S2-F13-001-01 AC-S2-F13-001-02 AC-S2-F13-001-05
  // TRACE: US-S2-F13-009 AC-S2-F13-009-03
  public IntakeOutcome edit(UUID id, Long version, IntakeInput input) {
    UUID by = actor.require(Operation.ACCOMMODATION_INTAKE_MANAGE);
    IntakeDraft draft = draft(input);
    return transaction.execute(status -> {
      Versioned<Intake> stored = locked(id, version);
      Intake intake = stored.value();
      Map<String, Object> before = values(intake);
      if (!intake.edit(draft)) {
        return new IntakeOutcome(IntakeResult.of(intake, stored.version()), false);
      }
      long updated = intakes.update(intake);
      Map<String, Object> after = values(intake);
      Map<String, Object> oldValues = new LinkedHashMap<>();
      Map<String, Object> newValues = new LinkedHashMap<>();
      after.forEach((field, value) -> {
        if (!Objects.equals(before.get(field), value)) {
          oldValues.put(field, before.get(field));
          newValues.put(field, value);
        }
      });
      audit.record(
          ApplicationAudit.byStaff(
              by, "INTAKE_UPDATED", ApplicationAudit.TARGET_INTAKE, id, oldValues, newValues));
      return new IntakeOutcome(IntakeResult.of(intake, updated), true);
    });
  }

  // TRACE: US-S2-F13-001 AC-S2-F13-001-01 AC-S2-F13-001-05 AC-S2-F13-001-06
  // TRACE: US-S2-F13-009 AC-S2-F13-009-03
  public IntakeResult publish(UUID id, Long version) {
    UUID by = actor.require(Operation.ACCOMMODATION_INTAKE_MANAGE);
    return transaction.execute(status -> {
      Intake intake = locked(id, version).value();
      Map<String, Object> before = values(intake);
      intake.publish(clock.instant(), by, calendar.zone());
      intakes.lockPublications();
      if (intakes.publishedOverlaps(id, intake.draft().opensAt())) {
        throw ApplicationError.INTAKE_WINDOW_OVERLAP.exception();
      }
      long updated = intakes.update(intake);
      Map<String, Object> oldValues = new LinkedHashMap<>();
      oldValues.put("status", IntakeStatus.DRAFT.name());
      oldValues.put("reviewDeadline", before.get("reviewDeadline"));
      Map<String, Object> newValues = new LinkedHashMap<>();
      newValues.put("status", IntakeStatus.PUBLISHED.name());
      newValues.put("reviewDeadline", text(intake.draft().reviewDeadline()));
      newValues.put("publishedAt", text(intake.publishedAt()));
      audit.record(
          ApplicationAudit.byStaff(
              by, "INTAKE_PUBLISHED", ApplicationAudit.TARGET_INTAKE, id, oldValues, newValues));
      return IntakeResult.of(intake, updated);
    });
  }

  // TRACE: US-S2-F13-001 AC-S2-F13-001-07
  // TRACE: US-S2-F13-009 AC-S2-F13-009-03
  public IntakeOutcome cancel(UUID id, Long version) {
    UUID by = actor.require(Operation.ACCOMMODATION_INTAKE_MANAGE);
    return transaction.execute(status -> {
      Versioned<Intake> stored = locked(id, version);
      Intake intake = stored.value();
      if (!intake.cancel(clock.instant(), by)) {
        return new IntakeOutcome(IntakeResult.of(intake, stored.version()), false);
      }
      long updated = intakes.update(intake);
      audit.record(
          ApplicationAudit.byStaff(
              by,
              "INTAKE_CANCELLED",
              ApplicationAudit.TARGET_INTAKE,
              id,
              Map.of("status", IntakeStatus.PUBLISHED.name()),
              Map.of(
                  "status",
                  IntakeStatus.CANCELLED.name(),
                  "cancelledAt",
                  text(intake.cancelledAt()))));
      return new IntakeOutcome(IntakeResult.of(intake, updated), true);
    });
  }

  private Versioned<Intake> locked(UUID id, Long version) {
    Versioned<Intake> stored = intakes.findForUpdate(id).orElseThrow(ApplicationError::notFound);
    if (version == null || stored.version() != version) {
      throw ApplicationError.INTAKE_VERSION_CHANGED.exception();
    }
    return stored;
  }

  /** The draft of {@code input}; a date-only deadline ends at 00:00 of the next day (001-05). */
  // TRACE: US-S2-F13-001 AC-S2-F13-001-05
  private IntakeDraft draft(IntakeInput input) {
    if (input.reviewDeadline() != null && input.reviewDeadlineDate() != null) {
      throw DomainException.validation(
          List.of(
              new ValidationError(
                  "reviewDeadlineDate", "INVALID", "Give reviewDeadline or reviewDeadlineDate.")));
    }
    Instant deadline =
        input.reviewDeadlineDate() != null
            ? Intake.endOfDay(input.reviewDeadlineDate(), calendar.zone())
            : input.reviewDeadline();
    return new IntakeDraft(
        input.name(),
        input.opensAt(),
        input.closesAt(),
        input.stayStart(),
        input.stayEnd(),
        deadline,
        input.allocationClosesAt(),
        input.eligibilityText(),
        input.documentRules());
  }

  private static Map<String, Object> values(Intake intake) {
    IntakeDraft d = intake.draft();
    Map<String, Object> values = new LinkedHashMap<>();
    values.put("name", d.name());
    values.put("opensAt", text(d.opensAt()));
    values.put("closesAt", text(d.closesAt()));
    values.put("stayStart", text(d.stayStart()));
    values.put("stayEnd", text(d.stayEnd()));
    values.put("reviewDeadline", text(d.reviewDeadline()));
    values.put("allocationClosesAt", text(d.allocationClosesAt()));
    values.put("eligibilityText", d.eligibilityText());
    values.put("documentRules", d.documentRules());
    values.put("rankingPolicy", intake.rankingPolicy());
    values.put("status", IntakeStatus.of(intake.publishedAt(), intake.cancelledAt()).name());
    return values;
  }

  private static String text(Object value) {
    return value == null ? null : value.toString();
  }
}
