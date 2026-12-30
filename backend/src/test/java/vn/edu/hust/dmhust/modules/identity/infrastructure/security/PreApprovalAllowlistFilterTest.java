package vn.edu.hust.dmhust.modules.identity.infrastructure.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.identity.contract.Classification;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.RoleCode;
import vn.edu.hust.dmhust.modules.identity.contract.StudentAccessGate;
import vn.edu.hust.dmhust.modules.identity.contract.StudentAccessGate.ProfileGateState;

/**
 * Research B6: a Student whose profile is not APPROVED may call only seven operations (the own
 * history added by 11-approval-record.md R-1); everything else is 403 {@code PROFILE_NOT_APPROVED}.
 * Without a gate the filter fails closed.
 */
class PreApprovalAllowlistFilterTest {

  private static final List<String[]> ALLOWED =
      List.of(
          new String[] {"GET", "/api/me"},
          new String[] {"GET", "/api/me/student-profile"},
          new String[] {"GET", "/api/me/student-profile/history"},
          new String[] {"PUT", "/api/me/student-profile"},
          new String[] {"POST", "/api/me/password"},
          new String[] {"POST", "/api/auth/logout"},
          new String[] {"GET", "/api/auth/csrf"});

  @AfterEach
  void clear() {
    SecurityContextHolder.clearContext();
  }

  @Test
  @Tag("AC-S1-F02-013-01")
  void aStudentAwaitingApprovalReachesOnlyTheSevenAllowedOperations() throws Exception {
    for (ProfileGateState state :
        List.of(
            ProfileGateState.NOT_SUBMITTED, ProfileGateState.PENDING, ProfileGateState.REJECTED)) {
      PreApprovalAllowlistFilter filter = filter(account -> state);
      signIn(Classification.STUDENT, RoleCode.STUDENT);
      for (String[] allowed : ALLOWED) {
        assertThat(passes(filter, allowed[0], allowed[1])).as(state + " " + allowed[1]).isTrue();
      }
      assertThat(passes(filter, "GET", "/api/student-profiles")).isFalse();
      assertThat(passes(filter, "DELETE", "/api/me")).as("only the declared method").isFalse();
      assertThat(passes(filter, "GET", "/api/me/home")).as("home needs approval").isFalse();
      assertThat(passes(filter, "POST", "/api/me/student-profile/correction-requests"))
          .as("correction requests need approval")
          .isFalse();
      assertThat(passes(filter, "GET", "/api/anything-new"))
          .as("new endpoints fail closed")
          .isFalse();
    }
  }

  @Test
  @Tag("AC-S1-F02-013-01")
  void aRefusalIsProfileNotApprovedInTheEnvelope() throws Exception {
    PreApprovalAllowlistFilter filter = filter(account -> ProfileGateState.PENDING);
    signIn(Classification.STUDENT, RoleCode.STUDENT);
    MockHttpServletResponse response = new MockHttpServletResponse();
    filter.doFilter(request("GET", "/api/student-profiles"), response, (req, res) -> {});
    assertThat(response.getStatus()).isEqualTo(403);
    assertThat(response.getContentAsString())
        .contains("\"code\":\"PROFILE_NOT_APPROVED\"")
        .contains("\"success\":false");
  }

  @Test
  @Tag("AC-S1-F02-013-01")
  void anApprovedStudentStaffAndAnonymousRequestsPass() throws Exception {
    PreApprovalAllowlistFilter approved = filter(account -> ProfileGateState.APPROVED);
    signIn(Classification.STUDENT, RoleCode.STUDENT);
    assertThat(passes(approved, "GET", "/api/student-profiles")).isTrue();

    PreApprovalAllowlistFilter pending = filter(account -> ProfileGateState.PENDING);
    signIn(Classification.STAFF, RoleCode.HOUSING_MANAGER);
    assertThat(passes(pending, "GET", "/api/student-profiles")).as("staff").isTrue();

    SecurityContextHolder.clearContext();
    assertThat(passes(pending, "GET", "/api/student-profiles"))
        .as("anonymous: authorization decides later")
        .isTrue();
  }

  @Test
  @Tag("AC-S1-F02-013-01")
  void withoutAGateEveryStudentIsTreatedAsNotApproved() throws Exception {
    PreApprovalAllowlistFilter noGate = filter(null);
    signIn(Classification.STUDENT, RoleCode.STUDENT);
    assertThat(passes(noGate, "GET", "/api/student-profiles")).isFalse();
    assertThat(passes(noGate, "GET", "/api/me")).isTrue();
  }

  @Test
  @Tag("AC-S1-F02-013-01")
  void thePublicAuthEndpointsAlsoPassBecauseTheyDoNotActAsTheAccount() throws Exception {
    PreApprovalAllowlistFilter filter =
        new PreApprovalAllowlistFilter(
            account -> ProfileGateState.PENDING,
            new ObjectMapper(),
            Set.of("POST /api/auth/refresh", "POST /api/auth/login"));
    signIn(Classification.STUDENT, RoleCode.STUDENT);
    assertThat(passes(filter, "POST", "/api/auth/refresh")).isTrue();
    assertThat(passes(filter, "POST", "/api/auth/login")).isTrue();
    assertThat(passes(filter, "GET", "/api/student-profiles")).isFalse();
  }

  @Test
  @Tag("AC-S1-F02-013-01")
  void allowlistedAndPublicOperationsNeverQueryTheStudentGate() throws Exception {
    StudentAccessGate gate = org.mockito.Mockito.mock(StudentAccessGate.class);
    org.mockito.Mockito.when(gate.stateFor(org.mockito.ArgumentMatchers.any()))
        .thenReturn(ProfileGateState.PENDING);
    PreApprovalAllowlistFilter filter =
        new PreApprovalAllowlistFilter(
            gate, new ObjectMapper(), Set.of("POST /api/auth/refresh", "POST /api/auth/login"));
    signIn(Classification.STUDENT, RoleCode.STUDENT);

    for (String[] allowed : ALLOWED) {
      assertThat(passes(filter, allowed[0], allowed[1])).as(allowed[0] + " " + allowed[1]).isTrue();
    }
    assertThat(passes(filter, "POST", "/api/auth/refresh")).isTrue();
    assertThat(passes(filter, "POST", "/api/auth/login")).isTrue();
    org.mockito.Mockito.verifyNoInteractions(gate);

    assertThat(passes(filter, "GET", "/api/me/home")).isFalse();
    org.mockito.Mockito.verify(gate).stateFor(org.mockito.ArgumentMatchers.any());
  }

  private static PreApprovalAllowlistFilter filter(StudentAccessGate gate) {
    return new PreApprovalAllowlistFilter(gate, new ObjectMapper());
  }

  private static void signIn(Classification classification, RoleCode role) {
    CurrentAccount account =
        new CurrentAccount(
            UUID.randomUUID(), UUID.randomUUID(), classification, Set.of(role), false);
    SecurityContextHolder.getContext().setAuthentication(new DmsAuthentication(account));
  }

  private static boolean passes(PreApprovalAllowlistFilter filter, String method, String path)
      throws Exception {
    AtomicBoolean reached = new AtomicBoolean();
    MockHttpServletResponse response = new MockHttpServletResponse();
    filter.doFilter(request(method, path), response, (req, res) -> reached.set(true));
    return reached.get();
  }

  private static MockHttpServletRequest request(String method, String path) {
    MockHttpServletRequest request = new MockHttpServletRequest(method, path);
    request.setServletPath(path);
    return request;
  }
}
