package vn.edu.hust.dmhust.platform.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import vn.edu.hust.dmhust.support.PostgresIT;
import vn.edu.hust.fixtures.FixtureConfig;
import vn.edu.hust.fixtures.FixtureSecurity;

/**
 * AC-S1-F01-003-03: the fixed status mapping, plus the approved 405 and 415 (deviation D-4). Every
 * response of this class is recorded, and none may be 422.
 */
@AutoConfigureMockMvc
@Import(FixtureConfig.class)
class StatusMappingIT extends PostgresIT {

  private static final String ITEMS = "/api/fixtures/items";

  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;

  private final List<Integer> statuses = new ArrayList<>();

  @AfterEach
  void neverUnprocessableEntity() {
    assertThat(statuses).isNotEmpty().doesNotContain(422);
  }

  @Test
  @Tag("AC-S1-F01-003-03")
  void malformedJsonIsAValidationFailure() throws Exception {
    expect(
        asUser(post(ITEMS)).contentType(MediaType.APPLICATION_JSON).content("{\"name\":"),
        400,
        "VALIDATION_FAILED");
  }

  @Test
  @Tag("AC-S1-F01-003-03")
  void aParameterOfTheWrongTypeIsAValidationFailure() throws Exception {
    JsonNode error = expect(asUser(get(ITEMS + "/not-a-uuid")), 400, "VALIDATION_FAILED");
    assertThat(error.get("error").get("details").get(0).get("field").asText()).isEqualTo("id");
  }

  @Test
  @Tag("AC-S1-F01-003-03")
  void invalidInputIsNever422() throws Exception {
    expect(asUser(post(ITEMS + "/unprocessable")), 400, "VALIDATION_FAILED");
  }

  @Test
  @Tag("AC-S1-F01-003-03")
  void anInvalidMethodParameterIsAValidationFailure() throws Exception {
    JsonNode error = expect(asUser(get(ITEMS + "/positive?quantity=-1")), 400, "VALIDATION_FAILED");
    assertThat(error.get("error").get("details").get(0).get("field").asText())
        .isEqualTo("quantity");
  }

  @Test
  @Tag("AC-S1-F01-003-03")
  void aBrokenReturnValueContractIsAServerError() throws Exception {
    JsonNode error = expect(asUser(get(ITEMS + "/broken-contract")), 500, "INTERNAL_ERROR");
    assertThat(error.get("error").get("details")).isEmpty();
  }

  @Test
  @Tag("AC-S1-F01-003-03")
  void unauthenticatedIs401() throws Exception {
    expect(get(ITEMS), 401, "AUTH_REQUIRED");
  }

  @Test
  @Tag("AC-S1-F01-003-03")
  void forbiddenIs403() throws Exception {
    expect(asUser(get(ITEMS + "/forbidden")), 403, "FORBIDDEN");
  }

  @Test
  @Tag("AC-S1-F01-003-03")
  void missingResourceAndUnknownRouteAre404() throws Exception {
    expect(asUser(get(ITEMS + "/" + UUID.randomUUID())), 404, "NOT_FOUND");
    expect(asUser(get("/api/no-such-route")), 404, "NOT_FOUND");
  }

  @Test
  @Tag("AC-S1-F01-003-03")
  void aBusinessConflictIs409WithTheModuleCode() throws Exception {
    String body = "{\"name\":\"conflict-" + UUID.randomUUID() + "\"}";
    expect(asUser(post(ITEMS)).contentType(MediaType.APPLICATION_JSON).content(body), 201, null);
    expect(
        asUser(post(ITEMS)).contentType(MediaType.APPLICATION_JSON).content(body),
        409,
        "FIXTURE_NAME_TAKEN");
  }

  @Test
  @Tag("AC-S1-F01-003-03")
  void wrongMethodIs405() throws Exception {
    expect(asUser(delete(ITEMS)), 405, "METHOD_NOT_ALLOWED");
  }

  @Test
  @Tag("AC-S1-F01-003-03")
  void wrongContentTypeIs415() throws Exception {
    expect(
        asUser(post(ITEMS)).contentType(MediaType.TEXT_PLAIN).content("name=x"),
        415,
        "UNSUPPORTED_MEDIA_TYPE");
  }

  private static MockHttpServletRequestBuilder asUser(MockHttpServletRequestBuilder request) {
    return request.with(FixtureSecurity.testUser()).with(csrf());
  }

  /** Performs the request, checks its status, and for an error its envelope and code. */
  private JsonNode expect(MockHttpServletRequestBuilder request, int status, String code)
      throws Exception {
    MockHttpServletResponse response = mvc.perform(request).andReturn().getResponse();
    statuses.add(response.getStatus());
    assertThat(response.getStatus()).isEqualTo(status);
    JsonNode body = json.readTree(response.getContentAsString());
    if (code != null) {
      EnvelopeIT.assertErrorEnvelope(body, code);
    }
    return body;
  }
}
