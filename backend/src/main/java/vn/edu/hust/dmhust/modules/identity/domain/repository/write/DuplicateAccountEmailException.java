package vn.edu.hust.dmhust.modules.identity.domain.repository.write;

public final class DuplicateAccountEmailException extends RuntimeException {
  public DuplicateAccountEmailException(Throwable cause) {
    super(cause);
  }
}
