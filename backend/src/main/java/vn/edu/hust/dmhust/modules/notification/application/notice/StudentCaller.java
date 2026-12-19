package vn.edu.hust.dmhust.modules.notification.application.notice;

import java.util.UUID;
import org.springframework.stereotype.Component;
import vn.edu.hust.dmhust.modules.identity.contract.Classification;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.IdentityQueries;
import vn.edu.hust.dmhust.platform.error.DomainException;

/**
 * The signed-in Student whose own notices are read: the Student role plus ownership, with no
 * catalog operation ({@code 11-approval-record-s2-f17.md} L-1).
 */
@Component
public class StudentCaller {

  private final IdentityQueries identity;

  public StudentCaller(IdentityQueries identity) {
    this.identity = identity;
  }

  /**
   * @throws DomainException 401 when nobody is signed in; 403 {@code FORBIDDEN} for a staff caller
   */
  // TRACE: US-S2-F17-010 AC-S2-F17-010-01
  public UUID require() {
    CurrentAccount current =
        identity
            .current()
            .orElseThrow(
                () -> DomainException.unauthenticated("AUTH_REQUIRED", "Sign in to continue."));
    if (current.classification() != Classification.STUDENT) {
      throw DomainException.forbidden("FORBIDDEN", "Only a student reads own notices.");
    }
    return current.accountId();
  }
}
