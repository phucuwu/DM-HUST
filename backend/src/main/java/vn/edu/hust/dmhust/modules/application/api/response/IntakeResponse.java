package vn.edu.hust.dmhust.modules.application.api.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.application.application.intake.IntakeResult;
import vn.edu.hust.dmhust.modules.application.application.intake.IntakeStatus;
import vn.edu.hust.dmhust.modules.application.domain.IntakeDraft;

@Schema(name = "Intake", description = "An application window, as staff see it.")
public record IntakeResponse(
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

  public IntakeResponse {
    documentRules = documentRules == null ? null : Map.copyOf(IntakeDraft.rules(documentRules));
  }

  public static IntakeResponse from(IntakeResult r) {
    return new IntakeResponse(
        r.id(),
        r.name(),
        r.opensAt(),
        r.closesAt(),
        r.stayStart(),
        r.stayEnd(),
        r.reviewDeadline(),
        r.allocationClosesAt(),
        r.eligibilityText(),
        r.documentRules(),
        r.rankingPolicy(),
        r.status(),
        r.publishedAt(),
        r.cancelledAt(),
        r.version());
  }
}
