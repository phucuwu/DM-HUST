package vn.edu.hust.dmhust.modules.identity.infrastructure.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Set;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import vn.edu.hust.dmhust.modules.identity.api.IdentityHttpErrors;
import vn.edu.hust.dmhust.modules.identity.application.error.IdentityErrorCode;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.StudentAccessGate;
import vn.edu.hust.dmhust.modules.identity.contract.StudentAccessGate.ProfileGateState;
import vn.edu.hust.dmhust.modules.identity.domain.Classification;
import vn.edu.hust.dmhust.platform.web.ApiErrorResponse;

/**
 * The pre-approval gate (research B6; AC-S1-F02-013-01). A Student-classified account whose profile
 * is not APPROVED may call only {@code getMe}, {@code getOwnStudentProfile}, {@code
 * getOwnProfileHistory}, {@code submitOwnStudentProfile}, {@code changePassword}, {@code logout}
 * and {@code getCsrfToken}; reading one's own history is part of viewing one's own profile ({@code
 * 11-approval-record.md} R-1, S1-F02 T100). Anything else is 403 {@code PROFILE_NOT_APPROVED}. The
 * list is an allowlist, so an endpoint added later is blocked until it is listed. Without a {@link
 * StudentAccessGate} the filter fails closed: every Student is treated as not approved.
 */
// TRACE: US-S1-F02-013 AC-S1-F02-013-01
public final class PreApprovalAllowlistFilter extends OncePerRequestFilter {

  static final Set<String> ALLOWED =
      Set.of(
          "GET /api/me",
          "GET /api/me/student-profile",
          "GET /api/me/student-profile/history",
          "PUT /api/me/student-profile",
          "POST /api/me/password",
          "POST /api/auth/logout",
          "GET /api/auth/csrf");

  private final StudentAccessGate gate;
  private final ObjectMapper mapper;
  private final Set<String> publicOperations;

  /** {@code gate} may be null: then no Student passes beyond the allowlist. */
  // TRACE: US-S1-F02-013 AC-S1-F02-013-01
  public PreApprovalAllowlistFilter(StudentAccessGate gate, ObjectMapper mapper) {
    this(gate, mapper, Set.of());
  }

  /**
   * {@code publicOperations} ({@code METHOD path}) are the public endpoints, such as sign-in and
   * refresh. {@code [ENG]} They pass too: they do not act as the signed-in account, and gating them
   * would stop a waiting student who still holds an access cookie from refreshing or signing in.
   */
  public PreApprovalAllowlistFilter(
      StudentAccessGate gate, ObjectMapper mapper, Set<String> publicOperations) {
    this.gate = gate;
    this.mapper = mapper;
    this.publicOperations = Set.copyOf(publicOperations);
  }

  @Override
  // TRACE: US-S1-F02-013 AC-S1-F02-013-10
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication instanceof DmsAuthentication dms
        && dms.account().classification() == Classification.STUDENT
        && !approved(dms.account())
        && !allowed(request.getMethod() + " " + path(request))) {
      IdentityErrorCode code = IdentityErrorCode.PROFILE_NOT_APPROVED;
      response.setStatus(IdentityHttpErrors.status(code).value());
      response.setContentType(MediaType.APPLICATION_JSON_VALUE);
      response.setCharacterEncoding("UTF-8");
      mapper.writeValue(
          response.getOutputStream(), ApiErrorResponse.of(code.name(), code.message()));
      return;
    }
    chain.doFilter(request, response);
  }

  private boolean allowed(String operation) {
    return ALLOWED.contains(operation) || publicOperations.contains(operation);
  }

  private boolean approved(CurrentAccount account) {
    return gate != null && gate.stateFor(account.accountId()) == ProfileGateState.APPROVED;
  }

  private static String path(HttpServletRequest request) {
    String path = request.getRequestURI().substring(request.getContextPath().length());
    return path.endsWith("/") && path.length() > 1 ? path.substring(0, path.length() - 1) : path;
  }
}
