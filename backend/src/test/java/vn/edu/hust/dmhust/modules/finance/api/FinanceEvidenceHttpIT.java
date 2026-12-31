package vn.edu.hust.dmhust.modules.finance.api;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

import jakarta.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.*;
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
import vn.edu.hust.dmhust.modules.finance.domain.FinanceEvidence;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.EvidenceWriteRepository;
import vn.edu.hust.dmhust.modules.identity.application.session.ManageSessionHandler;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsJwtCodec;
import vn.edu.hust.dmhust.support.*;

@SpringBootTest(
    properties = {
      "dms.finance.evidence-api.enabled=true",
      "dms.docs.public=true",
      "spring.liquibase.change-log=classpath:db/changelog/db.changelog-master.xml"
    })
@ActiveProfiles("test")
@AutoConfigureMockMvc
class FinanceEvidenceHttpIT {
  private static final String
      URL = SharedPostgres.migratedDatabase("db/changelog/db.changelog-master.xml"),
      PATH = "/api/finance/evidence";
  private static final byte[] CONTENT = "Chỉ số công tơ\n1,2,3\n".getBytes(StandardCharsets.UTF_8);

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
  @Autowired EvidenceWriteRepository writes;
  private TestSessions sessions;
  private TestSessions.Session finance, other;
  private FinanceEvidence saved;

  @BeforeEach
  void setup() {
    sessions = new TestSessions(jdbc, signIn, codec);
    finance = sessions.staff("f15-proof", RoleCode.FINANCE_STAFF);
    other = sessions.staff("f15-proof-other", RoleCode.FINANCE_STAFF);
    saved =
        FinanceEvidence.create(
            UUID.randomUUID(),
            FinanceEvidence.Kind.READING_SOURCE,
            "text/csv",
            CONTENT,
            finance.accountId(),
            Instant.parse("2026-12-01T00:00:00.123456Z"));
    tx.executeWithoutResult(s -> writes.store(saved));
  }

  private MockHttpServletResponse read(String path, TestSessions.Session actor) throws Exception {
    var r = get(path);
    if (actor != null) r.cookie(actor.cookie());
    return mvc.perform(r).andReturn().getResponse();
  }

  private MockHttpServletResponse upload(
      UUID request, byte[] bytes, String media, TestSessions.Session actor, boolean csrf)
      throws Exception {
    var r =
        post(PATH + "?kind=READING_SOURCE&requestId=" + request).contentType(media).content(bytes);
    if (actor != null) r.cookie(actor.cookie());
    if (csrf)
      r.cookie(new Cookie("XSRF-TOKEN", "proof-token")).header("X-XSRF-TOKEN", "proof-token");
    return mvc.perform(r).andReturn().getResponse();
  }

