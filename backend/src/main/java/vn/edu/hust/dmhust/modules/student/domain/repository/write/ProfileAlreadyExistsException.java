package vn.edu.hust.dmhust.modules.student.domain.repository.write;

/**
 * Thrown by {@link StudentProfileWriteRepository#insertPending} when a profile row already exists
 * for the account (for example, after a parallel first submission wins the insert race).
 */
public final class ProfileAlreadyExistsException extends RuntimeException {

  public ProfileAlreadyExistsException() {
    super("Student profile already exists.");
  }

  public ProfileAlreadyExistsException(Throwable cause) {
    super("Student profile already exists.", cause);
  }
}
