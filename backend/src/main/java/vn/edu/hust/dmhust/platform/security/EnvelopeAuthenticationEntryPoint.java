package vn.edu.hust.dmhust.platform.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;

/** 401 {@code AUTH_REQUIRED} in the error envelope (contracts/platform-http.md, SD-06). */
// TRACE: US-S1-F01-008 AC-S1-F01-008-02 AC-S1-F01-008-04
public final class EnvelopeAuthenticationEntryPoint implements AuthenticationEntryPoint {

  private final ObjectMapper mapper;

  public EnvelopeAuthenticationEntryPoint(ObjectMapper mapper) {
    this.mapper = mapper;
  }

  @Override
  // TRACE: US-S1-F02-005 AC-S1-F02-005-07
  public void commence(
      HttpServletRequest request, HttpServletResponse response, AuthenticationException exception)
      throws IOException {
    EnvelopeWriter.write(
        mapper,
        response,
        HttpServletResponse.SC_UNAUTHORIZED,
        "AUTH_REQUIRED",
        "Authentication is required.");
  }
}
