package vn.edu.hust.dmhust.modules.application.application.port.read;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** An intake as staff and students read it. */
public record IntakeRow(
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
    Instant publishedAt,
    Instant cancelledAt,
    long version) {

  public IntakeRow {
    documentRules = Map.copyOf(documentRules);
  }
}
