package vn.edu.hust.dmhust.modules.finance.api;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.*;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.*;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.*;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
import vn.edu.hust.dmhust.support.*;

@SpringBootTest(
    properties = {
      "dms.finance.meter-read-api.enabled=true",
      "dms.docs.public=true",
      "spring.liquibase.change-log=classpath:db/changelog/db.changelog-master.xml"
    })
@ActiveProfiles("test")
@AutoConfigureMockMvc
class FinanceMeterAssignmentReadHttpIT {
  private static final String URL =
      SharedPostgres.migratedDatabase("db/changelog/db.changelog-master.xml");
  private static final Instant FIRST = Instant.parse("2026-10-01T17:00:00.000001Z"),
      CUT = FIRST.plusSeconds(86400),
      AT = Instant.parse("2026-12-01T00:00:00Z");

  @DynamicPropertySource
  static void database(DynamicPropertyRegistry r) {
    r.add("DB_URL", () -> URL);
    r.add("DB_USERNAME", SharedPostgres.CONTAINER::getUsername);
    r.add("DB_PASSWORD", SharedPostgres.CONTAINER::getPassword);
  }

  @Autowired MockMvc mvc;
  @Autowired JdbcTemplate jdbc;
  @Autowired ObjectMapper json;
  @Autowired ManageSessionHandler signIn;
  @Autowired DmsJwtCodec codec;
  @Autowired TransactionTemplate tx;
  @Autowired MeterWriteRepository meters;
  @Autowired MeterAssignmentWriteRepository assignments;
  @Autowired EvidenceWriteRepository evidence;
  private TestSessions sessions;
  private TestSessions.Session finance;
  private UUID meter, empty, room, other, earlier, later;

  @BeforeEach
  void setup() {
    sessions = new TestSessions(jdbc, signIn, codec);
    finance = sessions.staff("f15-assignment-http", RoleCode.FINANCE_STAFF);
    var h = new HousingFixtures(jdbc);
    var building = h.building(1);
    var day = LocalDate.of(2026, 1, 1);
    var type = h.roomType("Synthetic-" + finance.accountId(), 1, 100, "ACTIVE", day);
    room = h.room(building, "101", type, day);
    other = h.room(building, "102", type, day);
    meter = UUID.randomUUID();
    empty = UUID.randomUUID();
    var proof = UUID.randomUUID();
    // High and low keys deliberately oppose chronological order, exercising id sorting.
    earlier = new UUID(-1L, UUID.randomUUID().getLeastSignificantBits());
    later = new UUID(1L, UUID.randomUUID().getLeastSignificantBits());
    tx.executeWithoutResult(s -> {
      meters.insert(Meter.create(meter, Meter.Utility.ELECTRICITY, "kWh", meter.toString(), null));
      meters.insert(Meter.create(empty, Meter.Utility.ELECTRICITY, "kWh", empty.toString(), null));
      evidence.store(
          FinanceEvidence.create(
              proof,
              FinanceEvidence.Kind.READING_SOURCE,
              "text/plain",
              "Synthetic assignment evidence".getBytes(StandardCharsets.UTF_8),
              finance.accountId(),
              FIRST));
      assignments.insert(
          earlier,
          new MeterAssignmentPolicy.Assignment(meter, room, Meter.Utility.ELECTRICITY, FIRST, CUT),
          proof,
          finance.accountId(),
          AT);
      assignments.insert(
          later,
          new MeterAssignmentPolicy.Assignment(meter, other, Meter.Utility.ELECTRICITY, CUT, null),
          proof,
          finance.accountId(),
          AT);
    });
  }

  private String path(UUID id) {
    return "/api/finance/meters/" + id + "/assignments";
  }

  private MockHttpServletResponse read(String path, TestSessions.Session actor) throws Exception {
    var r = get(path);
    if (actor != null) r.cookie(actor.cookie());
    return mvc.perform(r).andReturn().getResponse();
  }

  private JsonNode data(String path) throws Exception {
    var r = read(path, finance);
    assertThat(r.getStatus()).as(r.getContentAsString()).isEqualTo(200);
    return json.readTree(r.getContentAsString()).get("data");
  }

  @Test
  @Tag("AC-S2-F15-002-01")
  @Tag("AC-S2-F15-002-08")
  void storedAssignmentsHaveExactBoundariesAndAllOfferedStableSorts() throws Exception {
    var first = data(path(meter) + "?size=1");
    assertThat(first.get("totalElements").asLong()).isEqualTo(2);
    var item = first.get("items").get(0);
    assertThat(item.get("id").asText()).isEqualTo(earlier.toString());
    assertThat(item.get("meterId").asText()).isEqualTo(meter.toString());
    assertThat(item.get("roomId").asText()).isEqualTo(room.toString());
    assertThat(Instant.parse(item.get("effectiveFrom").asText())).isEqualTo(FIRST);
    assertThat(Instant.parse(item.get("effectiveTo").asText())).isEqualTo(CUT);
    assertThat(UUID.fromString(item.get("revision").asText()))
        .isEqualTo(
            jdbc.queryForObject(
                "SELECT current_revision FROM finance_meter_assignment WHERE id=?",
                UUID.class,
                UUID.fromString(item.get("id").asText())));
    for (String query :
        List.of("?page=1&size=1", "?size=1&sort=effectiveFrom,desc", "?size=1&sort=id,asc")) {
      var row = data(path(meter) + query).get("items").get(0);
      assertThat(row.get("id").asText()).as(query).isEqualTo(later.toString());
      assertThat(row.get("effectiveTo").isNull()).isTrue();
    }
    var beyond = data(path(meter) + "?page=5&size=1");
    assertThat(beyond.get("items").size()).isZero();
    assertThat(beyond.get("totalElements").asLong()).isEqualTo(2);
    assertThat(data(path(empty)).get("items").size()).isZero();
    assertThat(read(path(UUID.randomUUID()), finance).getStatus()).isEqualTo(404);
  }

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-03")
  @Tag("AC-S2-F15-002-01")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void permissionPrecedesMalformedScopeAndPaginationWithoutAnyBuildingAssignment()
      throws Exception {
    assertThat(read(path(meter), null).getStatus()).isEqualTo(401);
    var admin = sessions.staff("f15-assign-admin", RoleCode.SYSTEM_ADMINISTRATOR);
    assertThat(read("/api/finance/meters/bad/assignments?size=bad", admin).getStatus())
        .isEqualTo(403);
    for (String query :
        List.of("?size=101", "?page=-1", "?sort=roomId,asc", "?sort=effectiveFrom,asc,id,asc"))
      assertThat(read(path(meter) + query, finance).getStatus()).as(query).isEqualTo(400);
    assertThat(data(path(meter)).get("items").size()).isEqualTo(2);
  }

  @Test
  @Tag("AC-S2-F15-002-01")
  @Tag("AC-S2-F15-002-08")
  void inconsistentCurrentSourceNeverLooksLikeAnEmptyOrValidAssignment() throws Exception {
    jdbc.update(
        "UPDATE finance_meter_assignment SET effective_to=? WHERE id=?",
        java.sql.Timestamp.from(CUT.plusSeconds(1)),
        earlier);
    var r = read(path(meter), finance);
    assertThat(r.getStatus()).isEqualTo(500);
    assertThat(r.getContentAsString())
        .doesNotContain("finance_meter_assignment", "SELECT", "Synthetic");
  }
}
