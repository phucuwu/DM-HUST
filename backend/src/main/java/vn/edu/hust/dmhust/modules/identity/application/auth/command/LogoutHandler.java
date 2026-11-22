package vn.edu.hust.dmhust.modules.identity.application.auth.command;

import java.time.Clock;
import java.util.UUID;
import org.springframework.stereotype.Service;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.SessionWriteRepository;

/**
 * LogoutHandler ends the current session only (BR-AUTH-12, 13, 23): one conditional statement
 * revokes it with its unrotated refresh tokens, so the next request with any of its credentials is
 * 401. The account, its roles and its other sessions are untouched, and no Google session is ended.
 * A failure to record the revocation propagates, so a logout is never reported as successful when
 * it was not (AC-S1-F02-003-10).
 */
// TRACE: US-S1-F02-003 AC-S1-F02-003-04 AC-S1-F02-003-09 BR-AUTH-12 BR-AUTH-23
@Service
public class LogoutHandler {

  public static final String REASON = "LOGOUT";

  private final SessionWriteRepository statements;
  private final Clock clock;

  public LogoutHandler(SessionWriteRepository statements, Clock clock) {
    this.statements = statements;
    this.clock = clock;
  }

  public void logout(UUID sessionId) {
    // Zero rows means a concurrent revocation already ended it: the outcome is the same.
    statements.revokeSession(sessionId, REASON, clock.instant());
  }
}
