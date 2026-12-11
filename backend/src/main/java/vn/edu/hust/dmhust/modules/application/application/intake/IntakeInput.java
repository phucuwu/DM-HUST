package vn.edu.hust.dmhust.modules.application.application.intake;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import vn.edu.hust.dmhust.modules.application.domain.IntakeDraft;

/**
 * What staff send to create or replace an intake draft. The review deadline is either an instant or
 * a date, never both (001-05).
 */
public record IntakeInput(
    String name,
    Instant opensAt,
    Instant closesAt,
    LocalDate stayStart,
    LocalDate stayEnd,
    Instant reviewDeadline,
    LocalDate reviewDeadlineDate,
    Instant allocationClosesAt,
    String eligibilityText,
    Map<String, List<String>> documentRules) {
  public IntakeInput {
    documentRules = documentRules == null ? null : Map.copyOf(IntakeDraft.rules(documentRules));
  }
}
