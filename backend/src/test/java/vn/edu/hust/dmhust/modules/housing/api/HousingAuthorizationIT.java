package vn.edu.hust.dmhust.modules.housing.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import vn.edu.hust.dmhust.modules.housing.support.HousingPrincipals;
import vn.edu.hust.dmhust.modules.housing.support.HousingPrincipals.Principal;
import vn.edu.hust.dmhust.modules.housing.support.HousingWebIT;

/**
 * Housing Manager only, on every housing mutation (research R2). Each route is called once per
 * other role (System Administrator, Accommodation, Finance and Maintenance Staff, Student) and once
 * anonymously: 403 (401 anonymous) and nothing changes, no audit row. A combined System
 * Administrator and Housing Manager succeeds. Tasks T027, T033, T039, T047, T054, T057, T061 and
 * T064, gathered in one class so that {@link #everyHousingRouteHasAnAuthorizationCase()} (T066) can
 * prove that no route is missing.
 */
class HousingAuthorizationIT extends HousingWebIT {

  @Autowired
  @Qualifier("requestMappingHandlerMapping")
  RequestMappingHandlerMapping mappings;

  /** One housing route: method, path template, a body, and how to fill the template. */
  record Route(HttpMethod method, String template, String body) {
    String path(UUID id) {
      return template.replaceAll("\\{[^}]+}", id.toString());
    }
  }

  private static final Route CREATE_BUILDING =
      new Route(
          HttpMethod.POST,
          "/api/buildings",
          "{\"code\":\"Z"
              + UUID.randomUUID().toString().substring(0, 8)
              + "\",\"address\":\"a\","
              + "\"floorCount\":3}");
  private static final Route EDIT_BUILDING =
      new Route(
          HttpMethod.PATCH, "/api/buildings/{buildingId}", "{\"version\":0,\"floorCount\":9}");
  private static final Route DEACTIVATE_BUILDING =
      new Route(HttpMethod.POST, "/api/buildings/{buildingId}/deactivate", null);
  private static final Route REACTIVATE_BUILDING =
      new Route(HttpMethod.POST, "/api/buildings/{buildingId}/reactivate", null);
  private static final Route DELETE_BUILDING =
      new Route(HttpMethod.DELETE, "/api/buildings/{buildingId}", null);
  private static final Route CREATE_TYPE =
      new Route(
          HttpMethod.POST,
          "/api/room-types",
          "{\"name\":\"Z" + UUID.randomUUID() + "\",\"bedCapacity\":2,\"monthlyRent\":1}");
  private static final Route EDIT_TYPE =
      new Route(
          HttpMethod.PATCH, "/api/room-types/{roomTypeId}", "{\"version\":0,\"name\":\"Zz\"}");
  private static final Route REVISE_CAPACITY =
      new Route(
          HttpMethod.POST, "/api/room-types/{roomTypeId}/capacity-versions", "{\"bedCapacity\":9}");
  private static final Route DEACTIVATE_TYPE =
      new Route(HttpMethod.POST, "/api/room-types/{roomTypeId}/deactivate", null);
  private static final Route REACTIVATE_TYPE =
      new Route(HttpMethod.POST, "/api/room-types/{roomTypeId}/reactivate", null);
  private static final Route UPDATE_ROOM =
      new Route(HttpMethod.PATCH, "/api/rooms/{roomId}", "{\"version\":0,\"roomNumber\":\"Z1\"}");
  private static final Route ROOM_STATUS =
      new Route(
          HttpMethod.POST, "/api/rooms/{roomId}/status", "{\"status\":\"UNDER_MAINTENANCE\"}");

  private static final Route READ_RENTS =
      new Route(HttpMethod.GET, "/api/room-types/{roomTypeId}/rent-changes", null);
  private static final Route SCHEDULE_RENT =
      new Route(
          HttpMethod.POST,
          "/api/room-types/{roomTypeId}/rent-changes",
          "{\"monthlyRent\":9,\"effectiveFrom\":\"2026-12-01\"}");
  private static final Route READ_ROOM_TYPES =
      new Route(HttpMethod.GET, "/api/rooms/{roomId}/type-changes", null);
  private static final Route SCHEDULE_ROOM_TYPE =
      new Route(
          HttpMethod.POST,
          "/api/rooms/{roomId}/type-changes",
          "{\"roomTypeId\":\"" + UUID.randomUUID() + "\",\"effectiveFrom\":\"2026-12-01\"}");

