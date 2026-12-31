package vn.edu.hust.dmhust.modules.finance.api;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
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

/**
 * AC-S2-F15-003-03 over the offered tariff writes: a room-level rent or capacity override offered
 * with a tariff schedule or amendment is rejected before any request, tariff or housing effect, and
 * an accepted utility tariff leaves the room type's rent and capacity schedules untouched.
 */
@SpringBootTest(
    properties = {
      "dms.finance.tariff-read-api.enabled=true",
      "dms.finance.meter-read-api.enabled=true",
      "spring.liquibase.change-log=classpath:db/changelog/db.changelog-master.xml"
    })
@ActiveProfiles("test")
@AutoConfigureMockMvc
@Import(MutableClockConfig.class)
class FinanceTariffRentOverrideHttpIT {
  private static final String
      URL = SharedPostgres.migratedDatabase("db/changelog/db.changelog-master.xml"),
      PATH = "/api/finance/utility-tariffs";
  private static final Instant AT = Instant.parse("2027-01-14T00:00:00Z"),
      BEGIN = Instant.parse("2027-01-01T00:00:00Z");
  private static final List<String> OVERRIDES =
      List.of(
          "\"rent\":\"1000000\"",
          "\"monthlyRent\":\"1000000\"",
          "\"roomRent\":\"1000000\"",
          "\"capacity\":4",
          "\"bedCapacity\":4",
          "\"roomTypeId\":\"" + UUID.randomUUID() + "\"");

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
  @Autowired MutableClock clock;
  @Autowired EvidenceWriteRepository evidence;
  @Autowired MeterWriteRepository meters;
  @Autowired MeterAssignmentWriteRepository assignments;

  private record Source(UUID id, String revision) {}

  private TestSessions.Session finance;
  private Source source;

  @BeforeEach
  void setup() throws Exception {
    clock.set(AT);
    finance =
        new TestSessions(jdbc, signIn, codec).staff("f15-rent-override", RoleCode.FINANCE_STAFF);
    source = assignment();
  }

  private Source assignment() throws Exception {
    var h = new HousingFixtures(jdbc);
    var date = LocalDate.of(2026, 1, 1);
    var type = h.roomType("Synthetic-" + UUID.randomUUID(), 2, 1_000_000L, "ACTIVE", date);
    var room = h.room(h.building(1), "1", type, date);
    var meter = UUID.randomUUID();
    var id = UUID.randomUUID();
    var proof = UUID.randomUUID();
    var at = clock.instant();
    tx.executeWithoutResult(s -> {
      evidence.store(
          FinanceEvidence.create(
              proof,
              FinanceEvidence.Kind.REPLACEMENT,
              "text/plain",
              "Synthetic retained installation".getBytes(StandardCharsets.UTF_8),
              finance.accountId(),
              at));
      meters.insert(Meter.create(meter, Meter.Utility.WATER, "m3", meter.toString(), null));
      assignments.insert(
          id,
          new MeterAssignmentPolicy.Assignment(meter, room, Meter.Utility.WATER, BEGIN, null),
          proof,
          finance.accountId(),
          at);
    });
    var response =
        mvc.perform(get("/api/finance/meters/" + meter + "/assignments").cookie(finance.cookie()))
            .andReturn()
            .getResponse();
    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(200);
    var revision =
        json.readTree(response.getContentAsString())
            .get("data")
            .get("items")
            .get(0)
            .get("revision")
            .asText();
    return new Source(id, revision);
  }

  private String create(UUID request, String month, String price) throws Exception {
    return json.writeValueAsString(
        Map.of(
            "requestId",
            request,
            "meterAssignmentId",
            source.id(),
            "expectedRevision",
            source.revision(),
            "utility",
            "WATER",
            "effectiveMonth",
            month,
            "unitPrice",
            price));
  }

