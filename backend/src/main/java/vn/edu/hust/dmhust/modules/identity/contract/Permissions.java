package vn.edu.hust.dmhust.modules.identity.contract;

/**
 * Operation-level checks for the signed-in account (US-S1-F02-005), for every module. Record-level
 * scope (for example, a student's own profile only) stays with the module that owns the record.
 */
public interface Permissions {

  /** Whether the signed-in account's roles, read on this request, allow {@code operation}. */
  boolean allows(Operation operation);

  /**
   * @throws org.springframework.security.access.AccessDeniedException (403 {@code FORBIDDEN})
   *     unless {@link #allows} is true; 401 when nobody is signed in
   */
  void require(Operation operation);
}