  /** Routes with a case below; the inventory test compares it with the live mappings. */
  private static final Set<String> COVERED = new TreeSet<>();

  private String snapshot() {
    return scalar(
        "SELECT (SELECT count(*) FROM building) || '/' || (SELECT coalesce(sum(version), 0) FROM"
            + " building) || '/' || (SELECT count(*) FROM room_type) || '/' || (SELECT"
            + " coalesce(sum(version), 0) FROM room_type) || '/' || (SELECT count(*) FROM"
            + " room_type_capacity_version) || '/' || (SELECT count(*) FROM room) || '/' ||"
            + " (SELECT coalesce(sum(version), 0) FROM room) || '/' || (SELECT count(*) FROM"
            + " audit_event)");
  }

  /** Every other role gets 403, anonymous gets 401, and nothing changes. */
  private void refusedForEveryoneElse(Route route, UUID target) {
    COVERED.add(route.method() + " " + route.template());
    String path = route.path(target);
    String before = snapshot();
    for (Principal principal : HousingPrincipals.NOT_HOUSING_MANAGERS) {
      Response response = call(route.method(), path, route.body(), principal.auth());
      assertThat(response.status()).as(principal.label() + " " + path).isEqualTo(403);
      assertThat(response.errorCode()).isEqualTo("FORBIDDEN");
    }
    assertThat(call(route.method(), path, route.body(), null).status()).isEqualTo(401);
    assertThat(snapshot()).as("nothing written by " + route).isEqualTo(before);
  }

  private UUID building() {
    return createBuilding(unique("B"), 5);
  }

  private UUID type() {
    return createRoomType(unique("T"), 2, 1);
  }

  private UUID room() {
    return room(building(), "1", unique("R"), type());
  }

  @Test
  @Tag("AC-S1-F04-001-05")
  void buildingRoutesAreHousingManagerOnly() {
    refusedForEveryoneElse(CREATE_BUILDING, UUID.randomUUID());
    for (Route route :
        List.of(EDIT_BUILDING, DEACTIVATE_BUILDING, REACTIVATE_BUILDING, DELETE_BUILDING)) {
      refusedForEveryoneElse(route, building());
    }
  }

  @Test
  @Tag("AC-S1-F04-002-04")
  void roomTypeCreationIsHousingManagerOnly() {
    refusedForEveryoneElse(CREATE_TYPE, UUID.randomUUID());
  }

  @Test
  @Tag("AC-S1-F04-003-03")
  void roomTypeEditIsHousingManagerOnly() {
    refusedForEveryoneElse(EDIT_TYPE, type());
  }

  @Test
  @Tag("AC-S1-F04-004-05")
  void capacityRevisionIsHousingManagerOnly() {
    refusedForEveryoneElse(REVISE_CAPACITY, type());
  }

  @Test
  @Tag("AC-S1-F04-005-06")
  @Tag("BR-RT-21")
  void roomTypeStatusIsHousingManagerOnly() {
    refusedForEveryoneElse(DEACTIVATE_TYPE, type());
    refusedForEveryoneElse(REACTIVATE_TYPE, type());
  }

  @Test
  @Tag("AC-S1-F04-009-01")
  @Tag("BR-RT-01")
  void rentSchedulingIsHousingManagerOnly() {
    UUID type = type();
    refusedForEveryoneElse(READ_RENTS, type);
    refusedForEveryoneElse(SCHEDULE_RENT, type);
  }

  @Test
  @Tag("AC-S1-F04-009-02")
  @Tag("BR-RM-42")
  void roomTypeSchedulingIsHousingManagerOnly() {
    UUID room = room();
    refusedForEveryoneElse(READ_ROOM_TYPES, room);
    refusedForEveryoneElse(SCHEDULE_ROOM_TYPE, room);
  }

