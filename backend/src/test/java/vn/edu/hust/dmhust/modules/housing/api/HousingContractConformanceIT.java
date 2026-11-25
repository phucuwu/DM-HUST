package vn.edu.hust.dmhust.modules.housing.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.dmhust.modules.housing.domain.HousingError;
import vn.edu.hust.dmhust.modules.housing.support.HousingPrincipals;
import vn.edu.hust.dmhust.modules.housing.support.HousingWebIT;
import vn.edu.hust.dmhust.support.OpenApiContractSupport;

/**
 * Validates that the live SpringDoc OpenAPI document and runtime HTTP responses for housing conform
 * to {@code specs/004-housing/contracts/housing-api.md}.
 */
@TestPropertySource(properties = "dms.docs.public=true")
class HousingContractConformanceIT extends HousingWebIT {

  private static final List<String> HOUSING_PREFIXES =
      List.of("/api/buildings", "/api/room-types", "/api/rooms");
  private static final Pattern ROUTE_ROW =
      Pattern.compile("^\\|\\s*`(POST|PATCH|DELETE)\\s+(/api/[^`]+)`\\s*\\|");
  private static final Pattern DIRECTORY_ROUTE_ROW =
      Pattern.compile("^\\|\\s*(GET)\\s+(/api/[^\\s|]+)\\s*\\|");
  private static final Pattern LENGTH_ROW = Pattern.compile("^\\|\\s*([^|]+)\\|\\s*(\\d+)\\s*\\|$");
  private static final Pattern ERROR_CODE_TOKEN = Pattern.compile("`([A-Z][A-Z0-9_]+)`");

  private static final Set<String> BUILDING_FIELDS =
      Set.of("id", "code", "address", "floorCount", "status", "version");
  private static final Set<String> ROOM_TYPE_FIELDS =
      Set.of(
          "id",
          "name",
          "description",
          "status",
          "capacityVersion",
          "bedCapacity",
          "monthlyRent",
          "rentEffectiveFrom",
          "version");
  private static final Set<String> ROOM_FIELDS =
      Set.of(
          "id",
          "buildingId",
          "buildingCode",
          "floor",
          "roomNumber",
          "status",
          "roomTypeId",
          "roomTypeName",
          "capacityVersion",
          "bedCapacity",
          "monthlyRent",
          "version");

  private String markdown;
  private JsonNode housingApiDocs;

  @BeforeEach
  void loadContractAndLiveDocs() throws Exception {
    Path contractPath =
        OpenApiContractSupport.repoPath("specs", "004-housing", "contracts", "housing-api.md");
    markdown = Files.readString(contractPath);
    JsonNode fullDocs = OpenApiContractSupport.fetchApiDocs(mvc, json);
    housingApiDocs =
        OpenApiContractSupport.retainPaths(
            fullDocs, path -> HOUSING_PREFIXES.stream().anyMatch(path::startsWith));
  }

  @Test
  void liveOpenApiMatchesMarkdownOperationsAndNoRoomOrRoomTypeDelete() {
    Set<String> expectedRoutes = parseContractRoutes(markdown);
    assertThat(expectedRoutes).hasSize(19);

    Map<String, String> liveOps = OpenApiContractSupport.operations(housingApiDocs);
    assertThat(liveOps.keySet()).containsExactlyInAnyOrderElementsOf(expectedRoutes);
    assertThat(liveOps.values()).doesNotContainNull().allSatisfy(id -> assertThat(id).isNotBlank());

    assertThat(liveOps.keySet())
        .noneMatch(
            op -> op.startsWith("DELETE /api/room-types") || op.startsWith("DELETE /api/rooms"));
  }

