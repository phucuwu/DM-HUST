package vn.edu.hust.dmhust.modules.application.api.response;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import vn.edu.hust.dmhust.modules.application.application.intake.IntakeResult;
import vn.edu.hust.dmhust.modules.application.domain.IntakeDraft;

/**
 * A published intake as students see it (001-04). The "applying does not guarantee accommodation"
 * notice is frontend text (spec, frontend handoff).
 */
@Schema(name = "PublishedIntake", description = "A published intake, as students see it.")
public record PublishedIntakeResponse(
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
    String rankingPolicy) {

  public PublishedIntakeResponse {
    documentRules = documentRules == null ? null : Map.copyOf(IntakeDraft.rules(documentRules));
  }

  public static PublishedIntakeResponse from(IntakeResult r) {
    return new PublishedIntakeResponse(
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
        r.rankingPolicy());
  }
}
