package vn.edu.hust.dmhust.support;

import jakarta.servlet.http.Cookie;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.application.session.SignedInResult;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.AuthCookies;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;

/**
 * Real accounts signed in through {@link ManageSessionHandler}, as access cookies for MockMvc
 * requests.
 */
public final class TestSessions {

  public static final String PASSWORD = "a long passphrase";

  /** A signed-in account and its access cookie. */
  public record Session(UUID accountId, UUID sessionId, Cookie cookie) {}

  private final IdentityFixtures fixtures;
  private final ManageSessionHandler signIn;
  private final DmsJwtCodec codec;

  public TestSessions(JdbcTemplate jdbc, ManageSessionHandler signIn, DmsJwtCodec codec) {
    this.fixtures = new IdentityFixtures(jdbc);
    this.signIn = signIn;
    this.codec = codec;
  }

  public Session student(String prefix) {
    String email = IdentityFixtures.email(prefix);
    fixtures.student(email, PASSWORD);
    return signIn(email);
  }

  public Session staff(String prefix, RoleCode... roles) {
    String email = IdentityFixtures.email(prefix);
    fixtures.staff(email, PASSWORD, false, roles);
    return signIn(email);
  }

  private Session signIn(String email) {
    SignedInResult s = signIn.signIn(email, PASSWORD);
    String token = codec.encode(s.accountId(), s.sessionId());
    return new Session(s.accountId(), s.sessionId(), new Cookie(AuthCookies.ACCESS, token));
  }
}