  private String amendment(String price) throws Exception {
    var fields = new LinkedHashMap<String, Object>();
    fields.put("requestId", UUID.randomUUID().toString());
    fields.put("expectedRevision", "1");
    fields.put("sourceCorrectionId", UUID.randomUUID().toString());
    fields.put("action", "SUPERSEDE_FUTURE");
    fields.put("unitPrice", price);
    fields.put("reason", "Synthetic future tariff amendment");
    fields.put("evidenceReference", UUID.randomUUID().toString());
    return json.writeValueAsString(fields);
  }

  private static String with(String payload, String field) {
    return payload.substring(0, payload.length() - 1) + "," + field + "}";
  }

  private MockHttpServletResponse post(String path, String value) throws Exception {
    return mvc.perform(
            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(path)
                .contentType("application/json")
                .content(value)
                .cookie(finance.cookie())
                .cookie(new Cookie("XSRF-TOKEN", "rent-override"))
                .header("X-XSRF-TOKEN", "rent-override"))
        .andReturn()
        .getResponse();
  }

  private String housingSchedules() {
    return jdbc.queryForObject(
        "SELECT (SELECT coalesce(md5(string_agg(t::text, ',' ORDER BY t::text)),'') FROM room_type t)"
            + " || (SELECT coalesce(md5(string_agg(t::text, ',' ORDER BY t::text)),'') FROM room_type_rent_price t)"
            + " || (SELECT coalesce(md5(string_agg(t::text, ',' ORDER BY t::text)),'') FROM room_type_capacity_version t)"
            + " || (SELECT coalesce(md5(string_agg(t::text, ',' ORDER BY t::text)),'') FROM room_type_association t)",
        String.class);
  }

  private String financeEffects() {
    return jdbc.queryForObject(
        "SELECT (SELECT count(*) FROM finance_request) || '|' || (SELECT count(*) FROM finance_tariff)"
            + " || '|' || (SELECT count(*) FROM finance_tariff_revision)"
            + " || '|' || (SELECT count(*) FROM finance_source_correction)",
        String.class);
  }

  private void assertValidationFailure(MockHttpServletResponse response, String body)
      throws Exception {
    assertThat(response.getStatus()).as(body).isEqualTo(400);
    assertThat(json.readTree(response.getContentAsString()).get("error").get("code").asText())
        .as(body)
        .isEqualTo("VALIDATION_FAILED");
  }

  @Test
  @Tag("AC-S2-F15-003-03")
  @Tag("BR-RM-39")
  @Tag("BR-RT-01")
  @Tag("BR-RT-09")
  void roomRentAndCapacityOverridesAreRejectedWithoutTariffOrHousingEffects() throws Exception {
    String housing = housingSchedules(), effects = financeEffects();
    var schedule = create(UUID.randomUUID(), "2027-02-01", "12000");
    for (var field : OVERRIDES) {
      var body = with(schedule, field);
      assertValidationFailure(post(PATH, body), body);
    }
    var created = post(PATH, schedule);
    assertThat(created.getStatus()).as(created.getContentAsString()).isEqualTo(201);
    var tariff = json.readTree(created.getContentAsString()).get("data");
    assertThat(tariff.has("rent") || tariff.has("monthlyRent") || tariff.has("capacity")).isFalse();
    String afterCreate = financeEffects();
    assertThat(afterCreate).isNotEqualTo(effects);

    var amend = amendment("13000");
    for (var field : OVERRIDES) {
      var body = with(amend, field);
      assertValidationFailure(
          post(PATH + "/" + tariff.get("id").asText() + "/amendments", body), body);
    }
    assertThat(financeEffects()).isEqualTo(afterCreate);
    assertThat(housingSchedules()).isEqualTo(housing);
    assertThat(
            jdbc.queryForObject(
                "SELECT unit_price FROM finance_tariff WHERE id=?::uuid",
                java.math.BigDecimal.class,
                tariff.get("id").asText()))
        .isEqualByComparingTo("12000");
  }
}
