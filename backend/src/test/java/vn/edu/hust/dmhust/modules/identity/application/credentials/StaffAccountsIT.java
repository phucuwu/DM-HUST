package vn.edu.hust.dmhust.modules.identity.application.credentials;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.support.Race;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/** S2-F12 slice S6: staff accounts, role changes and the staff directory, through HTTP. */
@org.junit.jupiter.api.extension.ExtendWith(
    org.springframework.boot.test.system.OutputCaptureExtension.class)
class StaffAccountsIT extends CredentialsIT {

  @Autowired PlatformTransactionManager transactions;

  private Session admin;

  @BeforeEach
  void administrator() {
    clock.set(Instant.now());
    admin = sessions.staff("staff-admin", RoleCode.SYSTEM_ADMINISTRATOR);
  }

  @Test
  @Tag("AC-S2-F12-001-01")
  @Tag("AC-S2-F12-001-03")
  @Tag("AC-S2-F12-012-02")
  @Tag("BR-AUTH-43")
  @Tag("BR-AUTH-45")
  @Tag("BR-AUTH-47")
  @Tag("BR-AUTH-204")
  void anAdministratorCreatesAnActiveStaffAccountWithAOneTimeTemporaryPassword(
      org.springframework.boot.test.system.CapturedOutput output) throws Exception {
    String email = "new-staff-" + UUID.randomUUID() + "@example.test";

    MockHttpServletResponse created =
        create(admin, "Nguyễn Thị Hoa", email, List.of("ACCOMMODATION_STAFF", "FINANCE_STAFF"));

    assertThat(created.getStatus()).as(created.getContentAsString()).isEqualTo(201);
    assertThat(created.getHeader("Cache-Control")).contains("no-store");
    JsonNode data = data(created);
    UUID id = UUID.fromString(data.get("accountId").asText());
    String temporary = data.get("temporaryPassword").asText();
    assertThat(roles(id)).containsExactly("ACCOMMODATION_STAFF", "FINANCE_STAFF");
    assertThat(
            jdbc.queryForObject(
                "SELECT classification || ':' || is_active || ':' || must_change_password"
                    + " FROM user_account WHERE id = ?",
                String.class,
                id))
        .isEqualTo("STAFF:true:true");
    // BR-AUTH-204: the full name is recorded as given.
    assertThat(
            jdbc.queryForObject(
                "SELECT full_name FROM user_account WHERE id = ?", String.class, id))
        .isEqualTo("Nguyễn Thị Hoa");
    // BR-AUTH-47: the creation is audited with its actor.
    assertThat(
            jdbc.queryForObject(
                "SELECT actor_account_id FROM audit_event"
                    + " WHERE event_type = 'STAFF_ACCOUNT_CREATED' AND target_id = ?",
                UUID.class,
                id.toString()))
        .isEqualTo(admin.accountId());
    assertThat(mail.sent()).extracting(RecordingCredentialMail.Sent::email).containsExactly(email);
    assertThat(mail.sent().get(0).temporaryPassword()).isEqualTo(temporary);
    assertThat(
            String.join(
                "\n",
                jdbc.queryForList(
                    "SELECT coalesce(new_values::text, '') FROM audit_event WHERE target_id = ?",
                    String.class,
                    id.toString())))
        .contains("ACCOMMODATION_STAFF")
        .doesNotContain(temporary);
    // AC-S2-F12-012-02: nor does any log line.
    assertThat(output.getAll()).doesNotContain(temporary);
    assertThat(signsIn(email, temporary)).isTrue();
  }

