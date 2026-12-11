package vn.edu.hust.dmhust.modules.student.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpServletResponse;
import vn.edu.hust.dmhust.modules.identity.contract.AccountLifecycle;
import vn.edu.hust.dmhust.modules.student.StudentApiIT;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.support.IdentityFixtures;
import vn.edu.hust.dmhust.support.TestSessions;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/** S1-F03 T020: email corrections through identity's {@code correctEmail} (US-S1-F03-002). */
class CorrectEmailIT extends StudentApiIT {

  @Autowired AccountLifecycle lifecycle;

  private MockHttpServletResponse correctEmail(UUID account, String email) throws Exception {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("version", fx.version(account));
    body.put("email", email);
    return patch("/api/students/" + account, fx.administrator(), body);
  }

  @Test
  @Tag("AC-S1-F03-002-06")
  @Tag("BR-AUTH-143")
  @Tag("BR-AUTH-144")
  @Tag("BR-AUTH-146")
  void anEmailAnotherAccountUsesInAnyCaseIsRefusedEvenWhenThatAccountIsInactive() throws Exception {
    Session a = fx.approved("email-a");
    Session b = fx.approved("email-b");
    String bEmail = emailOf(b.accountId());
    lifecycle.deactivate(fx.administrator().accountId(), b.accountId(), "Synthetic test reason");
    String aEmail = emailOf(a.accountId());
    long aVersion = fx.version(a.accountId());

    MockHttpServletResponse response =
        correctEmail(a.accountId(), "  " + bEmail.toUpperCase() + " ");

    assertThat(response.getStatus()).isEqualTo(409);
    assertThat(code(response)).isEqualTo("EMAIL_ALREADY_USED");
    assertThat(emailOf(a.accountId())).isEqualTo(aEmail);
    assertThat(emailOf(b.accountId())).isEqualTo(bEmail);
    assertThat(fx.version(a.accountId())).isEqualTo(aVersion);
    assertThat(audits("PROFILE_CORRECTED", a.accountId())).isZero();
  }

  @Test
  @Tag("AC-S1-F03-002-11")
  void afterACorrectionTheNewEmailSignsInTheOldDoesNotAndSessionsAndPasswordStay()
      throws Exception {
    Session student = fx.approved("recover");
    String old = emailOf(student.accountId());
    String fresh = IdentityFixtures.email("recovered");

    MockHttpServletResponse response = correctEmail(student.accountId(), fresh);

    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(200);
    assertThat(data(response).get("email").asText()).isEqualTo(fresh);
    assertThat(signIn.signIn(fresh, TestSessions.PASSWORD).accountId())
        .isEqualTo(student.accountId());
    Throwable oldEmail = catchThrowable(() -> signIn.signIn(old, TestSessions.PASSWORD));
    assertThat(oldEmail)
        .isInstanceOfSatisfying(
            DomainException.class,
            failure -> assertThat(failure.code()).isEqualTo("AUTH_INVALID_CREDENTIALS"));
    assertThat(get("/api/me", student).getStatus()).as("existing session kept").isEqualTo(200);
    assertThat(audits("PROFILE_CORRECTED", student.accountId())).isEqualTo(1);
  }

  @Test
  @Tag("AC-S1-F03-002-06")
  void aChangeOfLetterCaseOnTheSameAccountIsAccepted() throws Exception {
    Session student = fx.approved("case");
    String email = emailOf(student.accountId());

    MockHttpServletResponse response = correctEmail(student.accountId(), email.toUpperCase());

    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(200);
    assertThat(emailOf(student.accountId())).isEqualTo(email.toUpperCase());
  }

  @Test
  @Tag("AC-S1-F03-002-06")
  void aMalformedEmailIsRefused() throws Exception {
    Session student = fx.approved("malformed");
    MockHttpServletResponse response = correctEmail(student.accountId(), "not-an-email");
    assertThat(response.getStatus()).isEqualTo(400);
    assertThat(response.getContentAsString()).contains("\"field\":\"email\"");
  }
}
