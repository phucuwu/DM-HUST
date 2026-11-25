package vn.edu.hust.dmhust.platform.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.MediaType;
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
}
