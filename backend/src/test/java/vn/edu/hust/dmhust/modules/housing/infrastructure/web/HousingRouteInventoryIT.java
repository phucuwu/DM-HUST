package vn.edu.hust.dmhust.modules.housing.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpMethod;
import org.springframework.web.bind.annotation.RequestMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import vn.edu.hust.dmhust.modules.housing.support.HousingWebIT;

/**
 * T066: rooms and room types have no delete route (BR-RM-13, BR-RT-27), so their history can never
 * be removed through the API.
 */
class HousingRouteInventoryIT extends HousingWebIT {

  @Autowired
  @Qualifier("requestMappingHandlerMapping")
  RequestMappingHandlerMapping mappings;

  private Set<String> deleteRoutes() {
    Set<String> paths = new TreeSet<>();
    mappings
        .getHandlerMethods()
        .forEach((info, handler) -> {
          if (info.getMethodsCondition().getMethods().contains(RequestMethod.DELETE)) {
            paths.addAll(info.getPathPatternsCondition().getPatternValues());
          }
        });
    return paths;
  }

  @Test
  @Tag("AC-S1-F04-005-05")
  @Tag("BR-RT-27")
  void roomTypesHaveNoDeleteRoute() {
    assertThat(deleteRoutes()).noneMatch(p -> p.startsWith("/api/room-types"));
    UUID type = createRoomType(unique("T"), 2, 1);
    assertThat(asManager(HttpMethod.DELETE, "/api/room-types/" + type, null).status())
        .isEqualTo(405);
    assertThat(count("SELECT count(*) FROM room_type WHERE id = ?", type)).isEqualTo(1);
  }

  @Test
  @Tag("AC-S1-F04-008-07")
  @Tag("BR-RM-13")
  void roomsHaveNoDeleteRoute() {
    assertThat(deleteRoutes()).noneMatch(p -> p.startsWith("/api/rooms"));
    assertThat(deleteRoutes()).contains("/api/buildings/{buildingId}");
    UUID room =
        room(createBuilding(unique("B"), 5), "1", unique("R"), createRoomType(unique("T"), 2, 1));
    assertThat(asManager(HttpMethod.DELETE, "/api/rooms/" + room, null).status()).isEqualTo(405);
    assertThat(count("SELECT count(*) FROM room WHERE id = ?", room)).isEqualTo(1);
  }
}
