package vn.edu.hust.dmhust.modules.identity.application.auth;

import java.time.Clock;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import vn.edu.hust.dmhust.modules.identity.application.port.read.RoleReadRepository;
import vn.edu.hust.dmhust.modules.identity.application.port.read.SessionReadRepository;
import vn.edu.hust.dmhust.modules.identity.contract.Classification;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.RoleCode;
import vn.edu.hust.dmhust.modules.identity.domain.AccountRole;
import vn.edu.hust.dmhust.modules.identity.domain.SessionAccount;
import vn.edu.hust.dmhust.modules.identity.domain.repository.write.SessionWriteRepository;

/**
 * The per-request session check (research SD-04; BR-AUTH-14, 16, 17). An ordinary request touches
 * and checks the session in one statement; a background request only checks it. Roles are read from
 * the database every time, never from the token.
 */
// TRACE: US-S1-F02-003 AC-S1-F02-003-01 AC-S1-F02-003-02 AC-S1-F02-003-09
@Service
public class SessionGuard {

  private final SessionReadRepository readSessions;
  private final SessionWriteRepository writeSessions;
  private final RoleReadRepository roles;
  private final Clock clock;

  public SessionGuard(
      SessionReadRepository readSessions,
      SessionWriteRepository writeSessions,
      RoleReadRepository roles,
      Clock clock) {
    this.readSessions = readSessions;
    this.writeSessions = writeSessions;
    this.roles = roles;
    this.clock = clock;
  }

  /**
   * @return the signed-in account, or empty when the session is unknown, revoked, idle for 30
   *     minutes, belongs to another account, or its account is Inactive
   */
  // TRACE: US-S1-F02-003 AC-S1-F02-003-11
  public Optional<CurrentAccount> authenticate(UUID accountId, UUID sessionId, boolean background) {
    Optional<SessionAccount> session =
        background
            ? readSessions.peekSession(sessionId, accountId, clock.instant())
            : writeSessions.touchSession(sessionId, accountId, clock.instant());
    return session.map(s ->
        new CurrentAccount(
            accountId,
            sessionId,
            Classification.valueOf(s.classification()),
            rolesOf(accountId),
            s.mustChangePassword()));
  }

  private Set<RoleCode> rolesOf(UUID accountId) {
    Set<RoleCode> codes = EnumSet.noneOf(RoleCode.class);
    for (AccountRole role : roles.findByAccountId(accountId)) {
      codes.add(RoleCode.valueOf(role.roleCode().name()));
    }
    return codes;
  }
}
