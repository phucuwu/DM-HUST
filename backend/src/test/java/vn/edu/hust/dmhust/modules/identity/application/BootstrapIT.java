package vn.edu.hust.dmhust.modules.identity.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.PasswordHashingConfig;
import vn.edu.hust.dmhust.support.AppRunner;
import vn.edu.hust.dmhust.support.IdentityFixtures;
import vn.edu.hust.dmhust.support.SharedPostgres;

/**
 * The administrator bootstrap through the real start-up (US-S1-F02-001; research B8): each test
 * starts the service on a fresh database with the variables an operator would set.
 */
@ExtendWith(OutputCaptureExtension.class)
class BootstrapIT {

  private static final String PASSWORD = "Initial admin passphrase 2026";
  private static final String NAME = "Nguyễn Quản Trị";

  @Test
  @Tag("AC-S1-F02-001-01")
  @Tag("AC-S1-F02-001-07")
  @Tag("BR-AUTH-83")
  @Tag("BR-AUTH-85")
  @Tag("BR-AUTH-86")
  @Tag("AC-S3-F23-002-01")
  void anEmptyDatabaseGetsExactlyOneAdministratorWhoMustChangeThePassword() {
    String db = SharedPostgres.freshDatabase();
    String email = IdentityFixtures.email("admin");
    try (ConfigurableApplicationContext app = start(db, email, PASSWORD, NAME)) {
      JdbcTemplate jdbc = app.getBean(JdbcTemplate.class);
      List<Map<String, Object>> accounts = jdbc.queryForList("SELECT * FROM user_account");
      assertThat(accounts).hasSize(1);
      Map<String, Object> admin = accounts.get(0);
      assertThat(admin.get("login_email")).isEqualTo(email);
      assertThat(admin.get("classification")).isEqualTo("STAFF");
      assertThat(admin.get("full_name")).isEqualTo(NAME);
      assertThat(admin.get("is_active")).isEqualTo(true);
      assertThat(admin.get("must_change_password")).isEqualTo(true);
      String hash = (String) admin.get("password_hash");
      assertThat(hash).startsWith("{argon2}").doesNotContain(PASSWORD);
      assertThat(PasswordHashingConfig.defaultHasher().matches(PASSWORD, hash)).isTrue();
      UUID id = (UUID) admin.get("id");
      assertThat(
              jdbc.queryForList(
                  "SELECT role_code FROM account_role WHERE account_id = ?", String.class, id))
          .containsExactly("SYSTEM_ADMINISTRATOR");
      assertThat(jdbc.queryForMap("SELECT * FROM system_bootstrap"))
          .containsEntry("bootstrap_key", "INITIAL_ADMIN")
          .containsEntry("account_id", id);
      assertThat(
              jdbc.queryForList(
                  "SELECT outcome FROM audit_event WHERE event_type = 'BOOTSTRAP_COMPLETED'"
                      + " AND actor_type = 'BOOTSTRAP' AND actor_account_id IS NULL",
                  String.class))
          .containsExactly("SUCCESS");
      assertThat(jdbc.queryForObject("SELECT count(*) FROM dms_session", Long.class)).isZero();
    }
  }

  @Test
  @Tag("AC-S1-F02-001-02")
  @Tag("BR-AUTH-85")
  @Tag("BR-AUTH-86")
  @Tag("AC-S3-F23-002-01")
  void aRestartWithTheSameOrAnotherEmailChangesNothingAndIsAuditedAsRejected() {
    String db = SharedPostgres.freshDatabase();
    String email = IdentityFixtures.email("admin");
    start(db, email, PASSWORD, NAME).close();
    Map<String, Object> before;
    try (ConfigurableApplicationContext app = start(db, email, PASSWORD, NAME)) {
      before = app.getBean(JdbcTemplate.class).queryForMap("SELECT * FROM user_account");
    }
    try (ConfigurableApplicationContext app =
        start(db, IdentityFixtures.email("other-admin"), PASSWORD, NAME)) {
      JdbcTemplate jdbc = app.getBean(JdbcTemplate.class);
      assertThat(jdbc.queryForList("SELECT * FROM user_account")).containsExactly(before);
      assertThat(jdbc.queryForObject("SELECT count(*) FROM account_role", Long.class)).isEqualTo(1);
      assertThat(
              jdbc.queryForList(
                  "SELECT reason FROM audit_event WHERE event_type = 'BOOTSTRAP_REJECTED'"
                      + " AND outcome = 'REJECTED'",
                  String.class))
          .hasSize(2)
          .allMatch(reason -> reason.contains("already complete"))
          .noneMatch(reason -> reason.contains("@"));
    }
  }