  @Test
  @Tag("AC-S2-F12-001-01")
  @Tag("AC-S2-F12-001-02")
  @Tag("BR-AUTH-43")
  @Tag("BR-AUTH-53")
  @Tag("BR-AUTH-143")
  @Tag("BR-AUTH-144")
  @Tag("BR-AUTH-146")
  void anInvalidOrDuplicateStaffAccountIsRefusedAndNothingIsCreatedOrSent() throws Exception {
    String taken = "taken-" + UUID.randomUUID() + "@example.test";
    assertThat(create(admin, "First Holder", taken, List.of("FINANCE_STAFF")).getStatus())
        .isEqualTo(201);
    mail.reset(null);
    long accounts = count("SELECT count(*) FROM user_account");

    assertThat(
            create(admin, "Same Email", taken.toUpperCase(), List.of("FINANCE_STAFF")).getStatus())
        .isEqualTo(409);
    // BR-AUTH-144: an Inactive account's email stays taken, in any letter case.
    String inactive = "inactive-" + UUID.randomUUID() + "@example.test";
    UUID retired =
        UUID.fromString(
            data(create(admin, "Retired Holder", inactive, List.of("FINANCE_STAFF")))
                .get("accountId")
                .asText());
    jdbc.update(
        "UPDATE user_account SET is_active = false, deactivated_at = now() WHERE id = ?", retired);
    mail.reset(null);
    accounts = count("SELECT count(*) FROM user_account");
    assertThat(create(admin, "Reuse Inactive", inactive, List.of("FINANCE_STAFF")).getStatus())
        .isEqualTo(409);
    assertThat(
            create(admin, "Reuse Inactive", inactive.toUpperCase(), List.of("FINANCE_STAFF"))
                .getStatus())
        .isEqualTo(409);
    assertThat(
            create(admin, " ", "a-" + UUID.randomUUID() + "@x.test", List.of("FINANCE_STAFF"))
                .getStatus())
        .isEqualTo(400);
    assertThat(create(admin, "No Email", " ", List.of("FINANCE_STAFF")).getStatus()).isEqualTo(400);
    assertThat(
            create(admin, "No Role", "b-" + UUID.randomUUID() + "@x.test", List.of()).getStatus())
        .isEqualTo(400);
    assertThat(
            create(admin, "Student Role", "c-" + UUID.randomUUID() + "@x.test", List.of("STUDENT"))
                .getStatus())
        .isEqualTo(400);
    assertThat(
            create(
                    admin,
                    "Mixed Roles",
                    "d-" + UUID.randomUUID() + "@x.test",
                    List.of("FINANCE_STAFF", "STUDENT"))
                .getStatus())
        .isEqualTo(400);

    assertThat(count("SELECT count(*) FROM user_account")).isEqualTo(accounts);
    assertThat(mail.sent()).isEmpty();
  }

  @Test
  @Tag("AC-S2-F12-002-01")
  @Tag("BR-AUTH-31")
  @Tag("BR-AUTH-35")
  void anActualRoleChangeAppliesTheSetEndsEverySessionAndRecordsTheReason() throws Exception {
    UUID target = sessions.staff("role-target", RoleCode.FINANCE_STAFF).accountId();
    signIn.signIn(emailOf(target), vn.edu.hust.dmhust.support.TestSessions.PASSWORD);

    MockHttpServletResponse changed =
        changeRoles(admin, target, List.of("ACCOMMODATION_STAFF"), "Moved to accommodation");

    assertThat(changed.getStatus()).as(changed.getContentAsString()).isEqualTo(200);
    assertThat(data(changed).get("changed").asBoolean()).isTrue();
    assertThat(roles(target)).containsExactly("ACCOMMODATION_STAFF");
    assertThat(
            count(
                "SELECT count(*) FROM dms_session WHERE account_id = '"
                    + target
                    + "' AND revoked_at IS NULL"))
        .isZero();
    assertThat(
            jdbc.queryForObject(
                "SELECT reason || '|' || old_values::text || '|' || new_values::text"
                    + " FROM audit_event WHERE event_type = 'ACCOUNT_ROLES_CHANGED'"
                    + " AND target_id = ?",
                String.class,
                target.toString()))
        .contains("Moved to accommodation", "FINANCE_STAFF", "ACCOMMODATION_STAFF");
  }

