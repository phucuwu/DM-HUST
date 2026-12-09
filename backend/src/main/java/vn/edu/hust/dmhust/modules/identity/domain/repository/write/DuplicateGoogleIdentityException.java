package vn.edu.hust.dmhust.modules.identity.domain.repository.write;

/** The account, or the Google identity, already has a link (AC-S2-F12-006-02). */
public class DuplicateGoogleIdentityException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  public DuplicateGoogleIdentityException(Throwable cause) {
    super("Google identity already linked", cause);
  }
}