  private JsonNode data(MockHttpServletResponse r, int status) throws Exception {
    assertThat(r.getStatus()).as(r.getContentAsString()).isEqualTo(status);
    return json.readTree(r.getContentAsString()).get("data");
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-07")
  void privateMetadataAndVerifiedDownloadRemainAvailableAcrossFinanceActors() throws Exception {
    jdbc.update("UPDATE finance_evidence SET retention_held=true WHERE id=?", saved.id());
    var metadata = data(read(PATH + "/" + saved.id(), other), 200);
    assertThat(metadata.size()).isEqualTo(8);
    assertThat(metadata.has("content")).isFalse();
    assertThat(metadata.get("sha256").asText()).isEqualTo(saved.sha256());
    assertThat(metadata.get("sizeBytes").asInt()).isEqualTo(CONTENT.length);
    assertThat(metadata.get("createdBy").asText()).isEqualTo(finance.accountId().toString());
    assertThat(metadata.get("retentionHeld").asBoolean()).isTrue();
    assertThat(Instant.parse(metadata.get("createdAt").asText())).isEqualTo(saved.createdAt());
    var download = read(PATH + "/" + saved.id() + "/content", other);
    assertThat(download.getStatus()).isEqualTo(200);
    assertThat(download.getContentAsByteArray()).containsExactly(CONTENT);
    assertThat(download.getContentType()).isEqualTo("application/octet-stream");
    assertThat(download.getHeader("X-Content-Type-Options")).isEqualTo("nosniff");
    assertThat(download.getHeader("Content-Disposition"))
        .contains("attachment", saved.id().toString())
        .doesNotContain("..", "\r", "\n");
    assertThat(download.getHeader("Cache-Control")).contains("no-store");
  }

  @Test
  @Tag("AC-S2-F15-001-01")
  @Tag("AC-S2-F15-001-03")
  @Tag("AC-S2-F15-001-05")
  @Tag("BR-AUTH-03")
  @Tag("BR-AUTH-04")
  @Tag("BR-AUTH-49")
  @Tag("AC-S2-F15-010-04")
  @Tag("BR-S2-NOT-02")
  void realRoleAndCookieDenyBeforeMalformedEvidenceScopeOrUpload() throws Exception {
    assertThat(read(PATH + "/" + saved.id(), null).getStatus()).isEqualTo(401);
    for (RoleCode role : List.of(RoleCode.SYSTEM_ADMINISTRATOR, RoleCode.ACCOMMODATION_STAFF)) {
      var denied = sessions.staff("f15-proof-denied", role);
      assertThat(read(PATH + "/bad", denied).getStatus()).isEqualTo(403);
      assertThat(read(PATH + "/" + saved.id() + "/content", denied).getStatus()).isEqualTo(403);
      assertThat(upload(UUID.randomUUID(), new byte[0], "text/plain", denied, true).getStatus())
          .isEqualTo(403);
    }
    assertThat(upload(UUID.randomUUID(), CONTENT, "text/csv", finance, false).getStatus())
        .isEqualTo(403);
    jdbc.update(
        "DELETE FROM account_role WHERE account_id=? AND role_code='FINANCE_STAFF'",
        other.accountId());
    assertThat(read(PATH + "/" + saved.id(), other).getStatus()).isEqualTo(403);
    assertThat(upload(UUID.randomUUID(), CONTENT, "text/csv", other, true).getStatus())
        .isEqualTo(403);
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-07")
  @Tag("AC-S2-F15-010-04")
  @Tag("BR-S2-NOT-02")
  void missingAndCorruptEvidenceNeverBecomeSuccessfulMetadataOrBytes() throws Exception {
    assertThat(read(PATH + "/bad", finance).getStatus()).isEqualTo(400);
    assertThat(read(PATH + "/" + UUID.randomUUID() + "/content", finance).getStatus())
        .isEqualTo(404);
    var id = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO finance_evidence(id,kind,content,sha256,size_bytes,media_type,actor_id,created_at,retention_held) VALUES (?,'CORRECTION',?,?,?,'text/plain',?,now(),false)",
        id,
        CONTENT,
        "0".repeat(64),
        CONTENT.length,
        finance.accountId());
    for (String suffix : List.of("", "/content")) {
      var r = read(PATH + "/" + id + suffix, finance);
      assertThat(r.getStatus()).isEqualTo(500);
      assertThat(r.getContentAsString())
          .contains("INTERNAL_ERROR")
          .doesNotContain("Chỉ số", "finance_evidence", "SELECT");
    }
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-07")
  void uploadReplaysOriginalBytesAndConflictingPayloadLeavesOnlyOneArtifact() throws Exception {
    var request = UUID.randomUUID();
    var first = data(upload(request, CONTENT, "text/csv", finance, true), 201);
    assertThat(data(upload(request, CONTENT, "text/csv", finance, true), 201)).isEqualTo(first);
    var id = UUID.fromString(first.get("id").asText());
    assertThat(read(PATH + "/" + id + "/content", other).getContentAsByteArray())
        .containsExactly(CONTENT);
    var conflict =
        upload(request, "changed".getBytes(StandardCharsets.UTF_8), "text/csv", finance, true);
    assertThat(conflict.getStatus()).isEqualTo(409);
    assertThat(conflict.getContentAsString()).contains("IDEMPOTENCY_CONFLICT");
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM finance_evidence WHERE actor_id=?",
                Integer.class,
                finance.accountId()))
        .isEqualTo(2);
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-07")
  void concurrentSameRequestProducesOneImmutableArtifactAndOriginalResponse() throws Exception {
    var request = UUID.randomUUID();
    var start = new CountDownLatch(1);
    try (var workers = Executors.newVirtualThreadPerTaskExecutor()) {
      var first =
          workers.submit(() -> {
            start.await();
            return upload(request, CONTENT, "text/csv", finance, true);
          });
      var second =
          workers.submit(() -> {
            start.await();
            return upload(request, CONTENT, "text/csv", finance, true);
          });
      start.countDown();
      assertThat(data(first.get(20, TimeUnit.SECONDS), 201))
          .isEqualTo(data(second.get(20, TimeUnit.SECONDS), 201));
    }
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM finance_request WHERE actor_id=?",
                Integer.class,
                finance.accountId()))
        .isEqualTo(1);
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM finance_evidence WHERE actor_id=?",
                Integer.class,
                finance.accountId()))
        .isEqualTo(2);
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-07")
  void actualStorageFailureRollsBackRequestAndAllowsTheSameUploadToRetry() throws Exception {
    jdbc.execute(
        "CREATE FUNCTION f15_http_evidence_failure() RETURNS trigger LANGUAGE plpgsql AS 'BEGIN RAISE EXCEPTION ''synthetic storage failure''; END'");
    jdbc.execute(
        "CREATE TRIGGER f15_http_evidence_failure BEFORE INSERT ON finance_evidence FOR EACH ROW EXECUTE FUNCTION f15_http_evidence_failure()");
    var request = UUID.randomUUID();
    try {
      var failed = upload(request, CONTENT, "text/csv", finance, true);
      assertThat(failed.getStatus()).isEqualTo(500);
      assertThat(failed.getContentAsString())
          .contains("INTERNAL_ERROR")
          .doesNotContain("synthetic storage failure", "finance_evidence", "Chỉ số");
      assertThat(
              jdbc.queryForObject(
                  "SELECT count(*) FROM finance_request WHERE actor_id=?",
                  Integer.class,
                  finance.accountId()))
          .isZero();
      assertThat(
              jdbc.queryForObject(
                  "SELECT count(*) FROM finance_evidence WHERE actor_id=?",
                  Integer.class,
                  finance.accountId()))
          .isEqualTo(1);
    } finally {
      jdbc.execute("DROP TRIGGER f15_http_evidence_failure ON finance_evidence");
      jdbc.execute("DROP FUNCTION f15_http_evidence_failure()");
    }
    var created = data(upload(request, CONTENT, "text/csv", finance, true), 201);
    assertThat(data(upload(request, CONTENT, "text/csv", finance, true), 201)).isEqualTo(created);
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-07")
  void invalidUtf8EmptyAndOversizeDoNotCreateRequestOrEvidence() throws Exception {
    for (byte[] bytes : List.of(new byte[0], new byte[] {(byte) 0xc3, 0x28}, new byte[5242881])) {
      var r = upload(UUID.randomUUID(), bytes, "text/plain", finance, true);
      assertThat(r.getStatus()).as("length=" + bytes.length).isEqualTo(400);
    }
    assertThat(upload(UUID.randomUUID(), CONTENT, "text/html", finance, true).getStatus())
        .isEqualTo(415);
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM finance_request WHERE actor_id=?",
                Integer.class,
                finance.accountId()))
        .isZero();
  }

  @Test
  @Tag("AC-S2-F15-002-02")
  @Tag("AC-S2-F15-002-07")
  void runtimeOpenApiPreservesBinaryAndPrivateMetadataShapes() throws Exception {
    var r = read("/v3/api-docs", finance);
    assertThat(r.getStatus()).isEqualTo(200);
    var doc = json.readTree(r.getContentAsString());
    var paths = doc.get("paths");
    assertThat(paths.get(PATH)).as("Evidence POST must be documented").isNotNull();
    assertThat(paths.get(PATH).get("post").get("responses").has("201")).isTrue();
    assertThat(paths.get(PATH).get("post").get("parameters").toString()).contains("X-XSRF-TOKEN");
    var binary = paths.get(PATH + "/{evidenceId}/content").get("get").get("responses").get("200");
    assertThat(binary.get("content").has("application/octet-stream")).isTrue();
    assertThat(binary.get("headers").has("Content-Disposition")).isTrue();
    var metadata = doc.get("components").get("schemas").get("FinanceEvidenceMetadata");
    assertThat(metadata.get("required").size()).isEqualTo(8);
    assertThat(metadata.get("properties").has("content")).isFalse();
  }
}
