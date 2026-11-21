package vn.edu.hust.dmhust.support;

import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.PasswordHasher;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.PasswordHashingConfig;

/** Test accounts written straight to the database, with a real Argon2id hash of the password. */
public final class IdentityFixtures {

  private static final PasswordHasher HASHER = PasswordHashingConfig.defaultHasher();

  private final JdbcTemplate jdbc;

  public IdentityFixtures(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  /** A unique email in the test domain. */
  public static String email(String prefix) {
    return prefix + "-" + UUID.randomUUID() + "@example.test";
  }

  /** An Active Student holding the STUDENT role. */
  public UUID student(String email, String password) {
    UUID id = account(email, password, "STUDENT", null, false);
    role(id, RoleCode.STUDENT);
    return id;
  }

  /** An Active Staff account holding {@code roles}; none means role-less. */
  public UUID staff(String email, String password, boolean mustChange, RoleCode... roles) {
    UUID id = account(email, password, "STAFF", "Fixture Staff", mustChange);
    for (RoleCode role : roles) {
      role(id, role);
    }
    return id;
  }

  public void deactivate(UUID accountId) {
    jdbc.update(
        "UPDATE user_account SET is_active = false, deactivated_at = now() WHERE id = ?",
        accountId);
  }

  private UUID account(
      String email, String password, String classification, String fullName, boolean mustChange) {
    UUID id = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO user_account (id, login_email, classification, full_name, password_hash,"
            + " must_change_password, created_at, updated_at, version)"
            + " VALUES (?, ?, ?, ?, ?, ?, now(), now(), 0)",
        id,
        email,
        classification,
        fullName,
        HASHER.hash(password),
        mustChange);
    return id;
  }

  private void role(UUID accountId, RoleCode role) {
    jdbc.update(
        "INSERT INTO account_role (account_id, role_code, classification, assigned_at)"
            + " VALUES (?, ?, ?, now())",
        accountId,
        role.name(),
        role.classification().name());
  }
}
