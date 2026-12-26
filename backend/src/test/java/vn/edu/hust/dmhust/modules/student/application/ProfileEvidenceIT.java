package vn.edu.hust.dmhust.modules.student.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;

import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.student.StudentApiIT;
import vn.edu.hust.dmhust.modules.student.application.evidence.ManageProfileEvidenceHandler;
import vn.edu.hust.dmhust.modules.student.contract.ProfileEvidence;
import vn.edu.hust.dmhust.support.TestSessions.Session;

/** S2-F12 slice S9: a student's supporting files and the "as of" contract C-02. */
class ProfileEvidenceIT extends StudentApiIT {

  private static final String FILES = "/api/me/profile/evidence-files";
  private static final byte[] PDF =
      "%PDF-1.4 synthetic test file".getBytes(StandardCharsets.US_ASCII);
  private static final byte[] PNG = {
    (byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 1, 2, 3, 4
  };
  private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 9, 9};

  @Autowired ProfileEvidence evidence;
  @Autowired PlatformTransactionManager transactions;

  @Test
  @Tag("AC-S2-F12-010-01")
  @Tag("AC-S2-F12-012-02")
  void addReplaceAndRemoveKeepEveryVersionWithItsUploadInstant() throws Exception {
    Session student = fx.approved("evidence-owner");

    JsonNode first = data(created(upload(student, "priority-claim", PDF)));
    assertThat(first.get("version").asInt()).isEqualTo(1);
    assertThat(first.get("contentType").asText()).isEqualTo("application/pdf");
    assertThat(first.get("sizeBytes").asLong()).isEqualTo(PDF.length);
    JsonNode second = data(created(upload(student, "priority-claim", PNG)));
    assertThat(second.get("version").asInt()).isEqualTo(2);
    data(created(upload(student, "income", JPEG)));

    assertThat(slots(data(ok(get(FILES, student)))))
        .containsExactly("income:1", "priority-claim:2");
    assertThat(
            ok(get(FILES + "/" + first.get("fileId").asText() + "/content", student))
                .getContentAsByteArray())
        .isEqualTo(PDF);

    MockHttpServletResponse removed =
        fx.call(HttpMethod.POST, FILES + "/priority-claim/remove", student, null);
    assertThat(removed.getStatus()).isEqualTo(204);
    assertThat(slots(data(ok(get(FILES, student))))).containsExactly("income:1");
    JsonNode history = data(ok(get(FILES + "?history=true", student)));
    assertThat(slots(history)).containsExactly("income:1", "priority-claim:1", "priority-claim:2");
    assertThat(history.get(1).get("supersededAt").isNull()).isFalse();
    assertThat(history.get(2).get("removedAt").isNull()).isFalse();
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM profile_evidence_file WHERE account_id = ?",
                Long.class,
                student.accountId()))
        .isEqualTo(3);
    assertThat(audits("PROFILE_EVIDENCE_ADDED", student.accountId())).isEqualTo(3);
    assertThat(audits("PROFILE_EVIDENCE_REMOVED", student.accountId())).isEqualTo(1);
    assertThat(
            jdbc.queryForObject(
                "SELECT string_agg(coalesce(new_values::text, '') || coalesce(old_values::text, ''),"
                    + " ' ') FROM audit_event WHERE target_id = ? AND event_type LIKE"
                    + " 'PROFILE_EVIDENCE_%'",
                String.class, student.accountId().toString()))
        .doesNotContain("PDF-1.4");
    // AC-S2-F12-012-02: the student is the actor; a replacement names the version it replaced and
    // a removal the version it removed.
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM audit_event WHERE target_id = ?"
                    + " AND event_type LIKE 'PROFILE_EVIDENCE_%' AND actor_account_id <> ?",
                Long.class, student.accountId().toString(), student.accountId()))
        .isZero();
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM audit_event WHERE target_id = ?"
                    + " AND event_type = 'PROFILE_EVIDENCE_ADDED' AND old_values IS NOT NULL",
                Long.class,
                student.accountId().toString()))
        .as("the replacement of priority-claim:1")
        .isEqualTo(1);
    assertThat(
            jdbc.queryForObject(
                "SELECT old_values::text FROM audit_event WHERE target_id = ?"
                    + " AND event_type = 'PROFILE_EVIDENCE_REMOVED' AND new_values IS NULL",
                String.class,
                student.accountId().toString()))
        .contains("priority-claim");

    data(created(upload(student, "priority-claim", JPEG)));
    assertThat(slots(data(ok(get(FILES, student)))))
        .containsExactly("income:1", "priority-claim:3");
  }

  @Test
  @Tag("AC-S2-F12-010-01")
  void invalidFilesAreRefusedAndNothingIsStored() throws Exception {
    Session student = fx.approved("evidence-invalid");
    long before = count();

    assertThat(upload(student, "bad slot!", PDF).getStatus()).isEqualTo(400);
    assertThat(upload(student, "text", "plain text".getBytes(StandardCharsets.UTF_8)).getStatus())
        .isEqualTo(400);
    assertThat(upload(student, "empty", new byte[0]).getStatus()).isEqualTo(400);
    byte[] large = Arrays.copyOf(PDF, 5 * 1024 * 1024 + 1);
    MockHttpServletResponse tooLarge = upload(student, "large", large);
    assertThat(tooLarge.getStatus()).as(tooLarge.getContentAsString()).isEqualTo(400);
    assertThat(fx.call(HttpMethod.POST, FILES + "/never-added/remove", student, null).getStatus())
        .isEqualTo(404);
    assertThat(count()).isEqualTo(before);

    Session staff = fx.staff(RoleCode.ACCOMMODATION_STAFF);
    assertThat(upload(staff, "staff", PDF).getStatus()).isEqualTo(403);
    Session pending = fx.pending("evidence-pending");
    assertThat(upload(pending, "pending", PDF).getStatus()).isEqualTo(403);
    assertThat(count()).isEqualTo(before);
  }

  @Test
  @Tag("AC-S2-F12-010-02")
  void theContractReturnsExactlyTheVersionsCurrentAtAnInstant() throws Exception {
    Session student = fx.approved("evidence-as-of");
    Instant beforeAny = Instant.now().truncatedTo(ChronoUnit.MICROS);
    JsonNode first = data(created(upload(student, "claim", PDF)));
    Instant firstAt = Instant.parse(first.get("uploadedAt").asText());
    JsonNode second = data(created(upload(student, "claim", PNG)));
    Instant secondAt = Instant.parse(second.get("uploadedAt").asText());
    assertThat(secondAt).isAfter(firstAt);
    fx.call(HttpMethod.POST, FILES + "/claim/remove", student, null);

    assertThat(evidence.asOf(student.accountId(), beforeAny)).isEmpty();
    List<ProfileEvidence.EvidenceFile> atFirst = evidence.asOf(student.accountId(), firstAt);
    assertThat(atFirst).hasSize(1);
    assertThat(atFirst.get(0).fileId().toString()).isEqualTo(first.get("fileId").asText());
    assertThat(atFirst.get(0).uploadedAt()).isEqualTo(firstAt);
    assertThat(evidence.asOf(student.accountId(), secondAt.minusNanos(1000)))
        .extracting(ProfileEvidence.EvidenceFile::version)
        .containsExactly(1);
    assertThat(evidence.asOf(student.accountId(), secondAt))
        .extracting(ProfileEvidence.EvidenceFile::version)
        .containsExactly(2);
    assertThat(evidence.asOf(student.accountId(), Instant.now())).isEmpty();
    assertThat(evidence.asOf(UUID.randomUUID(), Instant.now())).isEmpty();
    UUID firstId = UUID.fromString(first.get("fileId").asText());
    assertThat(evidence.content(student.accountId(), firstId).orElseThrow().content())
        .isEqualTo(PDF);
  }

  @Test
  @Tag("AC-S2-F12-010-01")
  void anUploadBeyondTheAccountQuotaIsRefusedAndNothingIsStored() throws Exception {
    Session student = fx.approved("evidence-quota");
    for (int i = 0; i < ManageProfileEvidenceHandler.MAX_STORED_VERSIONS; i++) {
      created(upload(student, "claim", PDF));
    }
    long stored = count();

    MockHttpServletResponse refused = upload(student, "other", PDF);

    assertThat(refused.getStatus()).as(refused.getContentAsString()).isEqualTo(409);
    assertThat(refused.getContentAsString()).contains("EVIDENCE_QUOTA_EXCEEDED");
    assertThat(count()).isEqualTo(stored);
  }

  @Test
  @Tag("AC-S2-F12-010-02")
  void anAsOfReadWaitsForAnInFlightUploadAndAnswersAsAfterItsCommit() throws Exception {
    Session student = fx.approved("evidence-as-of-race");
    JsonNode first = data(created(upload(student, "claim", PDF)));
    UUID firstId = UUID.fromString(first.get("fileId").asText());
    Instant inFlightAt = Instant.now().truncatedTo(ChronoUnit.MICROS).plusSeconds(1);
    TransactionTemplate tx = new TransactionTemplate(transactions);
    CountDownLatch holding = new CountDownLatch(1);
    CountDownLatch release = new CountDownLatch(1);
    ExecutorService pool = Executors.newFixedThreadPool(2);
    try {
      // An upload as the handler does it: the student row FOR UPDATE, then a new version at T.
      Future<?> upload =
          pool.submit(() ->
              tx.executeWithoutResult(status -> {
                jdbc.queryForList(
                    "SELECT account_id FROM student WHERE account_id = ? FOR UPDATE",
                    student.accountId());
                jdbc.update(
                    "UPDATE profile_evidence_file SET superseded_at = ? WHERE id = ?",
                    Timestamp.from(inFlightAt),
                    firstId);
                jdbc.update(
                    "INSERT INTO profile_evidence_file (id, account_id, slot, version,"
                        + " content, content_type, size_bytes, sha256, uploaded_at)"
                        + " SELECT ?, account_id, slot, 2, content, content_type,"
                        + " size_bytes, sha256, ? FROM profile_evidence_file WHERE id = ?",
                    UUID.randomUUID(),
                    Timestamp.from(inFlightAt),
                    firstId);
                holding.countDown();
                awaitQuietly(release);
              }));
      assertThat(holding.await(5, TimeUnit.SECONDS)).isTrue();
      Future<List<ProfileEvidence.EvidenceFile>> read =
          pool.submit(() -> evidence.asOf(student.accountId(), inFlightAt.plusSeconds(1)));
      awaitLockWaiter();
      release.countDown();
      upload.get(5, TimeUnit.SECONDS);

      assertThat(read.get(5, TimeUnit.SECONDS))
          .extracting(ProfileEvidence.EvidenceFile::version)
          .containsExactly(2);
    } finally {
      release.countDown();
      pool.shutdownNow();
    }
  }

  /** Waits until another session waits for a lock, at most five seconds. */
  private void awaitLockWaiter() throws InterruptedException {
    long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
    while (System.nanoTime() < deadline) {
      Long waiters =
          jdbc.queryForObject(
              "SELECT count(*) FROM pg_stat_activity"
                  + " WHERE wait_event_type = 'Lock' AND pid <> pg_backend_pid()",
              Long.class);
      if (waiters != null && waiters > 0) {
        return;
      }
      Thread.sleep(20);
    }
    throw new AssertionError("no session waited for the student row lock");
  }

  private static void awaitQuietly(CountDownLatch latch) {
    try {
      latch.await(5, TimeUnit.SECONDS);
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }

  @Test
  @Tag("AC-S2-F12-010-03")
  void anotherCallerSeesAnotherStudentsFileExactlyLikeAMissingOne() throws Exception {
    Session owner = fx.approved("evidence-private");
    Session other = fx.approved("evidence-other");
    UUID fileId =
        UUID.fromString(data(created(upload(owner, "claim", PDF))).get("fileId").asText());

    MockHttpServletResponse foreign = get(FILES + "/" + fileId + "/content", other);
    MockHttpServletResponse missing = get(FILES + "/" + UUID.randomUUID() + "/content", other);
    assertThat(foreign.getStatus()).isEqualTo(404);
    assertThat(foreign.getContentAsString()).isEqualTo(missing.getContentAsString());
    assertThat(data(ok(get(FILES, other))).size()).isZero();
    assertThat(evidence.content(other.accountId(), fileId)).isEmpty();
    assertThat(get(FILES + "/" + fileId + "/content", fx.administrator()).getStatus())
        .isEqualTo(403);
    assertThat(get(FILES + "/" + fileId + "/content", null).getStatus()).isEqualTo(401);

    MockHttpServletResponse own = ok(get(FILES + "/" + fileId + "/content", owner));
    assertThat(own.getContentType()).isEqualTo("application/pdf");
    assertThat(own.getHeader("Content-Disposition")).startsWith("attachment");
    assertThat(own.getHeader("X-Content-Type-Options")).isEqualTo("nosniff");
  }

  private MockHttpServletResponse upload(Session as, String slot, byte[] content) throws Exception {
    MockMultipartHttpServletRequestBuilder request = multipart(FILES);
    request.file(new MockMultipartFile("file", "upload.bin", "application/octet-stream", content));
    request.param("slot", slot).with(csrf());
    if (as != null) {
      request.cookie(as.cookie());
    }
    return mvc.perform(request).andReturn().getResponse();
  }

  private static MockHttpServletResponse created(MockHttpServletResponse response)
      throws Exception {
    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(201);
    return response;
  }

  private static MockHttpServletResponse ok(MockHttpServletResponse response) throws Exception {
    assertThat(response.getStatus()).as(response.getContentAsString()).isEqualTo(200);
    return response;
  }

  private static List<String> slots(JsonNode files) {
    List<String> slots = new ArrayList<>();
    files.forEach(f -> slots.add(f.get("slot").asText() + ":" + f.get("version").asInt()));
    return slots;
  }

  private long count() {
    return jdbc.queryForObject("SELECT count(*) FROM profile_evidence_file", Long.class);
  }
}
