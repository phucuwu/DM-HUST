package vn.edu.hust.dmhust.modules.occupancy.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.file.Path;
import java.time.Instant;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
import vn.edu.hust.dmhust.modules.occupancy.OccupancyTestDatabase;
import vn.edu.hust.dmhust.support.OpenApiContractSupport;
import vn.edu.hust.dmhust.support.TestSessions;

/**
 * Validates that the live SpringDoc OpenAPI document and runtime HTTP responses for occupancy
 * conform to {@code specs/005-occupancy-read-access/contracts/occupancy-api.yaml}.
 */
@SpringBootTest(properties = {"dms.occupancy.synthetic=true", "dms.docs.public=true"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OccupancyContractConformanceIT {

  private static final String PREFIX = "/api/occupancy";

  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;
  @Autowired JdbcTemplate jdbc;
  @Autowired ManageSessionHandler signIn;
  @Autowired DmsJwtCodec codec;

  private JsonNode contract;
  private JsonNode liveOccupancyDocs;

  @DynamicPropertySource
  static void database(DynamicPropertyRegistry r) {
    var ds = OccupancyTestDatabase.DATA;
    r.add("DB_URL", ds::getUrl);
    r.add("DB_USERNAME", ds::getUsername);
    r.add("DB_PASSWORD", ds::getPassword);
  }

  @BeforeAll
  static void fixture() {
    OccupancyTestDatabase.loadFixture();
  }

  @BeforeEach
  void loadDocs() throws Exception {
    Path contractPath =
        OpenApiContractSupport.repoPath(
            "specs", "005-occupancy-read-access", "contracts", "occupancy-api.yaml");
    contract = OpenApiContractSupport.loadYaml(json, contractPath);
    JsonNode fullDocs = OpenApiContractSupport.fetchApiDocs(mvc, json);
    liveOccupancyDocs =
        OpenApiContractSupport.retainPaths(fullDocs, path -> path.startsWith(PREFIX));
  }

  @Test
  void liveOpenApiMatchesOccupancyYamlOperationsParametersAndResponses() {
    assertThat(OpenApiContractSupport.operations(liveOccupancyDocs))
        .isEqualTo(OpenApiContractSupport.operations(contract));
    assertThat(OpenApiContractSupport.parameters(liveOccupancyDocs))
        .isEqualTo(OpenApiContractSupport.parameters(contract));
    assertThat(OpenApiContractSupport.responseCodes(liveOccupancyDocs))
        .isEqualTo(OpenApiContractSupport.responseCodes(contract));
    assertThat(liveOccupancyDocs.at("/components/schemas/ApiResponse/properties").propertyNames())
        .contains("success", "data", "message");
  }

  @Test
  void liveOccupancyResponsesConformToYamlSchemas() throws Exception {
    var sessions = new TestSessions(jdbc, signIn, codec);
    var manager = sessions.staff("occ-conformance-mgr", RoleCode.HOUSING_MANAGER);
    var finance = sessions.staff("occ-conformance-fin", RoleCode.FINANCE_STAFF);

    // 401 and 403 error envelope checks
    String unauthBody =
        mvc.perform(get("/api/occupancy"))
            .andExpect(status().isUnauthorized())
            .andReturn()
            .getResponse()
            .getContentAsString();
    assertErrorEnvelope(json.readTree(unauthBody));

    String forbiddenBody =
        mvc.perform(get("/api/occupancy").cookie(finance.cookie()))
            .andExpect(status().isForbidden())
            .andReturn()
            .getResponse()
            .getContentAsString();
    assertErrorEnvelope(json.readTree(forbiddenBody));

    // GET /api/occupancy 200 conformance against occupancy-api.yaml schema
    String snapshotRaw =
        mvc.perform(get("/api/occupancy").cookie(manager.cookie()))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
    JsonNode snapshot = json.readTree(snapshotRaw);
    assertEnvelopeFields(snapshot);

    JsonNode data = snapshot.get("data");
    assertHasRequired(data, Set.of("reference", "source", "rooms", "buildings"));
    Instant.parse(data.get("reference").asText());
    assertThat(data.get("source").asText()).isIn("SYNTHETIC_DEV_ONLY", "UNAVAILABLE");
    assertThat(data.get("rooms").isArray()).isTrue();
    assertThat(data.get("buildings").isArray()).isTrue();
    assertThat(data.get("buildings")).isNotEmpty();

    Set<String> buildingRequired = requiredProps("Building");
    for (JsonNode b : data.get("buildings")) {
      assertHasRequired(b, buildingRequired);
      assertThat(b.get("building").isTextual()).isTrue();
    }

    Set<String> roomRequired = requiredProps("Room");
    assertThat(data.get("rooms")).isNotEmpty();
    for (JsonNode r : data.get("rooms")) {
      assertHasRequired(r, roomRequired);
      assertThat(r.get("building").isTextual()).isTrue();
      assertThat(r.get("floor").isIntegralNumber()).isTrue();
      assertThat(r.get("roomNumber").isTextual()).isTrue();
      assertThat(r.get("roomStatus").isTextual()).isTrue();
    }

    // GET /api/occupancy/rent-history 200 conformance
    String rentRaw =
        mvc.perform(get("/api/occupancy/rent-history").cookie(manager.cookie()))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
    JsonNode rentDoc = json.readTree(rentRaw);
    assertEnvelopeFields(rentDoc);
    JsonNode rentData = rentDoc.get("data");
    assertHasRequired(rentData, Set.of("source", "entries"));
    assertThat(rentData.get("source").asText()).isIn("SYNTHETIC_DEV_ONLY", "UNAVAILABLE");
    assertThat(rentData.get("entries")).isNotEmpty();
    for (JsonNode entry : rentData.get("entries")) {
      assertHasRequired(
          entry,
          Set.of("building", "floor", "roomNumber", "roomType", "effectiveFrom", "monthlyRentVnd"));
      Instant.parse(entry.get("effectiveFrom").asText());
      assertThat(entry.get("floor").isIntegralNumber()).isTrue();
      assertThat(entry.get("monthlyRentVnd").isNumber()).isTrue();
    }

    // GET /api/occupancy/capacity-history 200 conformance
    String capRaw =
        mvc.perform(get("/api/occupancy/capacity-history").cookie(manager.cookie()))
            .andExpect(status().isOk())
            .andReturn()
            .getResponse()
            .getContentAsString();
    JsonNode capDoc = json.readTree(capRaw);
    assertEnvelopeFields(capDoc);
    JsonNode capData = capDoc.get("data");
    assertHasRequired(capData, Set.of("source", "entries"));
    assertThat(capData.get("source").asText()).isIn("SYNTHETIC_DEV_ONLY", "UNAVAILABLE");
    assertThat(capData.get("entries")).isNotEmpty();
    for (JsonNode entry : capData.get("entries")) {
      assertHasRequired(
          entry, Set.of("building", "floor", "roomNumber", "roomType", "effectiveFrom", "beds"));
      Instant.parse(entry.get("effectiveFrom").asText());
      assertThat(entry.get("floor").isIntegralNumber()).isTrue();
      assertThat(entry.get("beds").isIntegralNumber()).isTrue();
    }
  }

  private Set<String> requiredProps(String schemaName) {
    Set<String> required = new TreeSet<>();
    collectRequired(contract.at("/components/schemas/" + schemaName), required);
    return required;
  }

  private void collectRequired(JsonNode schema, Set<String> out) {
    JsonNode resolved = OpenApiContractSupport.resolveSchema(contract, schema);
    resolved.path("required").forEach(n -> out.add(n.asText()));
    resolved.path("allOf").forEach(part -> collectRequired(part, out));
  }

  private static void assertEnvelopeFields(JsonNode body) {
    assertHasRequired(body, Set.of("success", "data", "message"));
    assertThat(body.get("success").isBoolean()).isTrue();
    assertThat(body.get("success").asBoolean()).isTrue();
  }

  private static void assertErrorEnvelope(JsonNode body) {
    assertThat(body.get("success").asBoolean()).isFalse();
    assertThat(body.get("data").isNull()).isTrue();
    assertThat(body.at("/error/code").asText()).isNotBlank();
    assertThat(body.at("/error/message").asText()).isNotBlank();
  }

  private static void assertHasRequired(JsonNode node, Set<String> required) {
    assertThat(node.isObject()).isTrue();
    for (String field : required) {
      assertThat(node.has(field)).as("missing required field: " + field).isTrue();
    }
  }
}
