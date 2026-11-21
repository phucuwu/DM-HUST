package vn.edu.hust.dmhust.platform.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.function.Supplier;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.csrf.CsrfTokenRequestHandler;
import org.springframework.security.web.csrf.XorCsrfTokenRequestAttributeHandler;

/**
 * CSRF for a single-page application (SD-05; Spring Security 6.5 has no {@code csrf.spa()}). The
 * SPA reads the {@code XSRF-TOKEN} cookie and sends its raw value in {@code X-XSRF-TOKEN}; values
 * rendered by the server keep BREACH protection.
 */
// TRACE: US-S1-F01-008 AC-S1-F01-008-06
final class SpaCsrfTokenRequestHandler implements CsrfTokenRequestHandler {

  private final CsrfTokenRequestHandler plain = new CsrfTokenRequestAttributeHandler();
  private final CsrfTokenRequestHandler xor = new XorCsrfTokenRequestAttributeHandler();

  @Override
  public void handle(
      HttpServletRequest request, HttpServletResponse response, Supplier<CsrfToken> csrfToken) {
    xor.handle(request, response, csrfToken);
    // Load the token so the cookie is written on every response.
    csrfToken.get();
  }

  @Override
  public String resolveCsrfTokenValue(HttpServletRequest request, CsrfToken csrfToken) {
    String header = request.getHeader(csrfToken.getHeaderName());
    return (header != null && !header.isBlank() ? plain : xor)
        .resolveCsrfTokenValue(request, csrfToken);
  }
}
