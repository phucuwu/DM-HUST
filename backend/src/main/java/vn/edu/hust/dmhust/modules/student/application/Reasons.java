package vn.edu.hust.dmhust.modules.student.application;

/**
 * The reason an administrator gives for a correction or a deactivation (AC-S1-F02-010-07):
 * required, at most 500 characters, stored trimmed.
 */
final class Reasons {

  static final int MAX = 500;

  private Reasons() {}

  /** {@code reason} trimmed; VALIDATION_FAILED on {@code reason} when missing or too long. */
  static String required(String reason) {
    String trimmed = reason == null ? null : reason.strip();
    if (trimmed == null || trimmed.isEmpty()) {
      throw ProfileErrors.invalid("reason", "REQUIRED", "Is required.");
    }
    if (trimmed.codePointCount(0, trimmed.length()) > MAX) {
      throw ProfileErrors.invalid(
          "reason", "TOO_LONG", "Must have at most " + MAX + " characters.");
    }
    return trimmed;
  }
}
