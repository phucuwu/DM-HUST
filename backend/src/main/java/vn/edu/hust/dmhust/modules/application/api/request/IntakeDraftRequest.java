package vn.edu.hust.dmhust.modules.application.api.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import vn.edu.hust.dmhust.modules.application.application.intake.IntakeInput;
import vn.edu.hust.dmhust.modules.application.domain.IntakeDraft;

/**
 * IntakeDraft (contracts/http-api.md): every field of an unpublished intake. Only the name is
 * required while it is a draft. Give the review deadline as {@code reviewDeadline} (an instant) or
 * {@code reviewDeadlineDate} (a date, ending at 00:00 of the next day, Vietnam time), not both.
 */
@Schema(name = "IntakeDraftRequest")
public record IntakeDraftRequest(
    @NotBlank @Size(max = 200) String name,
    Instant opensAt,
    Instant closesAt,
    LocalDate stayStart,
    LocalDate stayEnd,
    Instant reviewDeadline,
    LocalDate reviewDeadlineDate,
    Instant allocationClosesAt,
    @Size(max = 2000) String eligibilityText,
    Map<String, List<String>> documentRules) {

  public IntakeDraftRequest {
    documentRules = documentRules == null ? null : Map.copyOf(IntakeDraft.rules(documentRules));
  }

  public IntakeInput input() {
    return new IntakeInput(
        name,
        opensAt,
        closesAt,
        stayStart,
        stayEnd,
        reviewDeadline,
        reviewDeadlineDate,
        allocationClosesAt,
        eligibilityText,
        documentRules);
  }
}
