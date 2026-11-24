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
import vn.edu.hust.dmhust.platform.web.ApiErrorResponse;

/**
 * The forced password change (DEC BQ-27c; AC-S1-F02-011-07). While an account's password is
 * temporary (bootstrap or administrator reset), only {@code changePassword} and {@code logout}
 * pass; every other operation is 403 {@code PASSWORD_CHANGE_REQUIRED}.
 *
 * <p>{@code [ENG]} {@code getCsrfToken} also passes: it changes nothing, and without it a user
 * whose CSRF cookie is gone could neither change the password nor log out.
 */
// TRACE: US-S1-F02-011 AC-S1-F02-011-07
public final class ForcedPasswordChangeFilter extends OncePerRequestFilter {

  static final Set<String> ALLOWED =
      Set.of("POST /api/me/password", "POST /api/auth/logout", "GET /api/auth/csrf");

  private final ObjectMapper mapper;
  private final Set<String> publicOperations;

  /**
   * {@code publicOperations} ({@code METHOD path}) are the public endpoints; {@code [ENG]} they
   * pass, as for the pre-approval gate, because they do not act as the signed-in account.
   */
  // TRACE: US-S1-F02-011 AC-S1-F02-011-07
  public ForcedPasswordChangeFilter(ObjectMapper mapper, Set<String> publicOperations) {
    this.mapper = mapper;
    this.publicOperations = Set.copyOf(publicOperations);
  }

  @Override
  protected void doFilterInternal(
      HttpServletRequest request, HttpServletResponse response, FilterChain chain)
      throws ServletException, IOException {
    Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
    if (authentication instanceof DmsAuthentication dms
        && dms.account().mustChangePassword()
        && !ALLOWED.contains(request.getMethod() + " " + path(request))
        && !publicOperations.contains(request.getMethod() + " " + path(request))) {
      IdentityErrorCode code = IdentityErrorCode.PASSWORD_CHANGE_REQUIRED;
      response.setStatus(IdentityHttpErrors.status(code).value());
      response.setContentType(MediaType.APPLICATION_JSON_VALUE);
      response.setCharacterEncoding("UTF-8");
      mapper.writeValue(
          response.getOutputStream(), ApiErrorResponse.of(code.name(), code.message()));
      return;
    }
    chain.doFilter(request, response);
  }

  private static String path(HttpServletRequest request) {
    String path = request.getRequestURI().substring(request.getContextPath().length());
    return path.endsWith("/") && path.length() > 1 ? path.substring(0, path.length() - 1) : path;
  }
}
