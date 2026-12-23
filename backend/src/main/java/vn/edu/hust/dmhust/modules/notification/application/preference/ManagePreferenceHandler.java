package vn.edu.hust.dmhust.modules.notification.application.preference;

import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.notification.application.notice.StudentCaller;
import vn.edu.hust.dmhust.modules.notification.domain.repository.write.PreferenceWriteRepository;

/**
 * Changes the signed-in student's own business-email preference (US-S2-F17-003). There is no way to
 * name another account: the account is always the caller's (AC-S2-F17-003-03). The change applies
 * to notices created after it (proposal P-05): an existing delivery keeps its status.
 */
@Service
public class ManagePreferenceHandler {

  private final PreferenceWriteRepository preferences;
  private final StudentCaller caller;
  private final Clock clock;
  private final TransactionTemplate transaction;

  public ManagePreferenceHandler(
      PreferenceWriteRepository preferences,
      StudentCaller caller,
      Clock clock,
      PlatformTransactionManager transactions) {
    this.preferences = preferences;
    this.caller = caller;
    this.clock = clock;
    this.transaction = new TransactionTemplate(transactions);
  }

  /**
   * Stores the caller's choice; repeating the same value changes nothing visible.
   *
   * @return the stored value
   * @throws vn.edu.hust.dmhust.platform.error.DomainException 401 when nobody is signed in, 403 for
   *     a staff caller
   */
  // TRACE: US-S2-F17-003 AC-S2-F17-003-02 AC-S2-F17-003-03
  public boolean change(boolean businessEmails) {
    UUID me = caller.require();
    transaction.executeWithoutResult(
        status -> preferences.upsert(me, businessEmails, clock.instant()));
    return businessEmails;
  }
}
