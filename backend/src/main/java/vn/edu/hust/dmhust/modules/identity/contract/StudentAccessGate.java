package vn.edu.hust.dmhust.modules.identity.contract;

import java.util.Optional;
import java.util.UUID;

/**
 * Service-provider interface implemented by the student module (research B6). Identity asks it for
 * the profile state of a Student account so that it can enforce the pre-approval allowlist without
 * depending on the student module.
 */
// TRACE: US-S1-F02-013 AC-S1-F02-013-01
public interface StudentAccessGate {

  /** The review state of the student profile of {@code accountId}. */
  ProfileGateState stateFor(UUID accountId);

  /** The full name in the student profile of {@code accountId}; empty without a profile. */
  default Optional<String> fullNameOf(UUID accountId) {
    return Optional.empty();
  }

  /** Profile states as the gate sees them; no profile row means {@link #NOT_SUBMITTED}. */
  enum ProfileGateState {
    NOT_SUBMITTED,
    PENDING,
    APPROVED,
    REJECTED
  }
}