  @Test
  @Tag("AC-S1-F02-001-06")
  @Tag("BR-AUTH-146")
  @Tag("BR-AUTH-61")
  @Tag("BR-AUTH-86")
  void anEmailAlreadyUsedByAStudentIsRejectedAndBootstrapStaysIncomplete() {
    String db = SharedPostgres.freshDatabase();
    String email = IdentityFixtures.email("student-first");
    try (ConfigurableApplicationContext app = start(db, null, null, null)) {
      new IdentityFixtures(app.getBean(JdbcTemplate.class)).student(email, "a long passphrase");
    }
    try (ConfigurableApplicationContext app =
        start(db, " " + email.toUpperCase() + " ", PASSWORD, NAME)) {
      JdbcTemplate jdbc = app.getBean(JdbcTemplate.class);
      assertThat(jdbc.queryForList("SELECT role_code FROM account_role", String.class))
          .containsExactly("STUDENT");
      assertThat(jdbc.queryForObject("SELECT count(*) FROM system_bootstrap", Long.class)).isZero();
      assertThat(jdbc.queryForObject("SELECT count(*) FROM user_account", Long.class)).isEqualTo(1);
      assertThat(
              jdbc.queryForObject(
                  "SELECT count(*) FROM audit_event WHERE event_type = 'BOOTSTRAP_REJECTED'",
                  Long.class))
          .isEqualTo(1);
    }
  }

  @Test
  @Tag("AC-S1-F02-001-07")
  void aMissingOrWeakPasswordOrAMissingNameCreatesNothingAndNeverLogsTheValue(
      CapturedOutput output) {
    String weak = "iloveyou";
    String db = SharedPostgres.freshDatabase();
    String email = IdentityFixtures.email("admin");
    for (String[] variables :
        List.of(
            new String[] {null, NAME},
            new String[] {weak, NAME},
            new String[] {"short", NAME},
            new String[] {PASSWORD, null})) {
      try (ConfigurableApplicationContext app = start(db, email, variables[0], variables[1])) {
        JdbcTemplate jdbc = app.getBean(JdbcTemplate.class);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM user_account", Long.class)).isZero();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM system_bootstrap", Long.class))
            .isZero();
      }
    }
    assertThat(output.getAll())
        .contains("DMS_BOOTSTRAP_ADMIN_PASSWORD is missing")
        .contains("DMS_BOOTSTRAP_ADMIN_PASSWORD breaks the password policy")
        .contains("DMS_BOOTSTRAP_ADMIN_FULL_NAME is missing")
        .doesNotContain(weak)
        .doesNotContain(PASSWORD);
  }

  @Test
  @Tag("AC-S1-F02-001-05")
  @Tag("BR-AUTH-85")
  void withTheVariablesUnsetAnEmptyDatabaseGetsNoAccount() {
    try (ConfigurableApplicationContext app =
        start(SharedPostgres.freshDatabase(), null, null, null)) {
      assertThat(
              app.getBean(JdbcTemplate.class)
                  .queryForObject("SELECT count(*) FROM user_account", Long.class))
          .isZero();
    }
  }

  private static ConfigurableApplicationContext start(
      String jdbcUrl, String email, String password, String fullName) {
    Map<String, String> props = AppRunner.database(jdbcUrl);
    if (email != null) {
      props.put("DMS_BOOTSTRAP_ADMIN_EMAIL", email);
    }
    if (password != null) {
      props.put("DMS_BOOTSTRAP_ADMIN_PASSWORD", password);
    }
    if (fullName != null) {
      props.put("DMS_BOOTSTRAP_ADMIN_FULL_NAME", fullName);
    }
    return AppRunner.start(props, null);
  }
}