  @Test
  void liveOpenApiDirectoryParametersAndResponseCodesMatchContract() {
    Map<String, Map<String, String>> params =
        OpenApiContractSupport.queryAndPathParameters(housingApiDocs);
    assertThat(params.get("GET /api/buildings")).containsEntry("status", "query:string");
    assertThat(params.get("GET /api/buildings/{buildingId}"))
        .containsEntry("buildingId", "path:string");
    assertThat(params.get("GET /api/room-types")).containsEntry("status", "query:string");
    assertThat(params.get("GET /api/room-types/{roomTypeId}"))
        .containsEntry("roomTypeId", "path:string");
    assertThat(params.get("GET /api/rooms"))
        .containsEntry("buildingId", "query:string")
        .containsEntry("floor", "query:string")
        .containsEntry("status", "query:string");
    assertThat(params.get("GET /api/rooms/{roomId}")).containsEntry("roomId", "path:string");

    Map<String, Set<String>> codes = OpenApiContractSupport.responseCodes(housingApiDocs);
    assertThat(codes.get("POST /api/buildings")).contains("201");
    assertThat(codes.get("POST /api/room-types")).contains("201");
    assertThat(codes.get("POST /api/rooms")).contains("201");
    assertThat(codes.get("DELETE /api/buildings/{buildingId}"))
        .contains("204")
        .doesNotContain("200");
    for (String getOp :
        List.of(
            "GET /api/buildings",
            "GET /api/buildings/{buildingId}",
            "GET /api/room-types",
            "GET /api/room-types/{roomTypeId}",
            "GET /api/rooms",
            "GET /api/rooms/{roomId}")) {
      assertThat(codes.get(getOp)).contains("200");
    }

    assertThat(housingApiDocs.at("/components/schemas/ApiResponse/properties").isObject()).isTrue();
    assertThat(housingApiDocs.at("/components/schemas/PageResponse/properties").isObject())
        .isTrue();
  }

  @Test
  void liveOpenApiRequestSchemasMatchContractFieldsAndLengths() {
    Map<String, Integer> expectedLengths = parseFieldLengths(markdown);
    assertThat(expectedLengths)
        .containsEntry("code", 20)
        .containsEntry("roomNumber", 20)
        .containsEntry("floor", 20)
        .containsEntry("name", 200)
        .containsEntry("address", 500);

    assertRequestProperties(
        "POST /api/buildings",
        Set.of("code", "address", "floorCount"),
        Set.of("code", "address", "floorCount"));
    assertRequestProperties(
        "PATCH /api/buildings/{buildingId}",
        Set.of("version", "code", "address", "floorCount"),
        Set.of());
    assertRequestProperties(
        "POST /api/room-types",
        Set.of("name", "description", "bedCapacity", "monthlyRent"),
        Set.of("name", "bedCapacity", "monthlyRent"));
    assertRequestProperties(
        "PATCH /api/room-types/{roomTypeId}",
        Set.of("version", "name", "description", "bedCapacity", "monthlyRent"),
        Set.of());
    assertRequestProperties(
        "POST /api/room-types/{roomTypeId}/capacity-versions",
        Set.of("bedCapacity"),
        Set.of("bedCapacity"));
    assertRequestProperties(
        "POST /api/rooms",
        Set.of(
            "buildingId",
            "floor",
            "roomNumber",
            "roomTypeId",
            "bedCapacity",
            "capacity",
            "monthlyRent",
            "rent"),
        Set.of("buildingId", "floor", "roomNumber", "roomTypeId"));
    assertRequestProperties(
        "PATCH /api/rooms/{roomId}",
        Set.of(
            "version",
            "roomNumber",
            "buildingId",
            "floor",
            "roomTypeId",
            "status",
            "bedCapacity",
            "capacity",
            "monthlyRent",
            "rent"),
        Set.of());
    assertRequestProperties("POST /api/rooms/{roomId}/status", Set.of("status"), Set.of("status"));

    JsonNode buildingCreate = schemaForRequest("POST /api/buildings");
    assertThat(buildingCreate.at("/properties/code/maxLength").asInt()).isEqualTo(20);
    assertThat(buildingCreate.at("/properties/address/maxLength").asInt()).isEqualTo(500);

    JsonNode roomTypeCreate = schemaForRequest("POST /api/room-types");
    assertThat(roomTypeCreate.at("/properties/name/maxLength").asInt()).isEqualTo(200);

    JsonNode roomCreate = schemaForRequest("POST /api/rooms");
    assertThat(roomCreate.at("/properties/floor/maxLength").asInt()).isEqualTo(20);
    assertThat(roomCreate.at("/properties/roomNumber/maxLength").asInt()).isEqualTo(20);

    JsonNode roomStatus = schemaForRequest("POST /api/rooms/{roomId}/status");
    List<String> statusEnum = new java.util.ArrayList<>();
    roomStatus.at("/properties/status/enum").forEach(n -> statusEnum.add(n.asText()));
    assertThat(statusEnum).containsExactlyInAnyOrder("AVAILABLE", "UNDER_MAINTENANCE", "INACTIVE");
  }

