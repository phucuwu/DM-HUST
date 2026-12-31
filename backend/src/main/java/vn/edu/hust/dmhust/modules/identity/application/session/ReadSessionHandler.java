package vn.edu.hust.dmhust.modules.identity.application.session;

import java.time.Clock;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.edu.hust.dmhust.modules.identity.application.port.read.SessionReadRepository;
import vn.edu.hust.dmhust.modules.identity.contract.Classification;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;

/**
 * Read-only session verification for background requests (research SD-04; BR-AUTH-17): checks
 * whether the session is live without extending its inactivity timer.
 */
// TRACE: US-S1-F02-003 AC-S1-F02-003-02 AC-S1-F02-003-11
@Service
@Transactional(readOnly = true)
public class ReadSessionHandler {

  private final SessionReadRepository readSessions;
  private final Clock clock;

  public ReadSessionHandler(SessionReadRepository readSessions, Clock clock) {
    this.readSessions = readSessions;
    this.clock = clock;
  }

  /**
   * @return the signed-in account, or empty when the session is unknown, revoked, idle for 30
   *     minutes, belongs to another account, or its account is Inactive
   */
  public Optional<CurrentAccount> authenticate(UUID accountId, UUID sessionId) {
    return readSessions
        .peekSession(sessionId, accountId, clock.instant())
        .map(s ->
            new CurrentAccount(
                accountId,
                sessionId,
                Classification.valueOf(s.classification()),
                ManageSessionHandler.toRoleCodes(s.roleCodes()),
                s.mustChangePassword()));
  }
}
