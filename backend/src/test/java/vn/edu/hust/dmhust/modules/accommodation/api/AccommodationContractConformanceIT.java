package vn.edu.hust.dmhust.modules.accommodation.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;
import vn.edu.hust.dmhust.modules.accommodation.support.AccommodationWebIT;
import vn.edu.hust.dmhust.support.OpenApiContractSupport;

/**
 * S2-F14 T033, T072: the live OpenAPI document of S-1 to S-4, T-1 and T-2 matches {@code
 * specs/014-s2-allocation-residency/contracts/accommodation-api.yaml}. Operations marked {@code
 * x-status: BLOCKED} are not implemented and are ignored.
 */
@TestPropertySource(properties = "dms.docs.public=true")
class AccommodationContractConformanceIT extends AccommodationWebIT {

  private static final Set<String> CREATING =
      Set.of(
          "POST /api/me/room-assignments/{assignmentId}/cancellation-requests",
          "POST /api/room-assignments",
          "POST /api/room-assignments/{assignmentId}/transfer",
          "POST /api/residency-events/{eventId}/corrections",
          "POST /api/residency-events/{eventId}/reversal");

  private JsonNode contract;
  private JsonNode live;

  @BeforeEach
  void loadDocs() throws Exception {
    Path path =
        OpenApiContractSupport.repoPath(
            "specs", "014-s2-allocation-residency", "contracts", "accommodation-api.yaml");
    contract = implementedOnly(OpenApiContractSupport.loadYaml(json, path));
    live =
        OpenApiContractSupport.retainPaths(
            OpenApiContractSupport.fetchApiDocs(mvc, json),
            p ->
                p.startsWith("/api/me/room-assignments")
                    || p.startsWith("/api/me/cancellation-requests")
                    || p.startsWith("/api/allocation-candidates")
                    || p.startsWith("/api/room-assignments")
                    || p.startsWith("/api/cancellation-requests")
                    || p.startsWith("/api/no-show-review")
                    || p.startsWith("/api/overstay-conflicts")
                    || p.startsWith("/api/enrollment-review")
                    || p.startsWith("/api/residency-events")
                    || p.startsWith("/api/clearance"));
  }

  @Test
  void operationsAndIdsMatch() {
    assertThat(OpenApiContractSupport.operations(live))
        .isEqualTo(OpenApiContractSupport.operations(contract));
  }

  @Test
  void pathAndQueryParametersMatch() {
    assertThat(OpenApiContractSupport.queryAndPathParameters(live))
        .isEqualTo(OpenApiContractSupport.queryAndPathParameters(contract));
  }

  @Test
  void statusCodesMatch() {
    assertThat(OpenApiContractSupport.responseCodes(live))
        .isEqualTo(OpenApiContractSupport.responseCodes(contract));
  }

  @Test
  void successPayloadsCarryTheRequiredFields() {
    Map<String, Set<String>> expected = new TreeMap<>();
    Map<String, Set<String>> actual = new TreeMap<>();
    OpenApiContractSupport.eachOperation(
        contract,
        (key, op) -> {
          String status = CREATING.contains(key) ? "201" : "200";
          JsonNode schema = OpenApiContractSupport.responseDataSchema(contract, key, status);
          expected.put(key, OpenApiContractSupport.requiredProperties(contract, schema));
          JsonNode liveSchema = OpenApiContractSupport.responseDataSchema(live, key, status);
          actual.put(key, OpenApiContractSupport.schemaProperties(live, liveSchema));
        });
    expected.forEach((key, required) -> assertThat(actual.get(key)).as(key).containsAll(required));
  }

  /** The contract without the operations marked {@code x-status: BLOCKED}. */
  private static JsonNode implementedOnly(JsonNode doc) {
    ObjectNode copy = (ObjectNode) doc.deepCopy();
    ObjectNode paths = (ObjectNode) copy.get("paths");
    for (String path : paths.propertyNames().stream().toList()) {
      ObjectNode item = (ObjectNode) paths.get(path);
      for (String method : item.propertyNames().stream().toList()) {
        if (OpenApiContractSupport.HTTP_METHODS.contains(method)
            && "BLOCKED".equals(item.get(method).path("x-status").asText())) {
          item.remove(method);
        }
      }
      boolean anyOperation =
          item.propertyNames().stream().anyMatch(OpenApiContractSupport.HTTP_METHODS::contains);
      if (!anyOperation) {
        paths.remove(path);
      }
    }
    return copy;
  }
}
