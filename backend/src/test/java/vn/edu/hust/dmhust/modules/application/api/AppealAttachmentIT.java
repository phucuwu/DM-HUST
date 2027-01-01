package vn.edu.hust.dmhust.modules.application.api;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.SequenceInputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.Collections;
import java.util.HexFormat;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import vn.edu.hust.dmhust.modules.application.domain.AppealFile;
import vn.edu.hust.dmhust.modules.application.support.ApplicationWebIT;
import vn.edu.hust.dmhust.modules.housing.support.HousingPrincipals;

/** S2-F13 T121: files sent with an appeal. */
class AppealAttachmentIT extends ApplicationWebIT {

  private static final byte[] PDF = "%PDF-1.4 don".getBytes(StandardCharsets.US_ASCII);
  private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 1};

  @Test
  @Tag("AC-S2-F13-008-02")
  void filesAreStoredWithTheAppealAndStaffOpenThem() throws Exception {
    Rejected r = rejected();

    Response filed = appeal(r, "Em bổ sung giấy tờ", List.of(PDF, PNG));

    assertThat(filed.status()).isEqualTo(201);
    assertThat(filed.data().get("appeal").get("status").asText()).isEqualTo("PENDING");
    UUID appeal = appealOf(r.id());
    Response list = asStaff(HttpMethod.GET, files(appeal), null);
    assertThat(list.status()).isEqualTo(200);
    assertThat(list.data().findValuesAsString("contentType"))
        .containsExactlyInAnyOrder("application/pdf", "image/png");
    for (var file : list.data()) {
      boolean pdf = file.get("contentType").asText().equals("application/pdf");
      assertThat(file.get("uploadedAt").asText()).isEqualTo(NOW.toString());
      assertThat(file.get("sizeBytes").asInt()).isEqualTo(pdf ? PDF.length : PNG.length);
      MockHttpServletResponse content =
          open(appeal, file.get("fileId").asText(), HousingPrincipals.ACCOMMODATION_STAFF.auth());
      assertThat(content.getStatus()).isEqualTo(200);
      assertThat(content.getContentAsByteArray()).isEqualTo(pdf ? PDF : PNG);
      assertThat(content.getContentType()).isEqualTo(file.get("contentType").asText());
      assertThat(content.getHeader("Content-Disposition")).startsWith("attachment");
      assertThat(content.getHeader("X-Content-Type-Options")).isEqualTo("nosniff");
      assertThat(content.getHeader("Cache-Control")).contains("no-store");
    }
  }

  @Test
  @Tag("AC-S2-F13-008-02")
  void anAppealWithoutFilesIsAcceptedInBothForms() {
    Rejected json = rejected();
    Rejected form = rejected();

    assertThat(fileAppeal(json.student(), json.id(), "Tôi có giấy tờ").status()).isEqualTo(201);
    assertThat(appeal(form, "Tôi có giấy tờ", List.of()).status()).isEqualTo(201);

    for (Rejected r : List.of(json, form)) {
      assertThat(asStaff(HttpMethod.GET, files(appealOf(r.id())), null).data()).isEmpty();
    }
  }

  @Test
  @Tag("AC-S2-F13-008-02")
  void theLargestAppealIsAcceptedAndOneMoreFileOrByteStoresNothing() {
    byte[] full = Arrays.copyOf(PDF, AppealFile.MAX_BYTES);
    byte[] over = Arrays.copyOf(PDF, AppealFile.MAX_BYTES + 1);
    Rejected r = rejected();

    assertRefused(r, Collections.nCopies(6, PDF), "TOO_MANY");
    assertRefused(r, List.of(PDF, over), "TOO_LARGE");
    assertRefused(r, List.of(PDF, new byte[0]), "REQUIRED");
    assertRefused(r, List.of(PDF, new byte[] {1, 2, 3}), "UNSUPPORTED_TYPE");

    assertThat(appeal(r, "Em bổ sung", Collections.nCopies(5, full)).status()).isEqualTo(201);
    assertThat(asStaff(HttpMethod.GET, files(appealOf(r.id())), null).data()).hasSize(5);
  }

  @Test
  @Tag("AC-S2-F13-008-02")
  void aFormWithoutAReasonIsRefused() {
    Response r = appeal(rejected(), " ", List.of(PDF));

    assertThat(r.status()).isEqualTo(400);
    assertThat(r.detailFields()).containsExactly("reason");
  }

  @Test
  @Tag("AC-S2-F13-008-02")
  @Tag("AC-S2-F13-009-02")
  void onlyStaffReadTheFilesAndOnlyOfThatAppeal() throws Exception {
    Rejected mine = rejected();
    Rejected other = rejected();
    appeal(mine, "Em bổ sung", List.of(PDF));
    appeal(other, "Em bổ sung", List.of(PDF));
    UUID appeal = appealOf(mine.id());
    String own = fileOf(appeal);
    String foreign = fileOf(appealOf(other.id()));

    for (RequestPostProcessor caller :
        List.of(mine.student().auth(), HousingPrincipals.housingManager())) {
      assertThat(call(HttpMethod.GET, files(appeal), null, caller).status()).isEqualTo(403);
      assertThat(open(appeal, own, caller).getStatus()).isEqualTo(403);
    }
    RequestPostProcessor staff = HousingPrincipals.ACCOMMODATION_STAFF.auth();
    assertThat(open(appeal, foreign, staff).getStatus()).isEqualTo(404);
    assertThat(asStaff(HttpMethod.GET, files(UUID.randomUUID()), null).status()).isEqualTo(404);
    Response stranger =
        multipart(
            "/api/me/applications/" + mine.id() + "/appeals",
            eligibleStudent(),
            Map.of("reason", "x"),
            List.of());
    assertThat(stranger.status()).isEqualTo(404);
  }

  /**
   * The upload stays in its temporary file: nobody asks for all its bytes at once, and what is
   * stored is what was sent, with its size and hash.
   */
  @Test
  @Tag("AC-S2-F13-008-02")
  void filesAreStoredByteForByteWithoutBeingHeldInMemory() throws Exception {
    byte[] full = new byte[AppealFile.MAX_BYTES];
    new Random(7).nextBytes(full);
    System.arraycopy(PDF, 0, full, 0, PDF.length);
    Rejected r = rejected();

    Response filed = send(r, List.of(new Upload(full), new Upload(PNG)));

    assertThat(filed.status()).isEqualTo(201);
    for (byte[] content : List.of(full, PNG)) {
      String sha256 =
          HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(content));
      assertThat(
              count(
                  "SELECT count(*) FROM application_appeal_file WHERE appeal_id = ? AND sha256 = ?"
                      + " AND encode(sha256(content), 'hex') = sha256 AND size_bytes = ?",
                  appealOf(r.id()),
                  sha256,
                  content.length))
          .isEqualTo(1);
    }
  }

  @Test
  @Tag("AC-S2-F13-008-02")
  void aFileThatChangesOrBreaksWhileItIsStoredRollsTheAppealBack() {
    byte[] sent = Arrays.copyOf(PDF, 100_000);
    byte[] otherBytes = sent.clone();
    otherBytes[50_000] = 1;
    Rejected r = rejected();

    for (InputStream second :
        List.of(
            new ByteArrayInputStream(otherBytes),
            new ByteArrayInputStream(sent, 0, sent.length - 1),
            new ByteArrayInputStream(Arrays.copyOf(sent, sent.length + 1)),
            new SequenceInputStream(new ByteArrayInputStream(sent, 0, 50_000), broken()))) {
      Response refused = send(r, List.of(new Upload(PNG), new Upload(sent, second)));
      assertThat(refused.status()).isEqualTo(500);
      assertThat(refused.errorCode()).isEqualTo("INTERNAL_ERROR");
      assertNothingStored(r);
    }
    Response unreadable = send(r, List.of(new Upload(PNG), new Upload(broken(), broken())));
    assertThat(unreadable.status()).isEqualTo(500);
    assertThat(unreadable.errorCode()).isEqualTo("INTERNAL_ERROR");
    assertNothingStored(r);

    assertThat(send(r, List.of(new Upload(PNG), new Upload(sent))).status()).isEqualTo(201);
  }

  private record Rejected(Student student, UUID id) {}

  /** An uploaded file that cannot be read as one array, and may differ when it is read again. */
  private static final class Upload extends MockMultipartFile {

    private final Iterator<InputStream> reads;

    Upload(byte[] content) {
      this(content, new ByteArrayInputStream(content));
    }

    Upload(byte[] content, InputStream second) {
      this(new ByteArrayInputStream(content), second);
    }

    Upload(InputStream first, InputStream second) {
      super("files", "giay-to", "application/octet-stream", new byte[0]);
      this.reads = List.of(first, second).iterator();
    }

    @Override
    public byte[] getBytes() {
      throw new AssertionError("the whole file was read into memory");
    }

    @Override
    public InputStream getInputStream() {
      return reads.next();
    }
  }

  private static InputStream broken() {
    return new InputStream() {
      @Override
      public int read() throws IOException {
        throw new IOException("disk");
      }
    };
  }

  private Response send(Rejected r, List<MockMultipartFile> uploads) {
    return multipart(
        "/api/me/applications/" + r.id() + "/appeals",
        r.student(),
        Map.of("reason", "Em bổ sung"),
        uploads);
  }

  private void assertNothingStored(Rejected r) {
    assertThat(count("SELECT count(*) FROM application_appeal WHERE application_id = ?", r.id()))
        .isZero();
    assertThat(
            count(
                "SELECT count(*) FROM audit_event WHERE event_type = 'APPEAL_FILED'"
                    + " AND new_values ->> 'applicationId' = ?",
                r.id().toString()))
        .isZero();
  }

  private Rejected rejected() {
    Student student = eligibleStudent();
    UUID id = submitted(student, openIntake()).id();
    assertThat(reject(id, 1, "Thiếu giấy tờ").status()).isEqualTo(200);
    return new Rejected(student, id);
  }

  private Response appeal(Rejected r, String reason, List<byte[]> contents) {
    return multipart(
        "/api/me/applications/" + r.id() + "/appeals",
        r.student(),
        Map.of("reason", reason),
        contents.stream()
            .map(c -> new MockMultipartFile("files", "giay-to", "application/octet-stream", c))
            .toList());
  }

  private void assertRefused(Rejected r, List<byte[]> contents, String code) {
    Response refused = appeal(r, "Em bổ sung", contents);
    assertThat(refused.status()).isEqualTo(400);
    assertThat(refused.detailFields()).containsExactly("files");
    assertThat(refused.detailCodes()).containsExactly(code);
    assertThat(count("SELECT count(*) FROM application_appeal WHERE application_id = ?", r.id()))
        .isZero();
  }

  private UUID appealOf(UUID application) {
    return jdbc.queryForObject(
        "SELECT id FROM application_appeal WHERE application_id = ?", UUID.class, application);
  }

  private String fileOf(UUID appeal) {
    return asStaff(HttpMethod.GET, files(appeal), null).data().get(0).get("fileId").asText();
  }

  private static String files(UUID appeal) {
    return "/api/appeals/" + appeal + "/files";
  }

  private MockHttpServletResponse open(UUID appeal, String file, RequestPostProcessor caller)
      throws Exception {
    return mvc.perform(MockMvcRequestBuilders.get(files(appeal) + "/" + file).with(caller))
        .andReturn()
        .getResponse();
  }
}
