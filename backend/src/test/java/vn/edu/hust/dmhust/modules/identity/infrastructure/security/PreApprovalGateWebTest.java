package vn.edu.hust.dmhust.modules.identity.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import jakarta.servlet.http.Cookie;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import vn.edu.hust.dmhust.modules.identity.api.MeController;
import vn.edu.hust.dmhust.modules.identity.application.account.ManageAccountHandler;
import vn.edu.hust.dmhust.modules.identity.application.account.ReadAccountHandler;
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.application.session.ReadSessionHandler;
import vn.edu.hust.dmhust.modules.identity.contract.Classification;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.RoleCode;
import vn.edu.hust.dmhust.modules.identity.contract.StudentAccessGate;
import vn.edu.hust.dmhust.modules.identity.contract.StudentAccessGate.ProfileGateState;
import vn.edu.hust.dmhust.modules.student.api.MeStudentProfileController;
import vn.edu.hust.dmhust.modules.student.application.correctionrequest.ManageCorrectionRequestHandler;
import vn.edu.hust.dmhust.modules.student.application.correctionrequest.ReadCorrectionRequestHandler;
import vn.edu.hust.dmhust.modules.student.application.studentprofile.ManageStudentProfileHandler;
import vn.edu.hust.dmhust.modules.student.application.studentprofile.ReadStudentProfileHandler;
import vn.edu.hust.dmhust.platform.security.PlatformSecurityConfig;
import vn.edu.hust.dmhust.platform.time.TimeConfig;
import vn.edu.hust.dmhust.support.TestKeys;
import vn.edu.hust.probe.OpenProbeController;

/**
 * DEC BQ-29c through the real security chain with the student module's gate: a Student whose
 * profile is not approved reaches only the allowlist; Staff are never gated; an operation added
 * later is denied until it is listed.
 */
@WebMvcTest(
    controllers = {MeController.class, MeStudentProfileController.class, OpenProbeController.class},
    properties = {
      "DMS_JWT_SIGNING_KEY=" + TestKeys.JWT_SIGNING_KEY,
      "DMS_RATE_LIMIT_KEY=" + TestKeys.JWT_SIGNING_KEY
    })
@Import({
  PlatformSecurityConfig.class,
  IdentitySecurityConfig.class,
  TimeConfig.class,
  SecurityContextIdentityQueries.class,
  OpenProbeController.class
})
class PreApprovalGateWebTest {

  private static final String GATED = "\"code\":\"PROFILE_NOT_APPROVED\"";

  @Autowired MockMvc mvc;
  @Autowired DmsJwtCodec codec;

  @MockitoBean ManageSessionHandler manageSessions;
  @MockitoBean ReadSessionHandler readSessions;
  @MockitoBean StudentAccessGate gate;
  @MockitoBean ReadAccountHandler readAccounts;
  @MockitoBean ManageAccountHandler manageAccounts;
  @MockitoBean ReadStudentProfileHandler readProfile;
  @MockitoBean ManageStudentProfileHandler manageProfile;
  @MockitoBean ReadCorrectionRequestHandler readCorrectionRequests;
  @MockitoBean ManageCorrectionRequestHandler manageCorrectionRequests;

  @Test
  @Tag("AC-S1-F02-013-01")
  void aStudentNotApprovedReachesOnlyTheAllowlist() throws Exception {
    for (ProfileGateState state :
        List.of(
            ProfileGateState.NOT_SUBMITTED, ProfileGateState.PENDING, ProfileGateState.REJECTED)) {
      Cookie cookie = signedIn(Classification.STUDENT, RoleCode.STUDENT, state);

      MockHttpServletResponse outside = perform(get("/api/closed"), cookie);
      assertThat(outside.getStatus()).as(state.name()).isEqualTo(403);
      assertThat(outside.getContentAsString()).contains(GATED);

      for (MockHttpServletRequestBuilder allowed :
          List.of(
              get("/api/me"),
              get("/api/me/student-profile"),
              put("/api/me/student-profile")
                  .with(csrf())
                  .contentType(MediaType.APPLICATION_JSON)
                  .content("{\"studentId\":\"20210001\",\"fullName\":\"A\"}"),
              post("/api/me/password").with(csrf()),
              post("/api/auth/logout").with(csrf()),
              get("/api/auth/csrf"))) {
        MockHttpServletResponse response = perform(allowed, cookie);
        assertThat(response.getContentAsString()).as(state + " " + allowed).doesNotContain(GATED);
        assertThat(response.getStatus()).isNotEqualTo(403);
      }
    }
  }

  @Test
  @Tag("AC-S1-F02-013-05")
  void anApprovedStudentPassesOnTheNextRequest() throws Exception {
    Cookie cookie = signedIn(Classification.STUDENT, RoleCode.STUDENT, ProfileGateState.PENDING);
    assertThat(perform(get("/api/closed"), cookie).getStatus()).isEqualTo(403);
    when(gate.stateFor(any())).thenReturn(ProfileGateState.APPROVED);
    assertThat(perform(get("/api/closed"), cookie).getStatus()).isEqualTo(200);
  }

  @Test
  @Tag("AC-S1-F02-013-10")
  void staffAreNeverGated() throws Exception {
    Cookie cookie =
        signedIn(Classification.STAFF, RoleCode.HOUSING_MANAGER, ProfileGateState.NOT_SUBMITTED);
    assertThat(perform(get("/api/closed"), cookie).getStatus()).isEqualTo(200);
  }

  @Test
  @Tag("AC-S1-F02-013-01")
  void anUnlistedOperationIsDeniedByDefault() throws Exception {
    Cookie cookie = signedIn(Classification.STUDENT, RoleCode.STUDENT, ProfileGateState.PENDING);
    for (String path : List.of("/api/rooms", "/api/me/home", "/api/me/x")) {
      assertThat(perform(get(path), cookie).getContentAsString()).as(path).contains(GATED);
    }
  }

  private Cookie signedIn(Classification classification, RoleCode role, ProfileGateState state) {
    UUID account = UUID.randomUUID();
    UUID session = UUID.randomUUID();
    when(manageSessions.authenticate(any(), any()))
        .thenReturn(
            Optional.of(new CurrentAccount(account, session, classification, Set.of(role), false)));
    when(gate.stateFor(any())).thenReturn(state);
    return new Cookie(AuthCookies.ACCESS, codec.encode(account, session));
  }

  private MockHttpServletResponse perform(MockHttpServletRequestBuilder request, Cookie cookie)
      throws Exception {
    return mvc.perform(request.cookie(cookie)).andReturn().getResponse();
  }
}
