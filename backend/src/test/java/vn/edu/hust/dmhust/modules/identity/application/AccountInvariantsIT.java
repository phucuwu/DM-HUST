package vn.edu.hust.dmhust.modules.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import vn.edu.hust.dmhust.modules.identity.application.bootstrap.command.BootstrapAdministratorHandler;
import vn.edu.hust.dmhust.modules.identity.domain.AccountRules;
import vn.edu.hust.dmhust.modules.identity.domain.Classification;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.entity.AccountRoleEntity;
import vn.edu.hust.dmhust.modules.identity.infrastructure.persistence.write.AccountRoleJpaRepository;
import vn.edu.hust.dmhust.support.IdentityFixtures;
import vn.edu.hust.dmhust.support.PostgresIT;

/**
 * Classification and role invariants in the application and the database (US-S1-F02-006). The
 * development seed path is covered with US4.
 */
class AccountInvariantsIT extends PostgresIT {

  @Autowired JdbcTemplate jdbc;
  @Autowired AccountRoleJpaRepository roles;
  @Autowired BootstrapAdministratorHandler bootstrap;

  @Test
  @Tag("AC-S1-F02-006-01")
  @Tag("BR-AUTH-53")
  @Tag("BR-AUTH-55")
  @Tag("BR-AUTH-60")
  @Tag("BR-AUTH-61")
  void aStudentCannotHoldAStaffRoleNorAStaffTheStudentRole() {
    IdentityFixtures fixtures = new IdentityFixtures(jdbc);
    UUID student = fixtures.student(IdentityFixtures.email("inv-student"), "a long passphrase");
    UUID staff =
        fixtures.staff(
            IdentityFixtures.email("inv-staff"),
            "a long passphrase",
            false,
            RoleCode.FINANCE_STAFF);

    assertThatThrownBy(
            () -> AccountRules.requireCompatible(Classification.STUDENT, RoleCode.HOUSING_MANAGER))
        .isInstanceOf(AccountRules.Violation.class);
    assertThatThrownBy(() -> AccountRules.requireCompatible(Classification.STAFF, RoleCode.STUDENT))
        .isInstanceOf(AccountRules.Violation.class);

    for (Object[] row :
        List.of(
            new Object[] {student, "HOUSING_MANAGER", "STAFF"},
            new Object[] {student, "HOUSING_MANAGER", "STUDENT"},
            new Object[] {staff, "STUDENT", "STUDENT"},
            new Object[] {staff, "STUDENT", "STAFF"})) {
      assertThatThrownBy(() ->
              jdbc.update(
                  "INSERT INTO account_role (account_id, role_code, classification, assigned_at)"
                      + " VALUES (?, ?, ?, now())",
                  row))
          .as("database: %s %s as %s", row[0], row[1], row[2])
          .isInstanceOf(DataIntegrityViolationException.class);
    }
    assertThatThrownBy(() ->
            roles.saveAndFlush(
                new AccountRoleEntity(student, RoleCode.SYSTEM_ADMINISTRATOR, Instant.now(), null)))
        .as("through the application's repository")
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThat(roleCodes(student)).containsExactly("STUDENT");
    assertThat(roleCodes(staff)).containsExactly("FINANCE_STAFF");
  }

  @Test
  @Tag("AC-S1-F02-006-02")
  @Tag("BR-AUTH-51")
  void assigningTheSameRoleTwiceLeavesOneAssignment() {
    UUID staff =
        new IdentityFixtures(jdbc)
            .staff(
                IdentityFixtures.email("inv-twice"),
                "a long passphrase",
                false,
                RoleCode.HOUSING_MANAGER);
    roles.saveAndFlush(new AccountRoleEntity(staff, RoleCode.HOUSING_MANAGER, Instant.now(), null));
    assertThatThrownBy(() ->
            jdbc.update(
                "INSERT INTO account_role (account_id, role_code, classification, assigned_at)"
                    + " VALUES (?, 'HOUSING_MANAGER', 'STAFF', now())",
                staff))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThat(roleCodes(staff)).containsExactly("HOUSING_MANAGER");
  }

  @Test
  @Tag("AC-S1-F02-006-03")
  @Tag("BR-AUTH-58")
  @Tag("BR-AUTH-59")
  void aClassificationChangeIsAnErrorAndNothingChanges() {
    UUID student =
        new IdentityFixtures(jdbc)
            .student(IdentityFixtures.email("inv-class"), "a long passphrase");
    assertThatThrownBy(
            () -> AccountRules.requireUnchanged(Classification.STUDENT, Classification.STAFF))
        .isInstanceOf(AccountRules.Violation.class);
    assertThatThrownBy(() ->
            jdbc.update(
                "UPDATE user_account SET classification = 'STAFF', full_name = 'X' WHERE id = ?",
                student))
        .isInstanceOf(DataIntegrityViolationException.class);
    assertThat(
            jdbc.queryForObject(
                "SELECT classification FROM user_account WHERE id = ?", String.class, student))
        .isEqualTo("STUDENT");
  }

  @Test
  @Tag("AC-S1-F02-006-04")
  @Tag("BR-AUTH-143")
  @Tag("BR-AUTH-144")
  @Tag("BR-AUTH-145")
  @Tag("BR-AUTH-146")
  void bootstrapWithAnEmailOfAnInactiveAccountInAnotherCaseIsRejected() {
    String email = IdentityFixtures.email("inv-inactive");
    UUID inactive = new IdentityFixtures(jdbc).student(email, "a long passphrase");
    new IdentityFixtures(jdbc).deactivate(inactive);
    Long accounts = jdbc.queryForObject("SELECT count(*) FROM user_account", Long.class);

    BootstrapAdministratorHandler.Outcome outcome =
        bootstrap.run(
            new BootstrapAdministratorHandler.Settings(
                "  " + email.toUpperCase() + " ", "Initial admin passphrase 2026", "Admin"));

    assertThat(outcome).isEqualTo(BootstrapAdministratorHandler.Outcome.REJECTED);
    assertThat(jdbc.queryForObject("SELECT count(*) FROM user_account", Long.class))
        .isEqualTo(accounts);
    assertThat(roleCodes(inactive)).containsExactly("STUDENT");
  }

  @Test
  @Tag("AC-S1-F02-006-05")
  @Tag("BR-AUTH-43")
  @Tag("BR-AUTH-56")
  void noPathCreatesAnAccountWithoutARole() {
    assertThatThrownBy(() -> AccountRules.requireRolesForCreation(Classification.STAFF, List.of()))
        .isInstanceOf(AccountRules.Violation.class);
    assertThatThrownBy(() ->
            AccountRules.requireRolesForCreation(
                Classification.STAFF, List.of(RoleCode.HOUSING_MANAGER, RoleCode.STUDENT)))
        .isInstanceOf(AccountRules.Violation.class);
  }

  private List<String> roleCodes(UUID account) {
    return jdbc.queryForList(
        "SELECT role_code FROM account_role WHERE account_id = ? ORDER BY role_code",
        String.class,
        account);
  }
}
