package vn.edu.hust.dmhust.modules.identity.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.student.StudentApiIT;
import vn.edu.hust.dmhust.modules.student.StudentFixtures;
import vn.edu.hust.dmhust.support.IdentityFixtures;
import vn.edu.hust.dmhust.support.TestSessions;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/** S1-F03 T033, T034, T036: archive (deactivation) and reactivation (US-S1-F03-004). */
class AccountControllerIT extends StudentApiIT {

  private MockHttpServletResponse change(String action, UUID account, Session as) throws Exception {
    // S2-F12 slice S4: these actions need a reason (AC-S2-F12-003-01).
    return post(
        "/api/accounts/" + account + "/" + action,
        as,
        java.util.Map.of("reason", "Synthetic test reason"));
  }

  private List<String> roles(UUID account) {
    return jdbc.queryForList(
        "SELECT role_code FROM account_role WHERE account_id = ? ORDER BY role_code",
        String.class,
        account);
  }

  @Test
  @Tag("AC-S1-F03-004-01")
  @Tag("BR-AUTH-25")
  @Tag("BR-AUTH-26")
  @Tag("BR-AUTH-27")
  @Tag("BR-AUTH-28")
  @Tag("BR-AUTH-69")
  @Tag("BR-AUTH-70")
  void archivingEndsTheSessionRefusesSignInAndKeepsRolesProfileAndHistory() throws Exception {
    Session student = fx.approved("archive-me");
    UUID id = student.accountId();
    String email = emailOf(id);
    Map<String, Object> profile = studentRow(id);
    long history = audits("PROFILE_SUBMITTED", id);
    assertThat(get("/api/me", student).getStatus()).isEqualTo(200);

    MockHttpServletResponse response = change("deactivate", id, fx.administrator());

    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(200);
    JsonNode result = data(response);
    assertThat(result.get("accountStatus").asText()).isEqualTo("INACTIVE");
    assertThat(result.get("changed").asBoolean()).isTrue();
    assertThat(get("/api/me", student).getStatus()).as("the very next call").isEqualTo(401);
    Throwable signIn = catchThrowable(() -> this.signIn.signIn(email, TestSessions.PASSWORD));
    assertThat(signIn).isNotNull();
    assertThat(roles(id)).containsExactly("STUDENT");
    assertThat(studentRow(id)).isEqualTo(profile);
    assertThat(audits("PROFILE_SUBMITTED", id)).isEqualTo(history);
    assertThat(audits("ACCOUNT_DEACTIVATED", id)).isEqualTo(1);
  }

  @Test
  @Tag("AC-S1-F03-004-02")
  @Tag("BR-AUTH-25")
  void archivingAnInactiveAccountAgainChangesNothing() throws Exception {
    Session student = fx.approved("archive-twice");
    UUID id = student.accountId();
    assertThat(change("deactivate", id, fx.administrator()).getStatus()).isEqualTo(200);

    MockHttpServletResponse again = change("deactivate", id, fx.administrator());

    assertThat(again.getStatus()).isEqualTo(200);
    assertThat(data(again).get("changed").asBoolean()).isFalse();
    assertThat(data(again).get("accountStatus").asText()).isEqualTo("INACTIVE");
    assertThat(audits("ACCOUNT_DEACTIVATED", id)).isEqualTo(1);
  }

  @Test
  @Tag("AC-S1-F03-004-03")
  @Tag("BR-AUTH-36")
  @Tag("BR-AUTH-37")
  @Tag("BR-AUTH-38")
  @Tag("BR-AUTH-39")
  @Tag("BR-AUTH-40")
  void reactivationRestoresTheAccountWithItsRolesAndProfileAndOpensNoSession() throws Exception {
    Session student = fx.approved("reactivate-me");
    UUID id = student.accountId();
    change("deactivate", id, fx.administrator());
    Map<String, Object> profile = studentRow(id);
    Long sessions =
        jdbc.queryForObject(
            "SELECT count(*) FROM dms_session WHERE account_id = ?", Long.class, id);

    MockHttpServletResponse response = change("reactivate", id, fx.administrator());

    assertThat(response.getStatus()).isEqualTo(200);
    assertThat(data(response).get("accountStatus").asText()).isEqualTo("ACTIVE");
    assertThat(data(response).get("changed").asBoolean()).isTrue();
    assertThat(roles(id)).containsExactly("STUDENT");
    assertThat(studentRow(id)).isEqualTo(profile);
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM dms_session WHERE account_id = ?", Long.class, id))
        .as("no session created")
        .isEqualTo(sessions);
    assertThat(get("/api/me", student).getStatus()).as("old session stays revoked").isEqualTo(401);
    assertThat(signIn.signIn(emailOf(id), TestSessions.PASSWORD).accountId()).isEqualTo(id);
    assertThat(audits("ACCOUNT_REACTIVATED", id)).isEqualTo(1);

    MockHttpServletResponse again = change("reactivate", id, fx.administrator());
    assertThat(data(again).get("changed").asBoolean()).isFalse();
    assertThat(audits("ACCOUNT_REACTIVATED", id)).isEqualTo(1);
  }