  @Test
  @Tag("AC-S2-F12-002-02")
  @Tag("AC-S2-F12-002-03")
  @Tag("AC-S2-F12-002-05")
  @Tag("AC-S2-F12-012-02")
  @Tag("BR-AUTH-31")
  @Tag("BR-AUTH-51")
  @Tag("BR-AUTH-53")
  @Tag("BR-AUTH-55")
  @Tag("BR-AUTH-56")
  @Tag("BR-AUTH-59")
  @Tag("BR-AUTH-60")
  @Tag("BR-AUTH-61")
  void invalidOrUnchangedRoleChangesChangeNothing() throws Exception {
    UUID target = sessions.staff("role-refused", RoleCode.FINANCE_STAFF).accountId();
    UUID student = sessions.student("role-student").accountId();
    long sessionsBefore = openSessions(target);

    assertThat(changeRoles(admin, target, List.of("ACCOMMODATION_STAFF"), " ").getStatus())
        .isEqualTo(400);
    assertThat(changeRoles(admin, target, List.of(), "Reason").getStatus()).isEqualTo(400);
    assertThat(changeRoles(admin, target, List.of("STUDENT"), "Reason").getStatus()).isEqualTo(400);
    assertThat(
            changeRoles(admin, target, List.of("FINANCE_STAFF", "FINANCE_STAFF"), "Reason")
                .getStatus())
        .isEqualTo(400);
    assertThat(changeRoles(admin, target, List.of("WIZARD"), "Reason").getStatus()).isEqualTo(400);
    assertThat(
            changeRoles(admin, target, List.of("FINANCE_STAFF", "STUDENT"), "Reason").getStatus())
        .isEqualTo(400);
    assertThat(changeRoles(admin, student, List.of("FINANCE_STAFF"), "Reason").getStatus())
        .isEqualTo(400);
    MockHttpServletResponse same = changeRoles(admin, target, List.of("FINANCE_STAFF"), "Reason");

    assertThat(same.getStatus()).isEqualTo(200);
    assertThat(data(same).get("changed").asBoolean()).isFalse();
    assertThat(roles(target)).containsExactly("FINANCE_STAFF");
    assertThat(roles(student)).containsExactly("STUDENT");
    assertThat(classification(target)).isEqualTo("STAFF");
    assertThat(classification(student)).isEqualTo("STUDENT");
    assertThat(openSessions(target)).isEqualTo(sessionsBefore);
    assertThat(
            count(
                "SELECT count(*) FROM audit_event WHERE event_type = 'ACCOUNT_ROLES_CHANGED'"
                    + " AND target_id = '"
                    + target
                    + "'"))
        .isZero();
  }

  @Test
  @Tag("AC-S2-F12-002-04")
  @Tag("BR-AUTH-63")
  @Tag("BR-AUTH-66")
  @Tag("BR-AUTH-67")
  void twoAdministratorsLosingTheRoleTogetherLeaveOneActiveAdministrator() throws Exception {
    for (int run = 0; run < 5; run++) {
      Session first = sessions.staff("admin-a", RoleCode.SYSTEM_ADMINISTRATOR);
      Session second = sessions.staff("admin-b", RoleCode.SYSTEM_ADMINISTRATOR);
      jdbc.update(
          "UPDATE user_account SET is_active = false, deactivated_at = now()"
              + " WHERE classification = 'STAFF' AND id NOT IN (?, ?)"
              + " AND id IN (SELECT account_id FROM account_role"
              + " WHERE role_code = 'SYSTEM_ADMINISTRATOR')",
          first.accountId(),
          second.accountId());
      AtomicReference<MockHttpServletResponse> a = new AtomicReference<>();
      AtomicReference<MockHttpServletResponse> b = new AtomicReference<>();

      Race.run(
          () ->
              a.set(
                  call(() ->
                      changeRoles(
                          first, first.accountId(), List.of("FINANCE_STAFF"), "Step down"))),
          () ->
              b.set(
                  call(() ->
                      changeRoles(
                          second, second.accountId(), List.of("FINANCE_STAFF"), "Step down"))));

      assertThat(List.of(a.get().getStatus(), b.get().getStatus()))
          .as("run %d", run)
          .containsExactlyInAnyOrder(200, 409);
      assertThat(
              count(
                  "SELECT count(*) FROM account_role r JOIN user_account u ON u.id = r.account_id"
                      + " WHERE r.role_code = 'SYSTEM_ADMINISTRATOR' AND u.is_active"))
          .as("run %d", run)
          .isEqualTo(1);
    }
  }

