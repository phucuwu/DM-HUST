package vn.edu.hust.dmhust.platform.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import vn.edu.hust.dmhust.support.PostgresIT;
import vn.edu.hust.fixtures.FixtureConfig;
import vn.edu.hust.fixtures.FixtureSecurity;

/**
 * S1-F04 research R3 step 2, decision D-3: a JSON field that the request type does not declare is
 * refused with 400 {@code VALIDATION_FAILED} naming the field, never silently ignored. This is what
 * catches a misspelled forbidden field such as {@code bed_capacity} (AC-S1-F04-006-04).
 */
@AutoConfigureMockMvc
@Import(FixtureConfig.class)
class UnknownFieldRejectionIT extends PostgresIT {

  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;
  @Autowired JdbcTemplate jdbc;

  @Test
  @Tag("AC-S1-F04-006-04")
  @Tag("BR-RM-39")
  void anUndeclaredFieldIs400NamingTheFieldAndNothingIsStored() throws Exception {
    String name = "unknown-field-" + UUID.randomUUID();
    MockHttpServletResponse response =
        mvc.perform(
                post("/api/fixtures/items")
                    .with(FixtureSecurity.testUser())
                    .with(csrf())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"name\":\"" + name + "\",\"bed_capacity\":9}"))
            .andReturn()
            .getResponse();

    assertThat(response.getStatus()).isEqualTo(400);
    JsonNode error = json.readTree(response.getContentAsString()).get("error");
    assertThat(error.get("code").asText()).isEqualTo("VALIDATION_FAILED");
    assertThat(error.get("details")).hasSize(1);
    assertThat(error.get("details").get(0).get("field").asText()).isEqualTo("bed_capacity");
    assertThat(error.get("details").get(0).get("code").asText()).isEqualTo("UNKNOWN_FIELD");
    assertThat(response.getContentAsString()).doesNotContain("Unrecognized", "jackson", "class ");
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM fixture_item WHERE name = ?", Long.class, name))
        .isZero();
  }

  @Test
  @Tag("AC-S1-F04-006-04")
  @Tag("BR-RM-39")
  void aDeclaredBodyIsStillAccepted() throws Exception {
    MockHttpServletResponse response =
        mvc.perform(
                post("/api/fixtures/items")
                    .with(FixtureSecurity.testUser())
                    .with(csrf())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"name\":\"declared-" + UUID.randomUUID() + "\"}"))
            .andReturn()
            .getResponse();

    assertThat(response.getStatus()).isEqualTo(201);
  }
}
