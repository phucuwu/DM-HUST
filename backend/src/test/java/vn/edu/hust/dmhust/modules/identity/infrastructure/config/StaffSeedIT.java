package vn.edu.hust.dmhust.modules.identity.infrastructure.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.PasswordHashingConfig;
import vn.edu.hust.dmhust.support.AppRunner;
import vn.edu.hust.dmhust.support.IdentityFixtures;
import vn.edu.hust.dmhust.support.SharedPostgres;

/** Demo staff seeding by profile (US-S1-F02-004; research B9), through the real start-up. */
class StaffSeedIT {

  private static final String MANAGER_PASSWORD = "Housing manager demo 2026";
  private static final String STAFF_PASSWORD = "Accommodation demo 2026";

  @Test
  @Tag("AC-S1-F02-004-01")
  void underLocalBothDemoAccountsAreSeededAndAuditedAsSeed() {
    String manager = IdentityFixtures.email("seed-hm");
    String staff = IdentityFixtures.email("seed-as");
    try (ConfigurableApplicationContext app =
        start(SharedPostgres.freshDatabase(), "local", manager, MANAGER_PASSWORD, staff)) {
      JdbcTemplate jdbc = app.getBean(JdbcTemplate.class);
      assertSeeded(jdbc, manager, "Seed Manager", "HOUSING_MANAGER", MANAGER_PASSWORD);
      assertSeeded(jdbc, staff, "Seed Staff", "ACCOMMODATION_STAFF", STAFF_PASSWORD);
      assertThat(
              jdbc.queryForList(
                  "SELECT actor_type FROM audit_event WHERE event_type = 'ACCOUNT_SEEDED'",
                  String.class))
          .containsExactly("SEED", "SEED");
    }
  }

  @Test
  @Tag("AC-S1-F02-004-02")
  void theDefaultProfileOrNoProfileSeedsNothing() {
    for (String profile : new String[] {"default", null}) {
      try (ConfigurableApplicationContext app =
          start(
              SharedPostgres.freshDatabase(),
              profile,
              IdentityFixtures.email("seed-hm"),
              MANAGER_PASSWORD,
              IdentityFixtures.email("seed-as"))) {
        assertThat(
                app.getBean(JdbcTemplate.class)
                    .queryForObject("SELECT count(*) FROM user_account", Long.class))
            .as("profile %s", profile)
            .isZero();
      }
    }
  }

  @Test
  @Tag("AC-S1-F02-004-03")
  @Tag("BR-AUTH-30")
  @Tag("BR-AUTH-51")
  @Tag("BR-AUTH-59")
  void aRestartWithTheSameEmailButOtherSettingsChangesNothing() {
    String db = SharedPostgres.freshDatabase();
    String manager = IdentityFixtures.email("seed-hm");
    String staff = IdentityFixtures.email("seed-as");
    Map<String, Object> before;
    try (ConfigurableApplicationContext app =
        start(db, "local", manager, MANAGER_PASSWORD, staff)) {
      before =
          app.getBean(JdbcTemplate.class)
              .queryForMap("SELECT * FROM user_account WHERE login_email = ?", manager);
    }
    // The manager's email again, now configured as the Accommodation Staff seed, with another
    // password and in another case.
    try (ConfigurableApplicationContext app =
        start(
            db,
            "local",
            IdentityFixtures.email("other-hm"),
            MANAGER_PASSWORD,
            manager.toUpperCase(),
            "Another demo password 2026")) {
      JdbcTemplate jdbc = app.getBean(JdbcTemplate.class);
      assertThat(jdbc.queryForMap("SELECT * FROM user_account WHERE login_email = ?", manager))
          .isEqualTo(before);
      assertThat(
              jdbc.queryForList(
                  "SELECT role_code FROM account_role WHERE account_id = ?",
                  String.class,
                  before.get("id")))
          .containsExactly("HOUSING_MANAGER");
      assertThat(
              jdbc.queryForObject(
                  "SELECT count(*) FROM user_account WHERE lower(login_email) = lower(?)",
                  Long.class,
                  manager))
          .isEqualTo(1);
    }
  }

  private static void assertSeeded(
      JdbcTemplate jdbc, String email, String name, String role, String password) {
    Map<String, Object> row =
        jdbc.queryForMap("SELECT * FROM user_account WHERE login_email = ?", email);
    assertThat(row.get("classification")).isEqualTo("STAFF");
    assertThat(row.get("is_active")).isEqualTo(true);
    assertThat(row.get("full_name")).isEqualTo(name);
    assertThat(row.get("must_change_password")).as("AR-3: not temporary").isEqualTo(false);
    assertThat(
            PasswordHashingConfig.defaultHasher()
                .matches(password, (String) row.get("password_hash")))
        .isTrue();
    assertThat(
            jdbc.queryForList(
                "SELECT role_code FROM account_role WHERE account_id = ?",
                String.class,
                row.get("id")))
        .isEqualTo(List.of(role));
  }

  private static ConfigurableApplicationContext start(
      String db, String profile, String managerEmail, String managerPassword, String staffEmail) {
    return start(db, profile, managerEmail, managerPassword, staffEmail, STAFF_PASSWORD);
  }

  private static ConfigurableApplicationContext start(
      String db,
      String profile,
      String managerEmail,
      String managerPassword,
      String staffEmail,
      String staffPassword) {
    Map<String, String> props = AppRunner.database(db);
    props.put("DMS_SEED_HOUSING_MANAGER_EMAIL", managerEmail);
    props.put("DMS_SEED_HOUSING_MANAGER_FULL_NAME", "Seed Manager");
    props.put("DMS_SEED_HOUSING_MANAGER_PASSWORD", managerPassword);
    props.put("DMS_SEED_ACCOMMODATION_STAFF_EMAIL", staffEmail);
    props.put("DMS_SEED_ACCOMMODATION_STAFF_FULL_NAME", "Seed Staff");
    props.put("DMS_SEED_ACCOMMODATION_STAFF_PASSWORD", staffPassword);
    return AppRunner.start(props, profile);
  }
}
