package vn.edu.hust.dmhust.platform.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import vn.edu.hust.dmhust.support.PostgresIT;
import vn.edu.hust.fixtures.FixtureSecurity;

/**
 * AC-S1-F01-003-06 and 003-07: the packaged service, booted under {@code local} <b>without</b> the
 * test fixtures, documents no operation, answers every {@code /api} path with 404, and marks no
 * envelope field PROVISIONAL (every field was agreed, contracts/platform-http.md).
 */
@AutoConfigureMockMvc
@ActiveProfiles("local")
class OpenApiContentIT extends PostgresIT {

  private static final List<String> ENVELOPE_SCHEMAS =
      List.of("ApiResponse", "ApiErrorResponse", "ApiError", "FieldError", "PageResponse");

  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;

  @Test
  @Tag("AC-S1-F01-003-06")
  void thePackagedServiceDocumentsNoOperation() throws Exception {
    JsonNode doc = apiDocs();
    assertThat(doc.get("paths").isObject()).isTrue();
    assertThat(doc.get("paths").size()).isZero();
  }

  @Test
  @Tag("AC-S1-F01-003-06")
  void anAuthenticatedCallToAnyApiPathIs404InTheEnvelope() throws Exception {
    for (String path : List.of("/api/anything", "/api/students", "/api/fixtures/items")) {
      MockHttpServletResponse response =
          mvc.perform(get(path).with(FixtureSecurity.testUser())).andReturn().getResponse();
      assertThat(response.getStatus()).as(path).isEqualTo(404);
      EnvelopeIT.assertErrorEnvelope(json.readTree(response.getContentAsString()), "NOT_FOUND");
    }
  }

  @Test
  @Tag("AC-S1-F01-003-07")
  void theEnvelopeSchemasAreDocumentedAndNoneIsProvisional() throws Exception {
    JsonNode schemas = apiDocs().path("components").path("schemas");
    for (String name : ENVELOPE_SCHEMAS) {
      assertThat(schemas.has(name)).as(name).isTrue();
      assertThat(schemas.get(name).path("description").asText()).as(name).isNotBlank();
    }
    List<String> descriptions = new ArrayList<>();
    collectDescriptions(schemas, descriptions);
    assertThat(descriptions).isNotEmpty().noneMatch(d -> d.toUpperCase().contains("PROVISIONAL"));
  }

  private JsonNode apiDocs() throws Exception {
    MockHttpServletResponse response = mvc.perform(get("/v3/api-docs")).andReturn().getResponse();
    assertThat(response.getStatus()).isEqualTo(200);
    return json.readTree(response.getContentAsString());
  }

  private static void collectDescriptions(JsonNode node, List<String> out) {
    if (node.isObject()) {
      for (var e : node.properties()) {
        if (e.getKey().equals("description") && e.getValue().isTextual()) {
          out.add(e.getValue().asText());
        } else {
          collectDescriptions(e.getValue(), out);
        }
      }
    } else if (node.isArray()) {
      node.forEach(child -> collectDescriptions(child, out));
    }
  }
}
