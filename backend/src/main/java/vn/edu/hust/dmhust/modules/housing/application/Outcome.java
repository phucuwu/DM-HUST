package vn.edu.hust.dmhust.modules.housing.application;

/**
 * The record after an operation, and whether the operation changed it. An unchanged outcome is a
 * no-op: 200 with the message "No change" and no audit row (DA-11).
 */
public record Outcome<T>(T value, boolean changed) {

  public static final String NO_CHANGE = "No change";

  public static <T> Outcome<T> changed(T value) {
    return new Outcome<>(value, true);
  }

  public static <T> Outcome<T> unchanged(T value) {
    return new Outcome<>(value, false);
  }

  /** The response message: null for a change, {@value #NO_CHANGE} for a no-op. */
  public String message() {
    return changed ? null : NO_CHANGE;
  }
}
