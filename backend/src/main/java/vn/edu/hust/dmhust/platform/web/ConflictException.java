package vn.edu.hust.dmhust.platform.web;

/**
 * A business conflict, answered with 409 and the module's own code, for example {@code
 * STUDENT_ID_TAKEN} (contracts/platform-http.md). The message is shown to the client, so it must
 * never contain SQL, a credential or another person's data.
 */
// TRACE: US-S1-F01-003 AC-S1-F01-003-03
public class ConflictException extends RuntimeException {

  private final String code;

  public ConflictException(String code, String message) {
    super(message);
    this.code = code;
  }

  public String code() {
    return code;
  }
}