  @Test
  @Tag("AC-S2-F12-007-01")
  @Tag("AC-S2-F12-007-02")
  void theDirectoryListsStaffOnlyAndFiltersEveryColumnIgnoringCaseAndAccents() throws Exception {
    String tag = UUID.randomUUID().toString().substring(0, 8);
    create(admin, "Trần Văn Đức " + tag, "duc-" + tag + "@example.test", List.of("FINANCE_STAFF"));
    create(
        admin,
        "Lê Thị Hồng " + tag,
        "hong-" + tag + "@example.test",
        List.of("ACCOMMODATION_STAFF"));
    sessions.student("directory-student-" + tag);

    assertThat(names(directory(admin, "fullName=tran%20van%20duc%20" + tag)))
        .containsExactly("Trần Văn Đức " + tag);
    assertThat(names(directory(admin, "email=HONG-" + tag))).containsExactly("Lê Thị Hồng " + tag);
    assertThat(
            names(
                directory(
                    admin, "fullName=" + tag + "&role=FINANCE_STAFF&role=ACCOMMODATION_STAFF")))
        .containsExactlyInAnyOrder("Trần Văn Đức " + tag, "Lê Thị Hồng " + tag);
    assertThat(names(directory(admin, "fullName=" + tag + "&role=FINANCE_STAFF&status=INACTIVE")))
        .isEmpty();
    assertThat(names(directory(admin, "fullName=directory-student"))).isEmpty();

    Session accommodation = sessions.staff("not-admin", RoleCode.ACCOMMODATION_STAFF);
    assertThat(directory(accommodation, "").getStatus()).isEqualTo(403);
  }

  @Test
  @Tag("AC-S2-F12-007-01")
  void theDirectorySortsByFullNameInTheRequestedDirection() throws Exception {
    String tag = UUID.randomUUID().toString().substring(0, 8);
    for (String first : List.of("An", "Bình", "Cường")) {
      create(
          admin,
          first + " " + tag,
          first.charAt(0) + "-" + tag + "@example.test",
          List.of("FINANCE_STAFF"));
    }

    assertThat(names(directory(admin, "fullName=" + tag)))
        .containsExactly("An " + tag, "Bình " + tag, "Cường " + tag);
    assertThat(names(directory(admin, "fullName=" + tag + "&sort=fullName,desc")))
        .containsExactly("Cường " + tag, "Bình " + tag, "An " + tag);
  }

  @Test
  @Tag("AC-S2-F12-007-02")
  void anAccentedEmailIsFoundByItselfAndByItsUnaccentedForm() throws Exception {
    String tag = UUID.randomUUID().toString().substring(0, 8);
    String email = "đức-" + tag + "@example.test";
    MockHttpServletResponse created =
        create(admin, "Phạm Đức " + tag, email, List.of("FINANCE_STAFF"));
    assertThat(created.getStatus()).as(created.getContentAsString()).isEqualTo(201);

    assertThat(names(directory(admin, "email=" + URLEncoder.encode(email, StandardCharsets.UTF_8))))
        .containsExactly("Phạm Đức " + tag);
    assertThat(names(directory(admin, "email=DUC-" + tag))).containsExactly("Phạm Đức " + tag);
  }

  @Test
  @Tag("AC-S2-F12-007-02")
  void emailSearchMatchesLiteralWildcardsAndPreservesOtherScripts() throws Exception {
    String tag = UUID.randomUUID().toString().substring(0, 8);
    UUID id = sessions.staff("literal-" + tag, RoleCode.FINANCE_STAFF).accountId();
    for (String prefix : List.of("UPPER", "東京")) {
      jdbc.update(
          "UPDATE user_account SET login_email = ? WHERE id = ?",
          prefix + "!%_-" + tag + "@example.test",
          id);
      String filter = URLEncoder.encode(prefix + "!%_-" + tag, StandardCharsets.UTF_8);
      MockHttpServletResponse result = directory(admin, "email=" + filter);
      assertThat(names(result)).hasSize(1);
      assertThat(data(result).get("totalElements").asLong()).isOne();
      assertThat(names(directory(admin, "email=" + prefix + "%25-" + tag))).isEmpty();
      assertThat(names(directory(admin, "email=" + prefix + "___-" + tag))).isEmpty();
    }
  }

