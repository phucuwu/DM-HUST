package vn.edu.hust.dmhust.platform.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletResponse;

class EnvelopeWriterTest {

  private final ObjectMapper mapper = new ObjectMapper().findAndRegisterModules();

  @Test
  void writesStatusContentTypeAndErrorEnvelope() throws Exception {
    MockHttpServletResponse response = new MockHttpServletResponse();

    EnvelopeWriter.write(mapper, response, 403, "PASSWORD_CHANGE_REQUIRED", "Change password.");

    assertThat(response.getStatus()).isEqualTo(403);
    assertThat(response.getContentType()).startsWith("application/json");
    assertThat(response.getCharacterEncoding()).isEqualTo("UTF-8");
    JsonNode body = mapper.readTree(response.getContentAsString());
    assertThat(body.get("success").asBoolean()).isFalse();
    assertThat(body.get("error").get("code").asText()).isEqualTo("PASSWORD_CHANGE_REQUIRED");
    assertThat(body.get("error").get("message").asText()).isEqualTo("Change password.");
  }
}