  @Test
  void housingErrorCodesMatchContractMarkdown() throws IOException {
    Set<String> documentedCodes = parseErrorCodes(markdown);
    Set<String> enumCodes = new TreeSet<>();
    Arrays.stream(HousingError.values()).map(Enum::name).forEach(enumCodes::add);
    assertThat(enumCodes).containsAll(documentedCodes);
  }

  @Test
  void liveHousingResponsesConformToEnvelopeAndContractShapes() {
    String bCode = unique("B");
    Response createdBuilding =
        asManager(
            HttpMethod.POST,
            "/api/buildings",
            "{\"code\":\"" + bCode + "\",\"address\":\"1 Dai Co Viet\",\"floorCount\":5}");
    assertThat(createdBuilding.status()).isEqualTo(201);
    assertSuccessEnvelope(createdBuilding.body());
    assertBuildingShape(createdBuilding.data(), "ACTIVE");

    UUID buildingId = createdBuilding.id();
    long buildingVersion = createdBuilding.version();

    Response editedBuilding =
        asManager(
            HttpMethod.PATCH,
            "/api/buildings/" + buildingId,
            "{\"version\":" + buildingVersion + ",\"floorCount\":6}");
    assertThat(editedBuilding.status()).isEqualTo(200);
    assertSuccessEnvelope(editedBuilding.body());
    assertBuildingShape(editedBuilding.data(), "ACTIVE");

    String rtName = unique("RT");
    Response createdType =
        asManager(
            HttpMethod.POST,
            "/api/room-types",
            "{\"name\":\"" + rtName + "\",\"bedCapacity\":4,\"monthlyRent\":500000}");
    assertThat(createdType.status()).isEqualTo(201);
    assertSuccessEnvelope(createdType.body());
    assertRoomTypeShape(createdType.data());

    UUID roomTypeId = createdType.id();
    Response createdRoom =
        asManager(
            HttpMethod.POST,
            "/api/rooms",
            "{\"buildingId\":\""
                + buildingId
                + "\",\"floor\":\"1\",\"roomNumber\":\"101\",\"roomTypeId\":\""
                + roomTypeId
                + "\"}");
    assertThat(createdRoom.status()).isEqualTo(201);
    assertSuccessEnvelope(createdRoom.body());
    assertRoomShape(createdRoom.data());

    UUID roomId = createdRoom.id();
    Response forbiddenField =
        asManager(
            HttpMethod.PATCH,
            "/api/rooms/" + roomId,
            "{\"version\":" + createdRoom.version() + ",\"bedCapacity\":8}");
    assertThat(forbiddenField.status()).isEqualTo(400);
    assertErrorEnvelope(forbiddenField.body(), "VALIDATION_FAILED");
    assertThat(forbiddenField.detailCodes()).contains("FIELD_NOT_EDITABLE");

    Response nonManager =
        call(
            HttpMethod.POST,
            "/api/buildings",
            "{\"code\":\"X1\",\"address\":\"Addr\",\"floorCount\":2}",
            HousingPrincipals.ACCOMMODATION_STAFF.auth());
    assertThat(nonManager.status()).isEqualTo(403);
    assertErrorEnvelope(nonManager.body(), "FORBIDDEN");

    Response deletableBuilding =
        asManager(
            HttpMethod.POST,
            "/api/buildings",
            "{\"code\":\"" + unique("DEL") + "\",\"address\":\"Addr\",\"floorCount\":2}");
    Response deleted =
        asManager(HttpMethod.DELETE, "/api/buildings/" + deletableBuilding.id(), null);
    assertThat(deleted.status()).isEqualTo(204);
    assertThat(deleted.body()).isNull();

    // Directory reads conformance
    Response listedBuildings = asManager(HttpMethod.GET, "/api/buildings", null);
    assertThat(listedBuildings.status()).isEqualTo(200);
    assertSuccessEnvelope(listedBuildings.body());
    assertPageShape(listedBuildings.data());
    assertThat(listedBuildings.data().get("items")).isNotEmpty();

    Response gotBuilding = asManager(HttpMethod.GET, "/api/buildings/" + buildingId, null);
    assertThat(gotBuilding.status()).isEqualTo(200);
    assertSuccessEnvelope(gotBuilding.body());
    assertBuildingShape(gotBuilding.data(), "ACTIVE");

    Response listedTypes = asManager(HttpMethod.GET, "/api/room-types", null);
    assertThat(listedTypes.status()).isEqualTo(200);
    assertSuccessEnvelope(listedTypes.body());
    assertPageShape(listedTypes.data());

    Response gotType = asManager(HttpMethod.GET, "/api/room-types/" + roomTypeId, null);
    assertThat(gotType.status()).isEqualTo(200);
    assertSuccessEnvelope(gotType.body());
    assertRoomTypeShape(gotType.data());

    Response listedRooms = asManager(HttpMethod.GET, "/api/rooms", null);
    assertThat(listedRooms.status()).isEqualTo(200);
    assertSuccessEnvelope(listedRooms.body());
    assertPageShape(listedRooms.data());

    Response gotRoom = asManager(HttpMethod.GET, "/api/rooms/" + roomId, null);
    assertThat(gotRoom.status()).isEqualTo(200);
    assertSuccessEnvelope(gotRoom.body());
    assertRoomShape(gotRoom.data());

    Response missingBuilding =
        asManager(HttpMethod.GET, "/api/buildings/" + UUID.randomUUID(), null);
    assertThat(missingBuilding.status()).isEqualTo(404);
    assertErrorEnvelope(missingBuilding.body(), "NOT_FOUND");
  }

