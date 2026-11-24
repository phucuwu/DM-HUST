package vn.edu.hust.dmhust.modules.identity.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.yaml.snakeyaml.Yaml;
import vn.edu.hust.dmhust.modules.identity.application.error.IdentityErrorCode;
import vn.edu.hust.dmhust.support.PostgresIT;

/**
 * T090: the OpenAPI document the service generates matches {@code
 * specs/002-identity-session/contracts/identity-api.yaml} for the identity and student operations:
 * the same operations (method and path) with the same operation ids, response status codes and
 * request-body fields, and the same SD-06 error codes. An extra or a missing operation fails.
 */
@AutoConfigureMockMvc
@ActiveProfiles("local")
class ContractConformanceIT extends PostgresIT {

  private static final Path CONTRACT =
      Path.of("..", "specs", "002-identity-session", "contracts", "identity-api.yaml");
  private static final Path STUDENT_CONTRACT =
      Path.of("..", "specs", "003-student-accounts", "contracts", "student-api.yaml");
  private static final Set<String> METHODS = Set.of("get", "post", "put", "patch", "delete");

  @Autowired MockMvc mvc;
  @Autowired ObjectMapper json;

  private JsonNode contract;
  private JsonNode generated;

  @BeforeEach
  void documents() throws Exception {
    Object yaml = new Yaml().load(Files.readString(CONTRACT));
    contract = json.valueToTree(yaml);
    // The packaged service also publishes the independently owned occupancy contract.
    Path occupancy =
        Path.of("..", "specs", "005-occupancy-read-access", "contracts", "occupancy-api.yaml");
    JsonNode dashboard = json.valueToTree(new Yaml().load(Files.readString(occupancy)));
    ((com.fasterxml.jackson.databind.node.ObjectNode) contract.get("paths"))
        .setAll((com.fasterxml.jackson.databind.node.ObjectNode) dashboard.get("paths"));
    generated =
        json.readTree(
            mvc.perform(get("/v3/api-docs")).andReturn().getResponse().getContentAsString());
    // Other features' operations follow their own contracts and are listed in OpenApiContentIT
    // (S1-F04: specs/004-housing/contracts/housing-api.md).
    ObjectNode paths = (ObjectNode) generated.get("paths");
    List<String> otherFeatures = new ArrayList<>();
    paths
        .fieldNames()
        .forEachRemaining(path -> {
          if (OTHER_FEATURE_PREFIXES.stream().anyMatch(path::startsWith)) {
            otherFeatures.add(path);
          }
        });
    paths.remove(otherFeatures);
    // The S1-F03 operations have their own contract (StudentContractConformanceIT).
    JsonNode student = json.valueToTree(new Yaml().load(Files.readString(STUDENT_CONTRACT)));
    student.get("paths").fieldNames().forEachRemaining(paths::remove);
  }

  private static final List<String> OTHER_FEATURE_PREFIXES =
      List.of("/api/buildings", "/api/room-types", "/api/rooms");

  @Test
  void theSameOperationsWithTheSameIds() {
    assertThat(operations(generated, true)).isEqualTo(operations(contract, true));
  }

  @Test
  void theSameResponseStatusCodes() {
    assertThat(responseCodes(generated)).isEqualTo(responseCodes(contract));
  }

  @Test
  void theSameRequestBodyFields() {
    assertThat(requestFields(generated)).isEqualTo(requestFields(contract));
  }

  @Test
  void theSameErrorCodes() {
    JsonNode codes =
        contract.at("/components/schemas/ErrorEnvelope/properties/error/properties/code/enum");
    Set<String> expected = new TreeSet<>();
    codes.forEach(c -> expected.add(c.asText()));
    Set<String> actual = new TreeSet<>();
    Arrays.stream(IdentityErrorCode.values()).forEach(c -> actual.add(c.name()));
    assertThat(actual).isEqualTo(expected);
  }

  private static Map<String, String> operations(JsonNode doc, boolean withIds) {
    Map<String, String> ops = new TreeMap<>();
    doc.get("paths")
        .properties()
        .forEach(path ->
            path.getValue()
                .properties()
                .forEach(op -> {
                  if (METHODS.contains(op.getKey())) {
                    ops.put(
                        op.getKey().toUpperCase() + " " + path.getKey(),
                        withIds ? op.getValue().path("operationId").asText() : "");
                  }
                }));
    return ops;
  }

  private static Map<String, Set<String>> responseCodes(JsonNode doc) {
    Map<String, Set<String>> codes = new TreeMap<>();
    doc.get("paths")
        .properties()
        .forEach(path ->
            path.getValue()
                .properties()
                .forEach(op -> {
                  if (METHODS.contains(op.getKey())) {
                    Set<String> statuses = new TreeSet<>();
                    op.getValue().path("responses").fieldNames().forEachRemaining(statuses::add);
                    codes.put(op.getKey().toUpperCase() + " " + path.getKey(), statuses);
                  }
                }));
    return codes;
  }

  private Map<String, Set<String>> requestFields(JsonNode doc) {
    Map<String, Set<String>> fields = new TreeMap<>();
    doc.get("paths")
        .properties()
        .forEach(path ->
            path.getValue()
                .properties()
                .forEach(op -> {
                  JsonNode schema =
                      op.getValue().at("/requestBody/content/application~1json/schema");
                  if (METHODS.contains(op.getKey()) && !schema.isMissingNode()) {
                    fields.put(
                        op.getKey().toUpperCase() + " " + path.getKey(), properties(doc, schema));
                  }
                }));
    return fields;
  }

  private Set<String> properties(JsonNode doc, JsonNode schema) {
    if (schema.has("$ref")) {
      String ref = schema.get("$ref").asText().substring(2);
      return properties(doc, doc.at("/" + ref));
    }
    Set<String> names = new TreeSet<>();
    schema.path("properties").fieldNames().forEachRemaining(names::add);
    for (String combinator : List.of("allOf", "oneOf")) {
      schema.path(combinator).forEach(part -> names.addAll(properties(doc, part)));
    }
    return names;
  }
}
