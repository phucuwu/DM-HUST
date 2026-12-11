package vn.edu.hust.dmhust.modules.application.application.intake;

/**
 * The intake after a command, and whether the command changed it. An unchanged outcome is a no-op:
 * 200 with the message "No change" and no audit row, as in the housing module.
 */
public record IntakeOutcome(IntakeResult value, boolean changed) {

  public static final String NO_CHANGE = "No change";

  public String message() {
    return changed ? null : NO_CHANGE;
  }
}
