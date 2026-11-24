package vn.edu.hust.dmhust.modules.identity.contract;

import java.util.Optional;

/** What other modules may ask identity about the current request (T030). */
// TRACE: US-S1-F02-005 AC-S1-F02-005-01
public interface IdentityQueries {

  /** The signed-in account, or empty for an anonymous request. */
  Optional<CurrentAccount> current();
}