  @Test
  @Tag("AC-S2-F12-001-01")
  void creatingAnAdministratorTakesTheAdministratorGuardBeforeTouchingTheActor() throws Exception {
    String email = "guard-" + UUID.randomUUID() + "@example.test";
    TransactionTemplate tx = new TransactionTemplate(transactions);
    CountDownLatch guardHeld = new CountDownLatch(1);
    CountDownLatch creationWaiting = new CountDownLatch(1);
    ExecutorService pool = Executors.newFixedThreadPool(2);
    try {
      // A concurrent role change's order: the administrator guard, then the actor's row.
      Future<?> roleChange =
          pool.submit(() ->
              tx.executeWithoutResult(status -> {
                jdbc.queryForList(
                    "SELECT code FROM role WHERE code = 'SYSTEM_ADMINISTRATOR' FOR UPDATE");
                guardHeld.countDown();
                awaitQuietly(creationWaiting);
                jdbc.queryForList(
                    "SELECT id FROM user_account WHERE id = ? FOR UPDATE", admin.accountId());
              }));
      assertThat(guardHeld.await(5, TimeUnit.SECONDS)).isTrue();
      Future<MockHttpServletResponse> creation =
          pool.submit(() ->
              create(
                  admin, "Guard Order", email, List.of("FINANCE_STAFF", "SYSTEM_ADMINISTRATOR")));
      awaitLockWaiter();
      creationWaiting.countDown();

      roleChange.get(10, TimeUnit.SECONDS);
      MockHttpServletResponse created = creation.get(10, TimeUnit.SECONDS);
      assertThat(created.getStatus()).as(created.getContentAsString()).isEqualTo(201);
    } finally {
      creationWaiting.countDown();
      pool.shutdownNow();
    }
  }

  @Test
  @Tag("AC-S2-F12-002-01")
  @Tag("AC-S2-F12-012-02")
  @Tag("BR-AUTH-31")
  @Tag("BR-AUTH-32")
  @Tag("BR-AUTH-33")
  @Tag("BR-AUTH-35")
  @Tag("BR-AUTH-48")
  @Tag("BR-AUTH-54")
  void aRoleChangeEndsTheOldSessionAndTheNextSignInCarriesTheNewRoles() throws Exception {
    Session target = sessions.staff("role-next-session", RoleCode.FINANCE_STAFF);
    assertThat(directory(target, "").getStatus()).isEqualTo(403);
    Instant before = clock.instant();

    MockHttpServletResponse changed =
        changeRoles(
            admin,
            target.accountId(),
            List.of("FINANCE_STAFF", "SYSTEM_ADMINISTRATOR"),
            "Takes on administration");

    assertThat(changed.getStatus()).as(changed.getContentAsString()).isEqualTo(200);
    // BR-AUTH-48, BR-AUTH-54: a Staff account holds several staff roles.
    assertThat(roles(target.accountId())).containsExactly("FINANCE_STAFF", "SYSTEM_ADMINISTRATOR");
    // BR-AUTH-31, BR-AUTH-32: the old session is refused as unauthenticated.
    assertThat(mvc.perform(get("/api/me").cookie(target.cookie())).andReturn().getResponse())
        .extracting(MockHttpServletResponse::getStatus)
        .isEqualTo(401);
    // BR-AUTH-33: a new session uses the new roles.
    var renewed =
        signIn.signIn(
            emailOf(target.accountId()), vn.edu.hust.dmhust.support.TestSessions.PASSWORD);
    jakarta.servlet.http.Cookie fresh =
        new jakarta.servlet.http.Cookie(
            vn.edu.hust.dmhust.modules.identity.infrastructure.security.AuthCookies.ACCESS,
            codec.encode(renewed.accountId(), renewed.sessionId()));
    assertThat(
            mvc.perform(get("/api/staff-accounts").cookie(fresh))
                .andReturn()
                .getResponse()
                .getStatus())
        .isEqualTo(200);
    // BR-AUTH-35: actor, time, previous and new roles.
    Map<String, Object> audit =
        jdbc.queryForMap(
            "SELECT actor_account_id, occurred_at, old_values::text AS old,"
                + " new_values::text AS new FROM audit_event"
                + " WHERE event_type = 'ACCOUNT_ROLES_CHANGED' AND target_id = ?",
            target.accountId().toString());
    assertThat(audit.get("actor_account_id")).isEqualTo(admin.accountId());
    assertThat(((java.sql.Timestamp) audit.get("occurred_at")).toInstant())
        .isAfterOrEqualTo(before.minusSeconds(1));
    assertThat((String) audit.get("old")).contains("FINANCE_STAFF").doesNotContain("SYSTEM_ADMIN");
    assertThat((String) audit.get("new")).contains("FINANCE_STAFF", "SYSTEM_ADMINISTRATOR");
  }