  private void assertRequestProperties(
      String opKey, Set<String> expectedProps, Set<String> expectedRequired) {
    JsonNode schema = schemaForRequest(opKey);
    Set<String> actualProps = OpenApiContractSupport.schemaProperties(housingApiDocs, schema);
    assertThat(actualProps)
        .as(opKey + " properties")
        .containsExactlyInAnyOrderElementsOf(expectedProps);
    if (!expectedRequired.isEmpty()) {
      Set<String> actualRequired = new TreeSet<>();
      schema.path("required").forEach(n -> actualRequired.add(n.asText()));
      assertThat(actualRequired)
          .as(opKey + " required")
          .containsExactlyInAnyOrderElementsOf(expectedRequired);
    }
  }

  private JsonNode schemaForRequest(String opKey) {
    String[] parts = opKey.split(" ", 2);
    String method = parts[0].toLowerCase();
    String path = parts[1];
    JsonNode ref =
        housingApiDocs
            .path("paths")
            .path(path)
            .path(method)
            .at("/requestBody/content/application~1json/schema");
    assertThat(ref.isMissingNode()).as("requestBody schema for " + opKey).isFalse();
    return OpenApiContractSupport.resolveSchema(housingApiDocs, ref);
  }

  private static void assertSuccessEnvelope(JsonNode body) {
    assertThat(body.get("success").asBoolean()).isTrue();
    assertThat(body.has("data")).isTrue();
    assertThat(body.has("message")).isTrue();
  }

