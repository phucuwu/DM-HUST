package vn.edu.hust.dmhust.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.BiConsumer;
import java.util.function.Predicate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.yaml.snakeyaml.Yaml;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Shared helpers for OpenAPI contract conformance integration tests against live {@code
 * /v3/api-docs} output and {@code specs/* /contracts/*}.
 */
public final class OpenApiContractSupport {

  public static final Set<String> HTTP_METHODS = Set.of("get", "post", "put", "patch", "delete");

  private OpenApiContractSupport() {}

  public static Path repoPath(String... segments) {
    Path root = Files.isDirectory(Path.of("specs")) ? Path.of(".") : Path.of("..");
    Path resolved = root;
    for (String segment : segments) {
      resolved = resolved.resolve(segment);
    }
    return resolved;
  }

  public static JsonNode loadYaml(ObjectMapper json, Path path) throws IOException {
    return json.valueToTree(new Yaml().load(Files.readString(path)));
  }

  public static JsonNode fetchApiDocs(MockMvc mvc, ObjectMapper json) throws Exception {
    MockHttpServletResponse response = mvc.perform(get("/v3/api-docs")).andReturn().getResponse();
    assertThat(response.getStatus()).isEqualTo(200);
    return json.readTree(response.getContentAsString());
  }

  public static ObjectNode retainPaths(JsonNode doc, Predicate<String> keep) {
    ObjectNode copy = (ObjectNode) doc.deepCopy();
    ObjectNode paths = (ObjectNode) copy.get("paths");
    List<String> toRemove = new ArrayList<>();
    paths
        .propertyNames()
        .forEach(path -> {
          if (!keep.test(path)) {
            toRemove.add(path);
          }
        });
    paths.remove(toRemove);
    return copy;
  }

  public static Map<String, String> operations(JsonNode doc) {
    Map<String, String> ops = new TreeMap<>();
    eachOperation(doc, (key, op) -> ops.put(key, op.path("operationId").asText()));
    return ops;
  }

  public static Map<String, Set<String>> responseCodes(JsonNode doc) {
    Map<String, Set<String>> codes = new TreeMap<>();
    eachOperation(
        doc,
        (key, op) -> {
          Set<String> statuses = new TreeSet<>();
          op.path("responses").propertyNames().forEach(statuses::add);
          codes.put(key, statuses);
        });
    return codes;
  }

  public static Map<String, Map<String, String>> parameters(JsonNode doc) {
    Map<String, Map<String, String>> params = new TreeMap<>();
    eachOperation(
        doc,
        (key, op) -> {
          Map<String, String> byName = new TreeMap<>();
          op.path("parameters")
              .forEach(p ->
                  byName.put(
                      p.path("name").asText(),
                      p.path("in").asText() + ":" + p.path("schema").path("type").asText()));
          params.put(key, byName);
        });
    return params;
  }

  public static JsonNode resolveSchema(JsonNode doc, JsonNode schema) {
    if (schema.has("$ref")) {
      String ref = schema.get("$ref").asText();
      if (ref.startsWith("#/")) {
        return resolveSchema(doc, doc.at(ref.substring(1)));
      }
    }
    return schema;
  }

  public static Set<String> schemaProperties(JsonNode doc, JsonNode schema) {
    JsonNode resolved = resolveSchema(doc, schema);
    Set<String> names = new TreeSet<>();
    resolved.path("properties").propertyNames().forEach(names::add);
    for (String combinator : List.of("allOf", "oneOf")) {
      resolved.path(combinator).forEach(part -> names.addAll(schemaProperties(doc, part)));
    }
    return names;
  }

  public static void eachOperation(JsonNode doc, BiConsumer<String, JsonNode> action) {
    JsonNode paths = doc.path("paths");
    for (Map.Entry<String, JsonNode> path : new ArrayList<>(paths.properties())) {
      for (Map.Entry<String, JsonNode> op : path.getValue().properties()) {
        if (HTTP_METHODS.contains(op.getKey())) {
          action.accept(op.getKey().toUpperCase() + " " + path.getKey(), op.getValue());
        }
      }
    }
  }
}