  @Test
  @Tag("AC-S2-F12-001-01")
  @Tag("AC-S2-F12-002-01")
  @Tag("AC-S2-F12-012-01")
  @Tag("BR-AUTH-25")
  @Tag("BR-AUTH-30")
  @Tag("BR-AUTH-36")
  @Tag("BR-AUTH-41")
  @Tag("BR-AUTH-202")
  void everyAdministratorOperationRefusesAnonymousWith401AndOtherRolesWith403() throws Exception {
    UUID target = sessions.staff("guarded-target", RoleCode.FINANCE_STAFF).accountId();
    long accounts = count("SELECT count(*) FROM user_account");
    Session accommodation = sessions.staff("not-admin-acc", RoleCode.ACCOMMODATION_STAFF);
    Session manager =
        sessions.staff("not-admin-hm", RoleCode.HOUSING_MANAGER, RoleCode.FINANCE_STAFF);
    Session student = sessions.student("not-admin-student");
    accounts += 3;
    String email = "refused-" + UUID.randomUUID() + "@example.test";

    for (Session caller : List.of(accommodation, manager, student)) {
      assertThat(create(caller, "Refused", email, List.of("FINANCE_STAFF")).getStatus())
          .isEqualTo(403);
      assertThat(changeRoles(caller, target, List.of("ACCOMMODATION_STAFF"), REASON).getStatus())
          .isEqualTo(403);
      for (String action : List.of("deactivate", "reactivate", "password-reset")) {
        assertThat(action(caller, target, action, REASON).getStatus()).as(action).isEqualTo(403);
      }
      assertThat(directory(caller, "").getStatus()).isEqualTo(403);
    }
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("fullName", "Anonymous");
    body.put("email", email);
    body.put("roles", List.of("FINANCE_STAFF"));
    assertThat(
            mvc.perform(
                    post("/api/staff-accounts")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(body)))
                .andReturn()
                .getResponse()
                .getStatus())
        .isEqualTo(401);
    assertThat(
            mvc.perform(
                    put("/api/staff-accounts/" + target + "/roles")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roles\":[\"ACCOMMODATION_STAFF\"],\"reason\":\"x\"}"))
                .andReturn()
                .getResponse()
                .getStatus())
        .isEqualTo(401);
    for (String action : List.of("deactivate", "reactivate", "password-reset")) {
      assertThat(
              mvc.perform(
                      post("/api/accounts/" + target + "/" + action)
                          .with(csrf())
                          .contentType(MediaType.APPLICATION_JSON)
                          .content("{\"reason\":\"x\"}"))
                  .andReturn()
                  .getResponse()
                  .getStatus())
          .as(action)
          .isEqualTo(401);
    }
    assertThat(mvc.perform(get("/api/staff-accounts")).andReturn().getResponse().getStatus())
        .isEqualTo(401);

    assertThat(count("SELECT count(*) FROM user_account")).isEqualTo(accounts);
    assertThat(roles(target)).containsExactly("FINANCE_STAFF");
    assertThat(
            jdbc.queryForObject(
                "SELECT is_active FROM user_account WHERE id = ?", Boolean.class, target))
        .isTrue();
    assertThat(mail.sent()).isEmpty();
  }

  @Test
  @Tag("AC-S2-F12-002-04")
  @Tag("AC-S2-F12-012-02")
  @Tag("BR-AUTH-63")
  @Tag("BR-AUTH-65")
  @Tag("BR-AUTH-66")
  void theOnlyActiveAdministratorKeepsTheRoleButMayChangeItsOtherRoles() throws Exception {
    retireOtherAdministrators(admin.accountId());

    MockHttpServletResponse refused =
        changeRoles(admin, admin.accountId(), List.of("FINANCE_STAFF"), "Step down");

    assertThat(refused.getStatus()).as(refused.getContentAsString()).isEqualTo(409);
    assertThat(error(refused).get("code").asText()).isEqualTo("LAST_ADMINISTRATOR");
    assertThat(roles(admin.accountId())).containsExactly("SYSTEM_ADMINISTRATOR");
    assertThat(activeAdministrators()).isEqualTo(1);
    assertThat(
            count(
                "SELECT count(*) FROM audit_event WHERE event_type = 'ACCOUNT_ROLES_CHANGED'"
                    + " AND outcome = 'REJECTED' AND target_id = '"
                    + admin.accountId()
                    + "'"))
        .isEqualTo(1);
    // AC-S2-F12-012-02: the refused change leaves only its REJECTED entry, no SUCCESS one.
    assertThat(
            count(
                "SELECT count(*) FROM audit_event WHERE event_type = 'ACCOUNT_ROLES_CHANGED'"
                    + " AND outcome = 'SUCCESS' AND target_id = '"
                    + admin.accountId()
                    + "'"))
        .isZero();

    // BR-AUTH-66: a change of its own roles that keeps the constraints is applied.
    MockHttpServletResponse kept =
        changeRoles(
            admin,
            admin.accountId(),
            List.of("SYSTEM_ADMINISTRATOR", "FINANCE_STAFF"),
            "Also handles finance");
    assertThat(kept.getStatus()).as(kept.getContentAsString()).isEqualTo(200);
    assertThat(roles(admin.accountId())).containsExactly("FINANCE_STAFF", "SYSTEM_ADMINISTRATOR");
    assertThat(activeAdministrators()).isEqualTo(1);
  }

  @Test
  @Tag("AC-S2-F12-002-04")
  @Tag("BR-AUTH-63")
  @Tag("BR-AUTH-67")
  void aRoleRemovalRacingTheOtherAdministratorsDeactivationLeavesOneActiveAdministrator()
      throws Exception {
    for (int run = 0; run < 5; run++) {
      Session first = sessions.staff("admin-c", RoleCode.SYSTEM_ADMINISTRATOR);
      Session second = sessions.staff("admin-d", RoleCode.SYSTEM_ADMINISTRATOR);
      retireOtherAdministrators(first.accountId(), second.accountId());
      AtomicReference<MockHttpServletResponse> demoted = new AtomicReference<>();
      AtomicReference<MockHttpServletResponse> deactivated = new AtomicReference<>();

      Race.run(
          () ->
              demoted.set(
                  call(() ->
                      changeRoles(
                          first, first.accountId(), List.of("FINANCE_STAFF"), "Step down"))),
          () ->
              deactivated.set(
                  call(() -> action(first, second.accountId(), "deactivate", "Leaves"))));

      assertThat(
              List.of(demoted.get().getStatus(), deactivated.get().getStatus()).stream()
                  .filter(status -> status == 200)
                  .count())
          .as("run %d: %s / %s", run, demoted.get().getStatus(), deactivated.get().getStatus())
          .isLessThanOrEqualTo(1);
      assertThat(activeAdministrators()).as("run %d", run).isEqualTo(1);
    }
  }

  /** Deactivates every Active System Administrator except {@code keep}. */
  private void retireOtherAdministrators(UUID... keep) {
    List<UUID> kept = List.of(keep);
    for (UUID id :
        jdbc.queryForList(
            "SELECT u.id FROM user_account u JOIN account_role r ON r.account_id = u.id"
                + " WHERE r.role_code = 'SYSTEM_ADMINISTRATOR' AND u.is_active",
            UUID.class)) {
      if (!kept.contains(id)) {
        jdbc.update(
            "UPDATE user_account SET is_active = false, deactivated_at = now() WHERE id = ?", id);
      }
    }
  }

  private long activeAdministrators() {
    return count(
        "SELECT count(*) FROM account_role r JOIN user_account u ON u.id = r.account_id"
            + " WHERE r.role_code = 'SYSTEM_ADMINISTRATOR' AND u.is_active");
  }

  private String classification(UUID account) {
    return jdbc.queryForObject(
        "SELECT classification FROM user_account WHERE id = ?", String.class, account);
  }

  /** Waits until another session waits for a lock, at most five seconds. */
  private void awaitLockWaiter() throws InterruptedException {
    long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
    while (System.nanoTime() < deadline) {
      Long waiters =
          jdbc.queryForObject(
              "SELECT count(*) FROM pg_stat_activity"
                  + " WHERE wait_event_type = 'Lock' AND pid <> pg_backend_pid()",
              Long.class);
      if (waiters != null && waiters > 0) {
        return;
      }
      Thread.sleep(20);
    }
    throw new AssertionError("no session waited for a lock");
  }

  private static void awaitQuietly(CountDownLatch latch) {
    try {
      latch.await(5, TimeUnit.SECONDS);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }

  private MockHttpServletResponse create(
      Session as, String fullName, String email, List<String> roles) throws Exception {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("fullName", fullName);
    body.put("email", email);
    body.put("roles", roles);
    return mvc.perform(
            post("/api/staff-accounts")
                .with(csrf())
                .cookie(as.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body)))
        .andReturn()
        .getResponse();
  }

  private MockHttpServletResponse changeRoles(
      Session as, UUID target, List<String> roles, String reason) throws Exception {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("roles", roles);
    body.put("reason", reason);
    return mvc.perform(
            put("/api/staff-accounts/" + target + "/roles")
                .with(csrf())
                .cookie(as.cookie())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body)))
        .andReturn()
        .getResponse();
  }

  private MockHttpServletResponse directory(Session as, String query) throws Exception {
    MockHttpServletRequestBuilder request = get("/api/staff-accounts").cookie(as.cookie());
    for (String pair : query.split("&")) {
      if (!pair.isEmpty()) {
        String[] kv = pair.split("=", 2);
        request.param(kv[0], URLDecoder.decode(kv[1], StandardCharsets.UTF_8));
      }
    }
    return mvc.perform(request).andReturn().getResponse();
  }

  private List<String> names(MockHttpServletResponse response) throws Exception {
    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(200);
    List<String> names = new ArrayList<>();
    data(response).get("items").forEach(item -> names.add(item.get("fullName").asText()));
    return names;
  }

  private List<String> roles(UUID account) {
    return jdbc.queryForList(
        "SELECT role_code FROM account_role WHERE account_id = ? ORDER BY role_code",
        String.class,
        account);
  }

  private long openSessions(UUID account) {
    return count(
        "SELECT count(*) FROM dms_session WHERE account_id = '"
            + account
            + "' AND revoked_at IS NULL");
  }

  private long count(String sql) {
    return jdbc.queryForObject(sql, Long.class);
  }

  private boolean signsIn(String email, String password) {
    try {
      signIn.signIn(email, password);
      return true;
    } catch (RuntimeException refused) {
      return false;
    }
  }

  private static <T> T call(java.util.concurrent.Callable<T> request) {
    try {
      return request.call();
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }
}
