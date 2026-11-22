package vn.edu.hust.dmhust.modules.student.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.ActiveProfiles;
import org.yaml.snakeyaml.Yaml;
import vn.edu.hust.dmhust.modules.identity.infrastructure.web.IdentityErrorCode;
import vn.edu.hust.dmhust.modules.student.StudentApiIT;

/**
 * S1-F03 T057: the generated OpenAPI document matches {@code
 * specs/003-student-accounts/contracts/student-api.yaml} for the S1-F03 operations: the same
 * operations with the same ids, response status codes and request-body fields. Every operation
 * outside the S1-F02, S1-F04 and S1-F05 routes must be in this one, so an extra or a missing
 * operation fails. Every error code the student module raises is in the contract's list.
 */
@ActiveProfiles("local")
class StudentContractConformanceIT extends StudentApiIT {

  private static final Path CONTRACT =
      Path.of("..", "specs", "003-student-accounts", "contracts", "student-api.yaml");
  private static final Path IDENTITY_CONTRACT =
      Path.of("..", "specs", "002-identity-session", "contracts", "identity-api.yaml");
  private static final Path OCCUPANCY_CONTRACT =
      Path.of("..", "specs", "005-occupancy-read-access", "contracts", "occupancy-api.yaml");
  private static final List<String> HOUSING_PREFIXES =
      List.of("/api/buildings", "/api/room-types", "/api/rooms");
  private static final Set<String> METHODS = Set.of("get", "post", "put", "patch", "delete");
  private static final Pattern RAISED =
      Pattern.compile("new (?:ConflictException|StudentForbiddenException)\\(\\s*\"([A-Z_]+)\"");

  private JsonNode contract;
  private JsonNode generated;

  @BeforeEach
  void documents() throws Exception {
    contract = json.valueToTree(new Yaml().load(Files.readString(CONTRACT)));
    JsonNode identity = json.valueToTree(new Yaml().load(Files.readString(IDENTITY_CONTRACT)));
    generated =
        json.readTree(
            mvc.perform(
                    org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                        "/v3/api-docs"))
                .andReturn()
                .getResponse()
                .getContentAsString());
    ObjectNode paths = (ObjectNode) generated.get("paths");
    identity.get("paths").fieldNames().forEachRemaining(paths::remove);
    JsonNode occupancy = json.valueToTree(new Yaml().load(Files.readString(OCCUPANCY_CONTRACT)));
    occupancy.get("paths").fieldNames().forEachRemaining(paths::remove);
    // S1-F04 follows specs/004-housing/contracts/housing-api.md (listed in OpenApiContentIT).
    List<String> housing = new ArrayList<>();
    paths
        .fieldNames()
        .forEachRemaining(path -> {
          if (HOUSING_PREFIXES.stream().anyMatch(path::startsWith)) {
            housing.add(path);
          }
        });
    paths.remove(housing);
  }

  @Test
  @Tag("AC-S1-F03-007-01")
  void theSameOperationsWithTheSameIds() {
    assertThat(operations(generated)).isEqualTo(operations(contract));
  }

  @Test
  @Tag("AC-S1-F03-007-01")
  void theSameResponseStatusCodes() {
    assertThat(responseCodes(generated)).isEqualTo(responseCodes(contract));
  }

  @Test
  @Tag("AC-S1-F03-007-01")
  void theSameRequestBodyFields() {
    assertThat(requestFields(generated)).isEqualTo(requestFields(contract));
  }

  @Test
  @Tag("AC-S1-F03-007-01")
  void everyRaisedErrorCodeIsAgreed() throws IOException {
    Set<String> agreed = new TreeSet<>();
    contract
        .at("/components/schemas/ErrorEnvelope/properties/error/properties/code/enum")
        .forEach(c -> agreed.add(c.asText()));
    Set<String> raised = new TreeSet<>();
    try (Stream<Path> files =
        Files.walk(Path.of("src/main/java/vn/edu/hust/dmhust/modules/student"))) {
      for (Path file : files.filter(p -> p.toString().endsWith(".java")).toList()) {
        Matcher m = RAISED.matcher(Files.readString(file));
        while (m.find()) {
          raised.add(m.group(1));
        }
      }
    }
    assertThat(raised).isNotEmpty();
    // S1-F02 operations of the student module (profile submission) use the S1-F02 codes.
    Set<String> agreedEverywhere = new TreeSet<>(agreed);
    json.valueToTree(new Yaml().load(Files.readString(IDENTITY_CONTRACT)))
        .at("/components/schemas/ErrorEnvelope/properties/error/properties/code/enum")
        .forEach(c -> agreedEverywhere.add(c.asText()));
    assertThat(agreedEverywhere).containsAll(raised);
    Set<String> known = new TreeSet<>(raised);
    Arrays.stream(IdentityErrorCode.values()).forEach(c -> known.add(c.name()));
    known.addAll(List.of("FORBIDDEN", "NOT_FOUND", "VALIDATION_FAILED"));
    assertThat(known).as("every agreed code can be produced").containsAll(agreed);
  }

  private static Map<String, String> operations(JsonNode doc) {
    Map<String, String> ops = new TreeMap<>();
    each(doc, (key, op) -> ops.put(key, op.path("operationId").asText()));
    return ops;
  }

  private static Map<String, Set<String>> responseCodes(JsonNode doc) {
    Map<String, Set<String>> codes = new TreeMap<>();
    each(
        doc,
        (key, op) -> {
          Set<String> statuses = new TreeSet<>();
          op.path("responses").fieldNames().forEachRemaining(statuses::add);
          codes.put(key, statuses);
        });
    return codes;
  }

  private static Map<String, Set<String>> requestFields(JsonNode doc) {
    Map<String, Set<String>> fields = new TreeMap<>();
    each(
        doc,
        (key, op) -> {
          JsonNode schema = op.at("/requestBody/content/application~1json/schema");
          if (!schema.isMissingNode()) {
            fields.put(key, properties(doc, schema));
          }
        });
    return fields;
  }

  private static void each(JsonNode doc, java.util.function.BiConsumer<String, JsonNode> action) {
    List<Map.Entry<String, JsonNode>> paths = new ArrayList<>(doc.get("paths").properties());
    for (Map.Entry<String, JsonNode> path : paths) {
      for (Map.Entry<String, JsonNode> op : path.getValue().properties()) {
        if (METHODS.contains(op.getKey())) {
          action.accept(op.getKey().toUpperCase() + " " + path.getKey(), op.getValue());
        }
      }
    }
  }

  private static Set<String> properties(JsonNode doc, JsonNode schema) {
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
