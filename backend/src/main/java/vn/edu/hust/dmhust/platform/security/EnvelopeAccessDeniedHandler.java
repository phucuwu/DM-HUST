package vn.edu.hust.dmhust.platform.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.csrf.CsrfException;

/**
 * 403 in the error envelope: {@code CSRF_INVALID} for a missing or invalid CSRF token, {@code
 * FORBIDDEN} otherwise (contracts/platform-http.md, SD-06).
 */
// TRACE: US-S1-F01-008 AC-S1-F01-008-06
public final class EnvelopeAccessDeniedHandler implements AccessDeniedHandler {

  private final ObjectMapper mapper;

  public EnvelopeAccessDeniedHandler(ObjectMapper mapper) {
    this.mapper = mapper;
  }

  @Override
  // TRACE: US-S1-F02-005 AC-S1-F02-005-07
  public void handle(
      HttpServletRequest request, HttpServletResponse response, AccessDeniedException exception)
      throws IOException {
    if (exception instanceof CsrfException) {
      EnvelopeWriter.write(
          mapper,
          response,
          HttpServletResponse.SC_FORBIDDEN,
          "CSRF_INVALID",
          "The CSRF token is missing or invalid.");
    } else {
      EnvelopeWriter.write(
          mapper,
          response,
          HttpServletResponse.SC_FORBIDDEN,
          "FORBIDDEN",
          "You do not have permission to perform this action.");
    }
  }
}
