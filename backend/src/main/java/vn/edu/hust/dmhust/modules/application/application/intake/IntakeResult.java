package vn.edu.hust.dmhust.modules.application.application.intake;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.application.application.port.read.IntakeRow;
import vn.edu.hust.dmhust.modules.application.domain.Intake;
import vn.edu.hust.dmhust.modules.application.domain.IntakeDraft;

public record IntakeResult(
    UUID id,
    String name,
    Instant opensAt,
    Instant closesAt,
    LocalDate stayStart,
    LocalDate stayEnd,
    Instant reviewDeadline,
    Instant allocationClosesAt,
    String eligibilityText,
    Map<String, List<String>> documentRules,
    String rankingPolicy,
    IntakeStatus status,
    Instant publishedAt,
    Instant cancelledAt,
    long version) {

  public IntakeResult {
    documentRules = documentRules == null ? null : Map.copyOf(IntakeDraft.rules(documentRules));
  }

  public static IntakeResult from(IntakeRow row) {
    return new IntakeResult(
        row.id(),
        row.name(),
        row.opensAt(),
        row.closesAt(),
        row.stayStart(),
        row.stayEnd(),
        row.reviewDeadline(),
        row.allocationClosesAt(),
        row.eligibilityText(),
        row.documentRules(),
        row.rankingPolicy(),
        IntakeStatus.of(row.publishedAt(), row.cancelledAt()),
        row.publishedAt(),
        row.cancelledAt(),
        row.version());
  }

  static IntakeResult of(Intake intake, long version) {
    IntakeDraft d = intake.draft();
    return new IntakeResult(
        intake.id(),
        d.name(),
        d.opensAt(),
        d.closesAt(),
        d.stayStart(),
        d.stayEnd(),
        d.reviewDeadline(),
        d.allocationClosesAt(),
        d.eligibilityText(),
        d.documentRules(),
        intake.rankingPolicy(),
        IntakeStatus.of(intake.publishedAt(), intake.cancelledAt()),
        intake.publishedAt(),
        intake.cancelledAt(),
        version);
  }
}
