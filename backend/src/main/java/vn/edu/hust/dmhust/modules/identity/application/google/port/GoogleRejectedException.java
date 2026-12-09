package vn.edu.hust.dmhust.modules.identity.application.google.port;

/** Google refused the code, or its ID token failed a check (AC-S2-F12-006-03). */
public class GoogleRejectedException extends RuntimeException {

  private static final long serialVersionUID = 1L;

  public GoogleRejectedException(String message) {
    super(message);
  }

  public GoogleRejectedException(String message, Throwable cause) {
    super(message, cause);
  }
}
