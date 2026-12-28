package vn.edu.hust.dmhust.modules.application.domain;

import java.util.List;
import java.util.Objects;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.platform.error.ValidationError;

/**
 * What a student submits and may edit: the stay, the advisory preferences and the declared priority
 * claims (data-model.md, {@code accommodation_application}).
 *
 * @param preferences advisory free text, at most 500 characters, or {@code null}
 */
public record ApplicationDetails(
    StayRange stay, String preferences, boolean claimsDisability, boolean claimsHardship) {

  public static final int PREFERENCES_MAX = 500;

  public ApplicationDetails {
    Objects.requireNonNull(stay, "stay");
    if (preferences != null && preferences.isBlank()) {
      preferences = null;
    }
    if (preferences != null && preferences.length() > PREFERENCES_MAX) {
      throw DomainException.validation(
          List.of(new ValidationError("preferences", "TOO_LONG", "At most 500 characters.")));
    }
  }

  /** Whether a profile file in {@code slot} supports a category claimed here. */
  public boolean claimSupportedBy(String slot) {
    return claimsDisability && PriorityCategory.DISABILITY.supportedBy(slot)
        || claimsHardship && PriorityCategory.FINANCIAL_HARDSHIP.supportedBy(slot);
  }
}
