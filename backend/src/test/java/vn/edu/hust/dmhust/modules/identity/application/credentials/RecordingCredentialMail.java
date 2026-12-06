package vn.edu.hust.dmhust.modules.identity.application.credentials;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import javax.sql.DataSource;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import vn.edu.hust.dmhust.modules.identity.application.account.port.CredentialMail;

/**
 * Test-scope {@link CredentialMail}: records each message instead of sending it, and whether the
 * issuing change was already committed when it was sent (read on a fresh connection). It can be set
 * to fail. Never registered outside tests.
 */
public final class RecordingCredentialMail implements CredentialMail {

  /** One recorded message. */
  public record Sent(
      String email, String temporaryPassword, Instant expiresAt, boolean issuedChangeCommitted) {}

  private final DataSource dataSource;
  private final List<Sent> sent = new CopyOnWriteArrayList<>();
  private volatile boolean failing;
  private volatile UUID watchedAccount;

  RecordingCredentialMail(DataSource dataSource) {
    this.dataSource = dataSource;
  }

  /** Forget earlier messages and stop failing. */
  public void reset(UUID accountToWatch) {
    sent.clear();
    failing = false;
    watchedAccount = accountToWatch;
  }

  public void failNext() {
    failing = true;
  }

  public List<Sent> sent() {
    return List.copyOf(sent);
  }

  @Override
  public void sendTemporaryPassword(String email, String temporaryPassword, Instant expiresAt) {
    if (failing) {
      throw new CredentialMailException("Synthetic delivery failure", null);
    }
    sent.add(new Sent(email, temporaryPassword, expiresAt, committedExpiry(expiresAt)));
  }

  /** Whether a fresh connection already sees the watched account's new expiry. */
  private boolean committedExpiry(Instant expiresAt) {
    if (watchedAccount == null) {
      return false;
    }
    try (Connection connection = dataSource.getConnection();
        PreparedStatement statement =
            connection.prepareStatement(
                "SELECT temporary_password_expires_at FROM user_account WHERE id = ?")) {
      statement.setObject(1, watchedAccount);
      try (ResultSet rows = statement.executeQuery()) {
        return rows.next()
            && rows.getTimestamp(1) != null
            && rows.getTimestamp(1).toInstant().equals(expiresAt);
      }
    } catch (SQLException e) {
      throw new IllegalStateException(e);
    }
  }

  /** Replaces the SMTP adapter in the tests that import it. */
  @TestConfiguration(proxyBeanMethods = false)
  public static class Config {

    @Bean
    @Primary
    RecordingCredentialMail recordingCredentialMail(DataSource dataSource) {
      return new RecordingCredentialMail(dataSource);
    }
  }
}
