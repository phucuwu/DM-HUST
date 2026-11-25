package vn.edu.hust.dmhust.modules.identity.contract;

import java.util.UUID;

/**
 * Account data a System Administrator may correct (S1-F03; S1-F02 T099). The caller checks the
 * permission, runs this inside its own transaction and audits the change with the rest of its
 * correction.
 */
public interface AccountAdministration {

  /**
   * Replaces the sign-in email of {@code target} (AUTH4 BR-AUTH-206 recovery, email step). Locks
   * the account row {@code FOR UPDATE} first (ERD v1 lock order). The email is trimmed; the
   * password and sessions are kept (approved D-1c). A change of letter case alone is allowed.
   *
   * <p>Requires an active outer transaction ({@code Propagation.MANDATORY}).
   *
   * @return the previous email; equal to the new one when nothing changed
   * @throws vn.edu.hust.dmhust.platform.error.DomainException {@code CONFLICT} with code {@code
   *     EMAIL_ALREADY_USED} (409) when another account, Active or Inactive, uses the email in any
   *     letter case, or {@code VALIDATION_FAILED} (400) for a malformed email; the caller's
   *     transaction must then roll back
   * @throws vn.edu.hust.dmhust.platform.error.DomainException {@code NOT_FOUND} (404) for an
   *     unknown account
   * @throws org.springframework.transaction.IllegalTransactionStateException without an active
   *     outer transaction
   */
  String correctEmail(UUID actor, UUID target, String email);
}