  @Test
  @Tag("AC-S1-F04-006-07")
  void roomCreationIsHousingManagerOnlyAndACombinedAdministratorSucceeds() {
    UUID building = building();
    UUID type = type();
    Route create =
        new Route(
            HttpMethod.POST,
            "/api/rooms",
            "{\"buildingId\":\""
                + building
                + "\",\"floor\":\"1\",\"roomNumber\":\"S1\","
                + "\"roomTypeId\":\""
                + type
                + "\"}");
    refusedForEveryoneElse(create, UUID.randomUUID());

    Response combined =
        call(
            HttpMethod.POST,
            "/api/rooms",
            create.body(),
            HousingPrincipals.ADMIN_AND_HOUSING_MANAGER.auth());
    assertThat(combined.status()).isEqualTo(201);
    assertThat(
            scalar(
                "SELECT actor_account_id::text FROM audit_event WHERE event_type = 'ROOM_CREATED'"
                    + " AND target_id = ?",
                combined.id().toString()))
        .isEqualTo(HousingPrincipals.ADMIN_AND_HOUSING_MANAGER.accountId().toString());
  }

  @Test
  @Tag("AC-S1-F04-007-04")
  void roomUpdateIsHousingManagerOnly() {
    refusedForEveryoneElse(UPDATE_ROOM, room());
  }

  @Test
  @Tag("AC-S1-F04-008-06")
  @Tag("BR-RM-23")
  void roomStatusIsHousingManagerOnlyEvenForMaintenanceStaff() {
    refusedForEveryoneElse(ROOM_STATUS, room());
  }

  /**
   * T066: every housing route in the live mappings has a case above, so a new route without a 403
   * case fails here (research R2).
   */
  @Test
  @Tag("AC-S1-F04-001-05")
  void everyHousingRouteHasAnAuthorizationCase() {
    buildingRoutesAreHousingManagerOnly();
    roomTypeCreationIsHousingManagerOnly();
    roomTypeEditIsHousingManagerOnly();
    capacityRevisionIsHousingManagerOnly();
    roomTypeStatusIsHousingManagerOnly();
    roomCreationIsHousingManagerOnlyAndACombinedAdministratorSucceeds();
    roomUpdateIsHousingManagerOnly();
    roomStatusIsHousingManagerOnlyEvenForMaintenanceStaff();
    rentSchedulingIsHousingManagerOnly();
    roomTypeSchedulingIsHousingManagerOnly();

    Set<String> live = new TreeSet<>();
    mappings
        .getHandlerMethods()
        .forEach((info, handler) -> {
          if (handler
              .getBeanType()
              .getPackageName()
              .startsWith("vn.edu.hust.dmhust.modules.housing")) {
            info.getMethodsCondition()
                .getMethods()
                .forEach(m ->
                    info.getPathPatternsCondition()
                        .getPatternValues()
                        .forEach(p -> live.add(m.name() + " " + p)));
          }
        });
    // The directory cases exercise real DMS sessions in HousingDirectoryIT.
    var reads =
        Set.of(
            "GET /api/buildings",
            "GET /api/buildings/{buildingId}",
            "GET /api/room-types",
            "GET /api/room-types/{roomTypeId}",
            "GET /api/rooms",
            "GET /api/rooms/{roomId}");
    // S2-F12 building access (N-10, N-11) is for Accommodation Staff, not the Housing Manager;
    // StaffBuildingAccessIT covers its 401 and 403 cases (AC-S2-F12-008-01, 008-03).
    var buildingAccess =
        Set.of("GET /api/staff-building-access", "PUT /api/staff-building-access/{accountId}");
    assertThat(
            live.stream()
                .filter(route -> route.startsWith("GET "))
                .filter(route -> !route.endsWith("-changes"))
                .filter(route -> !buildingAccess.contains(route))
                .collect(java.util.stream.Collectors.toSet()))
        .isEqualTo(reads);
    COVERED.addAll(reads);
    COVERED.addAll(buildingAccess);
    assertThat(live).hasSize(25);
    assertThat(COVERED).containsAll(live);
  }
}
