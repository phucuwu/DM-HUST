package vn.edu.hust.dmhust.modules.student.application.error;

/**
 * A 403 with the student module's own code, such as {@code PROFILE_NOT_APPROVED}
 * (contracts/student-api.yaml). The message is shown to the client.
 */
public class StudentForbiddenException extends RuntimeException {

  private final String code;

  public StudentForbiddenException(String code, String message) {
    super(message);
    this.code = code;
  }

  public String code() {
    return code;
  }
}
