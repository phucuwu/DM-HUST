package vn.edu.hust.dmhust.modules.notification.application.preference;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.notification.application.notice.StudentCaller;
import vn.edu.hust.dmhust.modules.notification.application.port.read.PreferenceReadRepository;

/** Reads the signed-in student's own business-email preference (US-S2-F17-003). */
@Service
public class ReadPreferenceHandler {

  private final PreferenceReadRepository preferences;
  private final StudentCaller caller;

  public ReadPreferenceHandler(PreferenceReadRepository preferences, StudentCaller caller) {
    this.preferences = preferences;
    this.caller = caller;
  }

  /**
   * Whether the caller gets business emails; true when they never chose (the BSP default).
   *
   * @throws vn.edu.hust.dmhust.platform.error.DomainException 401 when nobody is signed in, 403 for
   *     a staff caller
   */
  // TRACE: US-S2-F17-003 AC-S2-F17-003-01 AC-S2-F17-003-03
  @Transactional(readOnly = true)
  public boolean businessEmails() {
    return preferences.emailsEnabled(caller.require()).orElse(true);
  }
}
