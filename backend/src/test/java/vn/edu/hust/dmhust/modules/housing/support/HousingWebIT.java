package vn.edu.hust.dmhust.modules.housing.support;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import vn.edu.hust.dmhust.support.PostgresIT;

/**
 * Base of the housing HTTP integration tests: a real PostgreSQL 17, MockMvc with the principals of
 * {@link HousingPrincipals}, and a fixed business date {@link #TODAY} through the platform {@code
 * Clock} bean (T024). Every housing IT shares this one Spring context.
 */
@AutoConfigureMockMvc
@Import(HousingWebIT.FixedClock.class)
public abstract class HousingWebIT extends PostgresIT {

  /** 10:00 in Hanoi on 2026-11-21, the business date of every housing IT. */
  public static final Instant NOW = Instant.parse("2026-11-21T03:00:00Z");

  public static final LocalDate TODAY = LocalDate.of(2026, 11, 21);

  @TestConfiguration(proxyBeanMethods = false)
  public static class FixedClock {
    @Bean
    @Primary
    Clock housingFixedClock() {
      return Clock.fixed(NOW, ZoneOffset.UTC);
    }
  }

  /** A response: its status and its parsed body (null when empty). */
  public record Response(int status, JsonNode body) {

    public JsonNode data() {
      return body.get("data");
    }

    public String errorCode() {
      return body.get("error").get("code").asText();
    }

    public List<String> detailFields() {
      List<String> fields = new ArrayList<>();
      body.get("error").get("details").forEach(d -> fields.add(d.get("field").asText()));
      return fields;
    }

    public List<String> detailCodes() {
      List<String> codes = new ArrayList<>();
      body.get("error").get("details").forEach(d -> codes.add(d.get("code").asText()));
      return codes;
    }

    public UUID id() {
      return UUID.fromString(data().get("id").asText());
    }

    public long version() {
      return data().get("version").asLong();
    }
  }

  @Autowired protected MockMvc mvc;
  @Autowired protected ObjectMapper json;
  @Autowired protected JdbcTemplate jdbc;

  protected HousingFixtures fixtures;

  @BeforeEach
  void housingSetUp() {
    HousingPrincipals.ensureAccounts(jdbc);
    fixtures = new HousingFixtures(jdbc);
  }

  protected Response call(
      HttpMethod method, String path, String body, RequestPostProcessor principal) {
    MockHttpServletRequestBuilder request = request(method, path).with(csrf());
    if (principal != null) {
      request.with(principal);
    }
    if (body != null) {
      request.contentType(MediaType.APPLICATION_JSON).content(body);
    }
    try {
      MockHttpServletResponse response = mvc.perform(request).andReturn().getResponse();
      String content = response.getContentAsString();
      return new Response(response.getStatus(), content.isEmpty() ? null : json.readTree(content));
    } catch (Exception e) {
      throw new IllegalStateException(method + " " + path, e);
    }
  }

  /** A call by the Housing Manager. */
  protected Response asManager(HttpMethod method, String path, String body) {
    return call(method, path, body, HousingPrincipals.housingManager());
  }

  protected Response post(String path, String body) {
    return asManager(HttpMethod.POST, path, body);
  }

  protected Response patch(String path, String body) {
    return asManager(HttpMethod.PATCH, path, body);
  }

  // Shortcuts through the API -------------------------------------------------------------------

  protected UUID createBuilding(String code, int floorCount) {
    Response r =
        post(
            "/api/buildings",
            "{\"code\":\""
                + code
                + "\",\"address\":\"1 Dai Co Viet\",\"floorCount\":"
                + floorCount
                + "}");
    if (r.status() != 201) {
      throw new IllegalStateException("building not created: " + r);
    }
    return r.id();
  }

  protected UUID createRoomType(String name, int bedCapacity, long monthlyRent) {
    Response r =
        post(
            "/api/room-types",
            "{\"name\":\""
                + name
                + "\",\"bedCapacity\":"
                + bedCapacity
                + ",\"monthlyRent\":"
                + monthlyRent
                + "}");
    if (r.status() != 201) {
      throw new IllegalStateException("room type not created: " + r);
    }
    return r.id();
  }

  protected Response createRoom(UUID building, String floor, String number, UUID type) {
    return post(
        "/api/rooms",
        "{\"buildingId\":\""
            + building
            + "\",\"floor\":\""
            + floor
            + "\",\"roomNumber\":\""
            + number
            + "\",\"roomTypeId\":\""
            + type
            + "\"}");
  }

  protected UUID room(UUID building, String floor, String number, UUID type) {
    Response r = createRoom(building, floor, number, type);
    if (r.status() != 201) {
      throw new IllegalStateException("room not created: " + r);
    }
    return r.id();
  }

  protected Response roomStatus(UUID room, String status) {
    return post("/api/rooms/" + room + "/status", "{\"status\":\"" + status + "\"}");
  }

  protected long audit(String eventType, UUID target) {
    return fixtures.auditRows(eventType, target);
  }

  protected long rejectedAudit(String eventType, UUID target) {
    return jdbc.queryForObject(
        "SELECT count(*) FROM audit_event WHERE event_type = ? AND target_id = ?"
            + " AND outcome = 'REJECTED'",
        Long.class,
        eventType,
        target.toString());
  }

  protected String scalar(String sql, Object... args) {
    return jdbc.queryForObject(sql, String.class, args);
  }

  protected long count(String sql, Object... args) {
    return jdbc.queryForObject(sql, Long.class, args);
  }

  protected static String unique(String prefix) {
    return HousingFixtures.unique(prefix);
  }
}
