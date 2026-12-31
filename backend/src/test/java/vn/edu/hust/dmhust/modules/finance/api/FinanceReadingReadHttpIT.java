package vn.edu.hust.dmhust.modules.finance.api;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

import java.math.BigDecimal;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.*;
import vn.edu.hust.dmhust.modules.finance.application.port.read.ReadingDirectoryReadRepository;
import vn.edu.hust.dmhust.modules.finance.domain.*;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.*;
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
import vn.edu.hust.dmhust.support.*;

/** Synthetic accepted-source preconditions for query tests, not import/charge acceptance proof. */
@SpringBootTest(
    properties = {
      "dms.finance.reading-read-api.enabled=true",
      "dms.docs.public=true",
      "spring.liquibase.change-log=classpath:db/changelog/db.changelog-master.xml"
    })
@ActiveProfiles("test")
@AutoConfigureMockMvc
class FinanceReadingReadHttpIT {
  private static final String URL = SharedPostgres.freshDatabase(), PATH = "/api/finance/readings";
  private static final Instant AT = Instant.parse("2026-12-01T00:00:00Z");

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
  @Autowired EvidenceWriteRepository evidence;
  @Autowired MeterWriteRepository meters;
  @Autowired ReadingWriteRepository readings;
  @Autowired SourceCorrectionWriteRepository corrections;
  @Autowired ReadingDirectoryReadRepository directory;
  private TestSessions sessions;
  private TestSessions.Session finance;
  private UUID meter, origin;
  private List<UUID> ids;

  @BeforeEach
  void setup() throws Exception {
    sessions = new TestSessions(jdbc, signIn, codec);
    finance = sessions.staff("f15-reading-view", RoleCode.FINANCE_STAFF);
    meter = UUID.randomUUID();
    var source = UUID.randomUUID();
    var values = List.of("0", "10.123456", "20");
    var retained = new ArrayList<Map<String, String>>();
    for (int i = 0; i < 3; i++)
      retained.add(
          Map.of(
              "meterId",
              meter.toString(),
              "observedAt",
              AT.plusSeconds(i * 60).toString(),
              "registerValue",
              values.get(i),
              "unit",
              "m3",
              "evidenceReference",
              source.toString()));
    var text = json.writeValueAsString(retained);
    tx.executeWithoutResult(s -> {
      evidence.store(
          FinanceEvidence.create(
              source,
              FinanceEvidence.Kind.READING_SOURCE,
              "application/json",
              text.getBytes(StandardCharsets.UTF_8),
              finance.accountId(),
              AT));
      meters.insert(Meter.create(meter, Meter.Utility.WATER, "m3", meter.toString(), null));
      var input = new ArrayList<ReadingWriteRepository.AcceptedReading>();
      for (int i = 0; i < 3; i++)
        input.add(
            new ReadingWriteRepository.AcceptedReading(
                new MeterReadingPolicy.Reading(
                    meter, AT.plusSeconds(i * 60), new BigDecimal(values.get(i)), "m3"),
                source,
                finance.accountId(),
                AT.plusSeconds(300),
                null));
      ids = readings.insertAll(input);
      var proof = UUID.randomUUID();
      var recorded = AT.plusSeconds(600);
      evidence.store(
          FinanceEvidence.create(
              proof,
              FinanceEvidence.Kind.CORRECTION,
              "text/plain",
              "Synthetic corrected observation to11.654321 at00:01:30Z"
                  .getBytes(StandardCharsets.UTF_8),
              finance.accountId(),
              recorded));
      origin = UUID.randomUUID();
      var correction =
          new SourceCorrection(
              origin,
              "READING",
              ids.get(1),
              "1",
              "2",
              proof,
              "Synthetic corrected observation",
              finance.accountId(),
              recorded);
      corrections.insert(correction);
      readings.correct(
          ids.get(1),
          1,
          new MeterReadingPolicy.Reading(
              meter, AT.plusSeconds(90), new BigDecimal("11.654321"), "m3"),
          correction);
    });
  }

  private MockHttpServletResponse read(String path, TestSessions.Session actor) throws Exception {
    var r = get(path);
    if (actor != null) r.cookie(actor.cookie());
    return mvc.perform(r).andReturn().getResponse();
  }

