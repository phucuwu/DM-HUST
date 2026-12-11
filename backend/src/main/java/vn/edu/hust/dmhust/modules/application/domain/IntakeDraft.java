package vn.edu.hust.dmhust.modules.application.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ValidationError;

/**
 * The fields staff set on an intake before publishing it (data-model.md {@code intake}). Any field
 * but the name may be missing while the intake is a draft; publishing requires them (001-01).
 * Fields that are present must already be in order, so a draft never breaks the table checks.
 *
 * @param reviewDeadline null until set; publishing fills the default (001-05)
 * @param documentRules qualifying documents per {@link PriorityCategory} name
 */
public record IntakeDraft(
    String name,
    Instant opensAt,
    Instant closesAt,
    LocalDate stayStart,
    LocalDate stayEnd,
    Instant reviewDeadline,
    Instant allocationClosesAt,
    String eligibilityText,
    Map<String, List<String>> documentRules) {

  public static final int NAME_MAX = 200;
  public static final int ELIGIBILITY_MAX = 2000;
  public static final int DOCUMENTS_MAX = 20;
  public static final int DOCUMENT_MAX = 200;

  public IntakeDraft {
    name = name == null ? null : name.strip();
    eligibilityText = eligibilityText == null || eligibilityText.isBlank() ? null : eligibilityText;
    documentRules = Map.copyOf(rules(documentRules));
  }

  /** The same draft with another review deadline. */
  public IntakeDraft withReviewDeadline(Instant deadline) {
    return new IntakeDraft(
        name,
        opensAt,
        closesAt,
        stayStart,
        stayEnd,
        deadline,
        allocationClosesAt,
        eligibilityText,
        documentRules);
  }

  /**
   * Refuses, with 400 {@code VALIDATION_FAILED}, a blank name, over-long text, an unknown category,
   * and any two present fields out of order: opening < closing < review deadline < allocation
   * closing, stay start not after stay end (001-01, 001-05).
   */
  // TRACE: US-S2-F13-001 AC-S2-F13-001-01 AC-S2-F13-001-05
  public void requireConsistent() {
    List<ValidationError> errors = new ArrayList<>();
    if (name == null || name.isEmpty()) {
      errors.add(new ValidationError("name", "REQUIRED", "Is required."));
    } else if (name.length() > NAME_MAX) {
      errors.add(new ValidationError("name", "INVALID", "Is longer than " + NAME_MAX + "."));
    }
    if (eligibilityText != null && eligibilityText.length() > ELIGIBILITY_MAX) {
      errors.add(
          new ValidationError(
              "eligibilityText", "INVALID", "Is longer than " + ELIGIBILITY_MAX + "."));
    }
    if (opensAt != null && closesAt != null && !opensAt.isBefore(closesAt)) {
      errors.add(new ValidationError("closesAt", "INVALID", "Is not after opensAt."));
    }
    if (stayStart != null && stayEnd != null && stayStart.isAfter(stayEnd)) {
      errors.add(new ValidationError("stayEnd", "INVALID", "Is before stayStart."));
    }
    if (closesAt != null && reviewDeadline != null && !closesAt.isBefore(reviewDeadline)) {
      errors.add(new ValidationError("reviewDeadline", "INVALID", "Is not after closesAt."));
    }
    Instant before = reviewDeadline != null ? reviewDeadline : closesAt;
    if (before != null && allocationClosesAt != null && !before.isBefore(allocationClosesAt)) {
      errors.add(
          new ValidationError(
              "allocationClosesAt",
              "INVALID",
              reviewDeadline != null ? "Is not after reviewDeadline." : "Is not after closesAt."));
    }
    documentRules.forEach((category, documents) -> {
      if (!isCategory(category)) {
        errors.add(new ValidationError("documentRules", "INVALID", "Unknown category."));
      } else if (documents.size() > DOCUMENTS_MAX) {
        errors.add(
            new ValidationError(
                "documentRules." + category,
                "INVALID",
                "Has more than " + DOCUMENTS_MAX + " entries."));
      } else if (documents.stream().anyMatch(d -> d == null || d.isBlank())) {
        errors.add(
            new ValidationError("documentRules." + category, "INVALID", "Has a blank entry."));
      } else if (documents.stream().anyMatch(d -> d.length() > DOCUMENT_MAX)) {
        errors.add(
            new ValidationError(
                "documentRules." + category,
                "INVALID",
                "Has an entry longer than " + DOCUMENT_MAX + "."));
      }
    });
    if (!errors.isEmpty()) {
      throw DomainException.validation(errors);
    }
  }

  /** The names of the fields publishing still needs, in a fixed order (001-01). */
  public List<String> missingForPublication() {
    List<String> missing = new ArrayList<>();
    if (opensAt == null) {
      missing.add("opensAt");
    }
    if (closesAt == null) {
      missing.add("closesAt");
    }
    if (stayStart == null) {
      missing.add("stayStart");
    }
    if (stayEnd == null) {
      missing.add("stayEnd");
    }
    if (allocationClosesAt == null) {
      missing.add("allocationClosesAt");
    }
    for (PriorityCategory category : PriorityCategory.values()) {
      List<String> documents = documentRules.get(category.name());
      if (documents == null || documents.isEmpty()) {
        missing.add("documentRules." + category.name());
      }
    }
    return missing;
  }

  private static boolean isCategory(String name) {
    for (PriorityCategory category : PriorityCategory.values()) {
      if (category.name().equals(name)) {
        return true;
      }
    }
    return false;
  }

  /** A copy of {@code rules} with unmodifiable document lists and no null list. */
  public static Map<String, List<String>> rules(Map<String, List<String>> rules) {
    Map<String, List<String>> copy = new LinkedHashMap<>();
    if (rules != null) {
      rules.forEach((category, documents) ->
          copy.put(
              category,
              documents == null
                  ? List.of()
                  : Collections.unmodifiableList(new ArrayList<>(documents))));
    }
    return Collections.unmodifiableMap(copy);
  }
}
