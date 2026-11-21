package vn.edu.hust.dmhust.platform.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.RequestBuilder;
import vn.edu.hust.dmhust.support.PostgresIT;
import vn.edu.hust.fixtures.FixtureConfig;
import vn.edu.hust.fixtures.FixtureSecurity;

/** AC-S1-F01-003-02: one envelope for every ordinary JSON success and error. */
@AutoConfigureMockMvc
@Import(FixtureConfig.class)
class EnvelopeIT extends PostgresIT {

  private static final String SENTINEL_PASSWORD = "Envelope-Sentinel-Pa55-77d1";

  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;

  @Test
  @Tag("AC-S1-F01-003-02")
  void successBodiesUseTheSuccessEnvelope() throws Exception {
    JsonNode created =
        body(
            post("/api/fixtures/items")
                .with(FixtureSecurity.testUser())
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"envelope-" + UUID.randomUUID() + "\"}"),
            201);
    assertSuccessEnvelope(created);
    assertThat(created.get("data").get("id").asText()).isNotBlank();
    assertThat(created.get("message").asText()).isEqualTo("Created.");

    JsonNode fetched =
        body(
            get("/api/fixtures/items/" + created.get("data").get("id").asText())
                .with(FixtureSecurity.testUser()),
            200);
    assertSuccessEnvelope(fetched);
    assertThat(fetched.get("message").isNull()).isTrue();

    JsonNode page = body(get("/api/fixtures/items").with(FixtureSecurity.testUser()), 200);
    assertSuccessEnvelope(page);
    assertThat(page.get("data").fieldNames())
        .toIterable()
        .containsExactly("items", "page", "size", "totalElements", "totalPages");
  }

  @Test
  @Tag("AC-S1-F01-003-02")
  void errorBodiesUseTheErrorEnvelope() throws Exception {
    assertErrorEnvelope(
        body(get("/api/fixtures/items/" + UUID.randomUUID()).with(FixtureSecurity.testUser()), 404),
        "NOT_FOUND");
    assertErrorEnvelope(body(get("/api/fixtures/items"), 401), "AUTH_REQUIRED");
  }

  @Test
  @Tag("AC-S1-F01-003-02")
  void validationErrorsListEachField() throws Exception {
    JsonNode error =
        body(
            post("/api/fixtures/items")
                .with(FixtureSecurity.testUser())
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\":\"\"}"),
            400);
    assertErrorEnvelope(error, "VALIDATION_FAILED");
    JsonNode details = error.get("error").get("details");
    assertThat(details).hasSize(1);
    assertThat(details.get(0).fieldNames())
        .toIterable()
        .containsExactly("field", "code", "message");
    assertThat(details.get(0).get("field").asText()).isEqualTo("name");
    assertThat(details.get(0).get("code").asText()).isEqualTo("NOT_BLANK");
    assertThat(details.get(0).get("message").asText()).isNotBlank();
  }

  @Test
  @Tag("AC-S1-F01-003-02")
  void anInternalErrorRevealsNothing() throws Exception {
    String leaky =
        "SELECT password FROM account WHERE token = 'Bearer eyJabc' -- " + SENTINEL_PASSWORD;
    MockHttpServletResponse response =
        mvc.perform(
                get("/api/fixtures/items/boom")
                    .param("message", leaky)
                    .with(FixtureSecurity.testUser()))
            .andReturn()
            .getResponse();

    assertThat(response.getStatus()).isEqualTo(500);
    String raw = response.getContentAsString();
    assertErrorEnvelope(json.readTree(raw), "INTERNAL_ERROR");
    assertThat(raw)
        .doesNotContain("Exception")
        .doesNotContain("at vn.")
        .doesNotContain("SELECT")
        .doesNotContain("Bearer")
        .doesNotContain(SENTINEL_PASSWORD)
        .doesNotContain("fixture");
  }

  private JsonNode body(RequestBuilder request, int status) throws Exception {
    MockHttpServletResponse response = mvc.perform(request).andReturn().getResponse();
    assertThat(response.getStatus()).isEqualTo(status);
    assertThat(response.getContentType()).startsWith(MediaType.APPLICATION_JSON_VALUE);
    return json.readTree(response.getContentAsString());
  }

  private static void assertSuccessEnvelope(JsonNode body) {
    assertThat(body.fieldNames()).toIterable().containsExactly("success", "data", "message");
    assertThat(body.get("success").asBoolean()).isTrue();
  }

  static void assertErrorEnvelope(JsonNode body, String code) {
    assertThat(body.fieldNames()).toIterable().containsExactly("success", "data", "error");
    assertThat(body.get("success").asBoolean()).isFalse();
    assertThat(body.get("data").isNull()).isTrue();
    assertThat(body.get("error").fieldNames())
        .toIterable()
        .containsExactly("code", "message", "details");
    assertThat(body.get("error").get("code").asText()).isEqualTo(code);
    assertThat(body.get("error").get("message").asText()).isNotBlank();
    assertThat(body.get("error").get("details").isArray()).isTrue();
  }
}
