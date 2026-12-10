package vn.edu.hust.dmhust.platform.security;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.MediaType;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.platform.web.ApiErrorResponse;

/** Writes an error envelope straight to the response, as the security filters must. */
public final class EnvelopeWriter {

  private EnvelopeWriter() {}

  public static void write(
      ObjectMapper mapper, HttpServletResponse response, int status, String code, String message)
      throws IOException {
    response.setStatus(status);
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    response.setCharacterEncoding("UTF-8");
    mapper.writeValue(response.getOutputStream(), ApiErrorResponse.of(code, message));
  }

  /**
   * The serialized envelope of a fixed error, for a filter that answers it often and keeps no
   * mapper (SpotBugs EI_EXPOSE_REP2).
   */
  public static byte[] body(ObjectMapper mapper, String code, String message) {
    return mapper.writeValueAsBytes(ApiErrorResponse.of(code, message));
  }

  /** Writes a body made by {@link #body}. */
  public static void write(HttpServletResponse response, int status, byte[] body)
      throws IOException {
    response.setStatus(status);
    response.setContentType(MediaType.APPLICATION_JSON_VALUE);
    response.setCharacterEncoding("UTF-8");
    response.getOutputStream().write(body);
  }
}
