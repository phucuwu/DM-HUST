package vn.edu.hust.dmhust.modules.identity.application.account.command;

import java.time.Clock;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.identity.application.error.IdentityException;
import vn.edu.hust.dmhust.modules.identity.application.error.ValidationError;
import vn.edu.hust.dmhust.modules.identity.contract.AccountAdministration;
import vn.edu.hust.dmhust.modules.identity.domain.LoginEmail;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.AccountEmailRepository;

/**
 * A System Administrator's correction of a sign-in email (S1-F02 T099; S1-F03 AC-S1-F03-002-06,
 * 002-07, 002-11). It runs in the caller's transaction, which also holds the rest of the
 * correction, so a later failure there rolls the email back too. The unique index on {@code
 * lower(login_email)} decides between two concurrent corrections to the same email: the second
 * statement waits for the first transaction and then fails, which becomes {@code
 * EMAIL_ALREADY_USED}. Password and sessions are not touched (approved D-1c).
 */
// TRACE: US-S1-F03-002 AC-S1-F03-002-06 AC-S1-F03-002-07 AC-S1-F03-002-11 BR-AUTH-143 BR-AUTH-144
// TRACE: BR-AUTH-146
@Service
public class AccountEmailCorrectionHandler implements AccountAdministration {

  public static final String EMAIL_INDEX = "ux_user_account_login_email";

  private final AccountEmailRepository accounts;
  private final Clock clock;

  public AccountEmailCorrectionHandler(AccountEmailRepository accounts, Clock clock) {
    this.accounts = accounts;
    this.clock = clock;
  }

  // TRACE: US-S1-F03-002 AC-S1-F03-002-06 AC-S1-F03-002-07 AC-S1-F03-002-11 BR-AUTH-143 BR-AUTH-144
  // TRACE: BR-AUTH-146
  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public String correctEmail(UUID actor, UUID target, String email) {
    String trimmed = LoginEmail.trimmed(email);
    if (!LoginEmail.isWellFormed(trimmed)) {
      throw IdentityException.validation(
          List.of(new ValidationError("email", "INVALID_FORMAT", "Is not a valid email.")));
    }
    return accounts.correctEmail(actor, target, trimmed, clock.instant());
  }
}