  private static void assertErrorEnvelope(JsonNode body, String expectedCode) {
    assertThat(body.get("success").asBoolean()).isFalse();
    assertThat(body.get("data").isNull()).isTrue();
    assertThat(body.at("/error/code").asText()).isEqualTo(expectedCode);
    assertThat(body.at("/error/message").asText()).isNotBlank();
  }

  private static void assertBuildingShape(JsonNode data, String expectedStatus) {
    Set<String> keys = new TreeSet<>();
    data.propertyNames().forEach(keys::add);
    assertThat(keys).containsExactlyInAnyOrderElementsOf(BUILDING_FIELDS);
    assertThat(data.get("status").asText()).isEqualTo(expectedStatus);
    assertThat(data.get("floorCount").isIntegralNumber()).isTrue();
    assertThat(data.get("version").isIntegralNumber()).isTrue();
  }

  private static void assertRoomTypeShape(JsonNode data) {
    Set<String> keys = new TreeSet<>();
    data.propertyNames().forEach(keys::add);
    assertThat(keys).containsExactlyInAnyOrderElementsOf(ROOM_TYPE_FIELDS);
    assertThat(data.get("capacityVersion").isIntegralNumber()).isTrue();
    assertThat(data.get("bedCapacity").isIntegralNumber()).isTrue();
    assertThat(data.get("monthlyRent").isIntegralNumber()).isTrue();
    assertThat(data.get("version").isIntegralNumber()).isTrue();
  }

  private static void assertRoomShape(JsonNode data) {
    Set<String> keys = new TreeSet<>();
    data.propertyNames().forEach(keys::add);
    assertThat(keys).containsExactlyInAnyOrderElementsOf(ROOM_FIELDS);
    assertThat(data.get("capacityVersion").isIntegralNumber()).isTrue();
    assertThat(data.get("bedCapacity").isIntegralNumber()).isTrue();
    assertThat(data.get("monthlyRent").isIntegralNumber()).isTrue();
    assertThat(data.get("version").isIntegralNumber()).isTrue();
  }

  private static void assertPageShape(JsonNode data) {
    assertThat(data.isObject()).isTrue();
    for (String field : List.of("items", "page", "size", "totalElements", "totalPages")) {
      assertThat(data.has(field)).as("missing page field: " + field).isTrue();
    }
    assertThat(data.get("items").isArray()).isTrue();
  }

  private static Set<String> parseContractRoutes(String md) {
    Set<String> routes = new TreeSet<>();
    for (String line : md.split("\\R")) {
      String trimmed = line.trim();
      Matcher mutation = ROUTE_ROW.matcher(trimmed);
      if (mutation.find()) {
        routes.add(mutation.group(1) + " " + mutation.group(2));
      }
      Matcher directory = DIRECTORY_ROUTE_ROW.matcher(trimmed);
      if (directory.find()) {
        routes.add(directory.group(1) + " " + directory.group(2));
      }
    }
    return routes;
  }

  private static Map<String, Integer> parseFieldLengths(String md) {
    Map<String, Integer> lengths = new TreeMap<>();
    for (String line : md.split("\\R")) {
      Matcher m = LENGTH_ROW.matcher(line.trim());
      if (m.find()) {
        int max = Integer.parseInt(m.group(2));
        Matcher token = Pattern.compile("`([A-Za-z0-9_]+)`").matcher(m.group(1));
        while (token.find()) {
          lengths.put(token.group(1), max);
        }
      }
    }
    return lengths;
  }

  private static Set<String> parseErrorCodes(String md) {
    Set<String> codes = new TreeSet<>();
    boolean inErrorSection = false;
    for (String line : md.split("\\R")) {
      if (line.startsWith("## Error codes")) {
        inErrorSection = true;
        continue;
      }
      if (inErrorSection && line.trim().startsWith("|")) {
        String[] cols = line.split("\\|");
        if (cols.length > 1) {
          Matcher m = ERROR_CODE_TOKEN.matcher(cols[1]);
          while (m.find()) {
            codes.add(m.group(1));
          }
        }
      }
    }
    return codes;
  }
}
