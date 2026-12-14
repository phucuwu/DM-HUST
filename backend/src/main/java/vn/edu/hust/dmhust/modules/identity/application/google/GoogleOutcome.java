package vn.edu.hust.dmhust.modules.identity.application.google;

import vn.edu.hust.dmhust.modules.identity.application.session.SignedInResult;

/**
 * How a Google callback ended. On failure the account is unchanged and no session exists
 * (AC-S2-F12-006-03); {@code reason} is a fixed code safe to show, never Google's error text.
 */
public record GoogleOutcome(Result result, String reason, SignedInResult session) {

  /** The three endings. */
  public enum Result {
    LINKED,
    SIGNED_IN,
    FAILED
  }

  static GoogleOutcome linked() {
    return new GoogleOutcome(Result.LINKED, null, null);
  }

  static GoogleOutcome signedIn(SignedInResult session) {
    return new GoogleOutcome(Result.SIGNED_IN, null, session);
  }

  static GoogleOutcome failed(String reason) {
    return new GoogleOutcome(Result.FAILED, reason, null);
  }
}