  private JsonNode data(String path) throws Exception {
    return data(get(path));
  }

  private JsonNode data(MockHttpServletRequestBuilder request) throws Exception {
    var r = mvc.perform(request.cookie(finance.cookie())).andReturn().getResponse();
    assertThat(r.getStatus()).as(r.getContentAsString()).isEqualTo(200);
    return json.readTree(r.getContentAsString()).get("data");
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  void currentDirectoryUsesTheActualRevisionAndAllOfferedStableSorts() throws Exception {
    var base = PATH + "?meterId=" + meter + "&size=2";
    var desc = data(base);
    assertThat(desc.get("totalElements").asInt()).isEqualTo(3);
    assertThat(desc.get("totalPages").asInt()).isEqualTo(2);
    assertThat(desc.get("items").get(0).get("readingId").asText()).isEqualTo(ids.get(2).toString());
    var changed = desc.get("items").get(1);
    assertThat(changed.size()).isEqualTo(11);
    assertThat(changed.get("registerValue").asText()).isEqualTo("11.654321");
    assertThat(changed.get("revision").asText()).isEqualTo("2");
    assertThat(changed.get("supersedesRevision").asText()).isEqualTo("1");
    assertThat(changed.get("sourceCorrectionId").asText()).isEqualTo(origin.toString());
    assertThat(changed.get("reason").asText()).isEqualTo("Synthetic corrected observation");
    assertThat(changed.has("actorId")).isFalse();
    assertThat(changed.has("evidenceReference")).isFalse();
    var asc = data(base + "&sort=observedAt,asc");
    assertThat(asc.get("items").get(0).get("registerValue").asText()).isEqualTo("0");
    var uuid = data(base.replace("size=2", "size=100") + "&sort=id,asc");
    var order = new ArrayList<String>();
    for (var v : uuid.get("items")) order.add(v.get("id").asText());
    assertThat(order).isSorted();
    var beyond = data(base + "&page=2147483647");
    assertThat(beyond.get("items").size()).isZero();
    assertThat(beyond.get("totalElements").asInt()).isEqualTo(3);
    assertThat(data(PATH + "?meterId=" + UUID.randomUUID()).get("totalElements").asInt()).isZero();
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  void offsetTimeFiltersUseInclusiveOpeningExclusiveClosingAndActualObservationTime()
      throws Exception {
    var view =
        data(
            get(PATH)
                .param("meterId", meter.toString())
                .param("from", "2026-12-01T07:01:30+07:00")
                .param("to", "2026-12-01T07:02:00+07:00"));
    assertThat(view.get("totalElements").asInt()).isEqualTo(1);
    assertThat(view.get("items").get(0).get("observedAt").asText())
        .isEqualTo(AT.plusSeconds(90).toString());
    assertThat(view.get("items").get(0).get("recordedAt").asText())
        .isEqualTo(AT.plusSeconds(600).toString());
    assertThat(
            data(get(PATH)
                    .param("meterId", meter.toString())
                    .param("from", AT.toString())
                    .param("to", AT.toString()))
                .get("totalElements")
                .asInt())
        .isZero();
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  void immutableHistoryRetainsTheOriginalValueAndCorrectionMetadataWithAccurateEmptyPages()
      throws Exception {
    var path = PATH + "/" + ids.get(1) + "/history";
    var first = data(path + "?size=1");
    assertThat(first.get("totalElements").asInt()).isEqualTo(2);
    var old = first.get("items").get(0);
    assertThat(old.get("registerValue").asText()).isEqualTo("10.123456");
    assertThat(old.get("observedAt").asText()).isEqualTo(AT.plusSeconds(60).toString());
    assertThat(old.get("supersedesRevision").isNull()).isTrue();
    assertThat(old.get("sourceCorrectionId").isNull()).isTrue();
    assertThat(old.get("reason").isNull()).isTrue();
    var next = data(path + "?size=1&page=1");
    assertThat(next.get("items").get(0).get("reason").asText())
        .isEqualTo("Synthetic corrected observation");
    assertThat(data(path + "?page=2147483647").get("totalElements").asInt()).isEqualTo(2);
    assertThat(data(path + "?page=2147483647").get("items").size()).isZero();
    assertThat(read(PATH + "/" + UUID.randomUUID() + "/history", finance).getStatus())
        .isEqualTo(404);
  }

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-03")
  @Tag("AC-S2-F15-002-08")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  void liveFinanceOperationPrecedesMalformedScopeOrFilters() throws Exception {
    assertThat(read(PATH, null).getStatus()).isEqualTo(401);
    for (var role : List.of(RoleCode.SYSTEM_ADMINISTRATOR, RoleCode.ACCOMMODATION_STAFF)) {
      var denied = sessions.staff("f15-reading-denied", role);
      assertThat(read(PATH + "?from=bad", denied).getStatus()).isEqualTo(403);
      assertThat(read(PATH + "/bad/history?size=bad", denied).getStatus()).isEqualTo(403);
    }
    for (var q :
        List.of(
            "?size=0",
            "?size=101",
            "?page=-1",
            "?sort=id,desc",
            "?meterId=bad",
            "?from=bad",
            "?from=2026-12-01T00:00:00.000000001Z",
            "?from=2026-12-02T00:00:00Z&to=2026-12-01T00:00:00Z"))
      assertThat(read(PATH + q, finance).getStatus()).as(q).isEqualTo(400);
    assertThat(read(PATH + "/bad/history", finance).getStatus()).isEqualTo(400);
    jdbc.update(
        "DELETE FROM account_role WHERE account_id=? AND role_code='FINANCE_STAFF'",
        finance.accountId());
    assertThat(read(PATH, finance).getStatus()).isEqualTo(403);
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  void projectionFailureIsNotAnEmptySuccessAndRuntimeOpenApiHasOnlyTheOfferedReads()
      throws Exception {
    var doc = json.readTree(read("/v3/api-docs", finance).getContentAsString());
    for (var path : List.of(PATH, PATH + "/{readingId}/history")) {
      assertThat(doc.get("paths").get(path)).isNotNull();
      assertThat(doc.get("paths").get(path).has("get")).isTrue();
      assertThat(doc.get("paths").get(path).has("post")).isFalse();
    }
    var schema = doc.get("components").get("schemas").get("FinanceReadingRevision");
    assertThat(schema.get("required").size()).isEqualTo(11);
    assertThat(schema.get("properties").has("reason")).isTrue();
    jdbc.update("UPDATE finance_reading SET register_value=99 WHERE id=?", ids.get(0));
    try {
      var r = read(PATH + "?meterId=" + meter, finance);
      assertThat(r.getStatus()).isEqualTo(500);
      assertThat(r.getContentAsString()).doesNotContain("SELECT", "Reading projection");
    } finally {
      jdbc.update("UPDATE finance_reading SET register_value=0 WHERE id=?", ids.get(0));
    }
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  void pagesOfTiedReadingsFollowTheFullOrderWithoutGapsOrRepeats() {
    var from = Instant.parse("2026-11-01T00:00:00Z");
    var to = from.plusSeconds(180);
    var others = List.of(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID());
    tx.executeWithoutResult(s -> {
      var proof =
          jdbc.queryForObject(
              "SELECT evidence_reference FROM finance_reading_revision WHERE reading_id=? AND revision=1",
              UUID.class,
              ids.get(0));
      var input = new ArrayList<ReadingWriteRepository.AcceptedReading>();
      for (var other : others) {
        meters.insert(Meter.create(other, Meter.Utility.WATER, "m3", other.toString(), null));
        // The reading at :to is outside the exclusive end of the window.
        for (int i = 0; i < 4; i++)
          input.add(
              new ReadingWriteRepository.AcceptedReading(
                  new MeterReadingPolicy.Reading(
                      other, from.plusSeconds(i * 60), BigDecimal.valueOf(i), "m3"),
                  proof,
                  finance.accountId(),
                  AT,
                  null));
      }
      readings.insertAll(input);
    });
    Comparator<ReadingDirectoryReadRepository.Revision> byId =
        Comparator.comparing(r -> r.id().toString());
    Comparator<ReadingDirectoryReadRepository.Revision> byTime =
        Comparator.comparing(ReadingDirectoryReadRepository.Revision::observedAt);
    var orders =
        Map.of(
            "observedAt,desc", byTime.reversed().thenComparing(byId),
            "observedAt,asc", byTime.thenComparing(byId),
            "id,asc", byId);
    orders.forEach((sort, order) -> {
      var walked = new ArrayList<ReadingDirectoryReadRepository.Revision>();
      for (int page = 0; page < 6; page++) {
        var part =
            directory.page(new ReadingDirectoryReadRepository.Query(null, from, to, page, 2, sort));
        assertThat(part.total()).as(sort).isEqualTo(9);
        assertThat(part.items()).as(sort + " " + page).hasSize(page < 4 ? 2 : page == 4 ? 1 : 0);
        walked.addAll(part.items());
      }
      assertThat(walked).as(sort).doesNotHaveDuplicates().isSortedAccordingTo(order);
      assertThat(walked)
          .extracting(ReadingDirectoryReadRepository.Revision::meterId)
          .containsOnlyElementsOf(others);
    });
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  void aReadingThatDisagreesWithItsRevisionIsRefusedOnlyOnThePageThatShowsIt() {
    tx.executeWithoutResult(s -> {
      s.setRollbackOnly();
      jdbc.update(
          "UPDATE finance_reading SET observed_at=? WHERE id=?",
          java.sql.Timestamp.from(AT.plusSeconds(3600)),
          ids.get(0));
      var refusal = "Reading projection does not match retained history";
      assertPages(refusal, "observedAt,desc", null, ids.get(2), ids.get(1));
      assertPages(refusal, "observedAt,asc", ids.get(1), ids.get(2), null);
    });
    // The foreign key is deferred, so a missing revision is visible until the rollback.
    tx.executeWithoutResult(s -> {
      s.setRollbackOnly();
      jdbc.update(
          "UPDATE finance_reading SET current_revision=? WHERE id=?",
          UUID.randomUUID(),
          ids.get(0));
      var refusal = "Missing current reading revision";
      assertPages(refusal, "observedAt,desc", ids.get(2), ids.get(1), null);
      assertPages(refusal, "observedAt,asc", null, ids.get(1), ids.get(2));
    });
  }

  @Test
  @Tag("AC-S2-F15-002-08")
  void acceptingAndCorrectingAReadingLeaveItsTimeEqualToItsCurrentRevision() {
    // The directory orders by finance_reading and relies on this.
    var rows =
        jdbc.queryForList(
            """
            SELECT t.id,t.observed_at AS reading_time,r.observed_at AS revision_time,r.revision
            FROM finance_reading t JOIN finance_reading_revision r
              ON r.id=t.current_revision AND r.reading_id=t.id
            WHERE t.meter_id=? ORDER BY t.observed_at
            """,
            meter);
    assertThat(rows).extracting(r -> r.get("id")).containsExactlyElementsOf(ids);
    assertThat(rows).extracting(r -> r.get("revision")).containsExactly(1L, 2L, 1L);
    var times =
        List.of(AT, AT.plusSeconds(90), AT.plusSeconds(120)).stream()
            .map(java.sql.Timestamp::from)
            .toArray();
    assertThat(rows).extracting(r -> r.get("reading_time")).containsExactly(times);
    assertThat(rows).extracting(r -> r.get("revision_time")).containsExactly(times);
  }

  /** Reads this meter one row per page; null marks the page that must be refused. */
  private void assertPages(String refusal, String sort, UUID... expected) {
    for (int i = 0; i < expected.length; i++) {
      var q = new ReadingDirectoryReadRepository.Query(meter, null, null, i, 1, sort);
      if (expected[i] == null) {
        assertThatThrownBy(() -> directory.page(q))
            .as(sort + " " + i)
            .hasStackTraceContaining(refusal);
        continue;
      }
      var page = directory.page(q);
      assertThat(page.total()).isEqualTo(3);
      assertThat(page.items())
          .as(sort + " " + i)
          .extracting(ReadingDirectoryReadRepository.Revision::readingId)
          .containsExactly(expected[i]);
    }
  }
}
