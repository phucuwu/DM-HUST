package vn.edu.hust.dmhust.modules.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import jakarta.servlet.http.Cookie;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import vn.edu.hust.dmhust.modules.identity.contract.AccountLifecycle;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.AuthCookies;
import vn.edu.hust.dmhust.modules.student.StudentApiIT;
import vn.edu.hust.dmhust.modules.student.StudentFixtures;
import vn.edu.hust.dmhust.support.IdentityFixtures;
import vn.edu.hust.dmhust.support.TestSessions;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/** Full impostor-email release through registration, review, correction and account lifecycle. */
class ImpostorEmailRecoveryIT extends StudentApiIT {
  @Autowired AccountLifecycle lifecycle;

  @Test
  @Tag("AC-S1-F02-010-07")
  @Tag("BR-AUTH-143")
  @Tag("BR-AUTH-144")
  void correctedAndDeactivatedImpostorReleasesEmailForTheRealOwner() throws Exception {
    String claimed = IdentityFixtures.email("claimed");
    var impostorRegistration = register(claimed);
    assertThat(impostorRegistration.getStatus()).isEqualTo(201);
    UUID impostorId = UUID.fromString(data(impostorRegistration).get("accountId").asText());
    var login = signIn.signIn(claimed, TestSessions.PASSWORD);
    Session impostor =
        new Session(
            login.accountId(),
            login.sessionId(),
            new Cookie(AuthCookies.ACCESS, codec.encode(login.accountId(), login.sessionId())));
    var profile = StudentFixtures.profile("Impostor");
    assertThat(put("/api/me/student-profile", impostor, profile).getStatus()).isEqualTo(200);
    fx.review(impostorId, "reject", "Claimed email belongs to another student");
    // S1-F03 permits administrator correction only after a profile has been approved.
    assertThat(put("/api/me/student-profile", impostor, profile).getStatus()).isEqualTo(200);
    fx.review(impostorId, "approve", null);

    String replacement = IdentityFixtures.email("impostor-corrected");
    var corrected =
        patch(
            "/api/students/" + impostorId,
            fx.administrator(),
            Map.of("version", fx.version(impostorId), "email", replacement));
    assertThat(corrected.getStatus()).as(corrected.getContentAsString()).isEqualTo(200);
    assertThat(emailOf(impostorId)).isEqualTo(replacement);
    assertThat(
            lifecycle.deactivate(
                fx.administrator().accountId(), impostorId, "Synthetic test reason"))
        .isTrue();

    var ownerRegistration = register(claimed);
    assertThat(ownerRegistration.getStatus())
        .as(ownerRegistration.getContentAsString())
        .isEqualTo(201);
    UUID ownerId = UUID.fromString(data(ownerRegistration).get("accountId").asText());
    assertThat(ownerId).isNotEqualTo(impostorId);
    assertThat(emailOf(ownerId)).isEqualTo(claimed);
    assertThat(audits("ACCOUNT_REGISTERED", impostorId)).isEqualTo(1);
    assertThat(audits("PROFILE_REJECTED", impostorId)).isEqualTo(1);
    assertThat(audits("PROFILE_CORRECTED", impostorId)).isEqualTo(1);
    assertThat(audits("ACCOUNT_DEACTIVATED", impostorId)).isEqualTo(1);
    assertThat(audits("ACCOUNT_REGISTERED", ownerId)).isEqualTo(1);
  }

  private org.springframework.mock.web.MockHttpServletResponse register(String email)
      throws Exception {
    return mvc.perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(
                    "/api/auth/register")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    json.writeValueAsString(
                        Map.of("email", email, "password", TestSessions.PASSWORD))))
        .andReturn()
        .getResponse();
  }
}