  @Test
  @Tag("AC-S1-F03-004-07")
  @Tag("BR-AUTH-28")
  @Tag("BR-AUTH-70")
  @Tag("BR-AUTH-142")
  @Tag("BR-AUTH-144")
  void anArchivedStudentKeepsItsEmailAndStudentIdReserved() throws Exception {
    Session archived = fx.approved("reserved");
    UUID id = archived.accountId();
    change("deactivate", id, fx.administrator());
    Map<String, Object> profile = studentRow(id);

    MockHttpServletResponse register =
        post(
            "/api/auth/register",
            null,
            Map.of("email", emailOf(id).toUpperCase(), "password", "another long passphrase"));
    assertThat(register.getStatus()).isEqualTo(409);
    assertThat(code(register)).isEqualTo("EMAIL_ALREADY_USED");

    Session other = fx.unsubmitted("reserved-other");
    Map<String, Object> sameId = StudentFixtures.profile("Someone Else");
    sameId.put("studentId", profile.get("student_id"));
    MockHttpServletResponse submit = put("/api/me/student-profile", other, sameId);
    assertThat(submit.getStatus()).isEqualTo(409);
    assertThat(code(submit)).isEqualTo("STUDENT_ID_TAKEN");
    assertThat(studentRow(id)).isEqualTo(profile);
  }

  @Test
  @Tag("AC-S1-F03-004-03")
  void anEmailCorrectedWhileInactiveSignsInAfterReactivation() throws Exception {
    Session student = fx.approved("corrected-inactive");
    UUID id = student.accountId();
    change("deactivate", id, fx.administrator());
    String fresh = IdentityFixtures.email("after-reactivation");
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("version", fx.version(id));
    body.put("email", fresh);
    assertThat(patch("/api/students/" + id, fx.administrator(), body).getStatus()).isEqualTo(200);

    change("reactivate", id, fx.administrator());

    assertThat(signIn.signIn(fresh, TestSessions.PASSWORD).accountId()).isEqualTo(id);
  }

  @Test
  @Tag("AC-S1-F03-004-04")
  @Tag("BR-AUTH-25")
  @Tag("BR-AUTH-36")
  void everyoneButASystemAdministratorIsForbiddenToArchiveOrReactivate() throws Exception {
    Session target = fx.approved("not-yours");
    UUID id = target.accountId();
    for (Session caller :
        List.of(
            fx.manager(),
            fx.staff(RoleCode.ACCOMMODATION_STAFF),
            fx.staff(RoleCode.FINANCE_STAFF),
            fx.staff(RoleCode.MAINTENANCE_STAFF),
            fx.approved("other-student"))) {
      for (String action : List.of("deactivate", "reactivate")) {
        MockHttpServletResponse response = change(action, id, caller);
        assertThat(response.getStatus()).as(action).isEqualTo(403);
        assertThat(code(response)).isEqualTo("FORBIDDEN");
      }
    }
    assertThat(
            jdbc.queryForObject(
                "SELECT is_active FROM account_directory WHERE account_id = ?", Boolean.class, id))
        .isTrue();
    assertThat(change("deactivate", UUID.randomUUID(), fx.administrator()).getStatus())
        .isEqualTo(404);
  }

  @Test
  @Tag("AC-S1-F03-004-08")
  void aPendingProfileLeavesTheReviewQueueWhileArchivedAndReturnsUnchanged() throws Exception {
    Session pending = fx.pending("queue-archived");
    UUID id = pending.accountId();
    Map<String, Object> profile = studentRow(id);
    assertThat(queued(id)).isTrue();

    change("deactivate", id, fx.administrator());
    assertThat(queued(id)).isFalse();

    change("reactivate", id, fx.administrator());
    assertThat(queued(id)).isTrue();
    assertThat(studentRow(id)).isEqualTo(profile);
  }

  private boolean queued(UUID account) throws Exception {
    for (int page = 0; ; page++) {
      JsonNode data =
          data(get("/api/student-profiles?status=PENDING&size=100&page=" + page, fx.reviewer()));
      for (JsonNode item : data.get("items")) {
        if (item.get("accountId").asText().equals(account.toString())) {
          return true;
        }
      }
      if (page + 1 >= data.get("totalPages").asInt()) {
        return false;
      }
    }
  }
}
