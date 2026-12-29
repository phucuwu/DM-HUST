package vn.edu.hust.dmhust.modules.application.support;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpMethod;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.modules.housing.support.HousingPrincipals;
import vn.edu.hust.dmhust.modules.identity.contract.Classification;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsAuthentication;

/**
 * Base of the application HTTP tests (S2-F13 slice S3). Intakes are written straight to the
 * database around the fixed clock {@link #NOW}, so the window can be placed exactly; the intake
 * commands are proven by the S1 tests. Each student is a new account with its own eligibility.
 */
public abstract class ApplicationWebIT extends IntakeWebIT {

  /** The stay range of every fixture intake. */
  protected static final LocalDate STAY_START = LocalDate.of(2027, 1, 1);

  protected static final LocalDate STAY_END = LocalDate.of(2027, 6, 30);

  /** A student test caller. */
  protected record Student(UUID id, RequestPostProcessor auth) {}

  /** As {@link #studentWithoutFiles()}, with a file for each priority category. */
  protected Student eligibleStudent() {
    Student student = studentWithoutFiles();
    addFile(student.id(), "disability", NOW.minusSeconds(90 * 86_400));
    addFile(student.id(), "hardship", NOW.minusSeconds(90 * 86_400));
    return student;
  }

  /** An Active student with an approved profile and enrollment STUDYING. */
  protected Student studentWithoutFiles() {
    return student("STUDYING", "APPROVED", true);
  }

  /** The next version in {@code slot}; it replaces the current one, as an upload does. */
  protected UUID addFile(UUID student, String slot, Instant uploadedAt) {
    jdbc.update(
        "UPDATE profile_evidence_file SET superseded_at = ? WHERE account_id = ? AND slot = ?"
            + " AND superseded_at IS NULL AND removed_at IS NULL",
        Timestamp.from(uploadedAt),
        student,
        slot);
    long version =
        1
            + count(
                "SELECT count(*) FROM profile_evidence_file WHERE account_id = ? AND slot = ?",
                student,
                slot);
    byte[] content = ("%PDF-1.4 " + slot + version).getBytes(StandardCharsets.US_ASCII);
    UUID id = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO profile_evidence_file (id, account_id, slot, version, content, content_type,"
            + " size_bytes, sha256, uploaded_at)"
            + " VALUES (?, ?, ?, ?, ?, 'application/pdf', ?, repeat('0', 64), ?)",
        id,
        student,
        slot,
        version,
        content,
        content.length,
        Timestamp.from(uploadedAt));
    return id;
  }

  /** Uploads a PDF to {@code slot} through the profile route of 2.03. */
  protected Response upload(Student student, String slot) {
    return upload(student, slot, "%PDF-1.4 new".getBytes(StandardCharsets.US_ASCII));
  }

  protected Response upload(Student student, String slot, byte[] content) {
    return multipart(
        "/api/me/profile/evidence-files",
        student,
        Map.of("slot", slot),
        List.of(new MockMultipartFile("file", "giay-to.pdf", "application/pdf", content)));
  }

  /** A multipart request of {@code student}. */
  protected Response multipart(
      String path, Student student, Map<String, String> texts, List<MockMultipartFile> files) {
    var request = MockMvcRequestBuilders.multipart(path);
    files.forEach(request::file);
    texts.forEach(request::param);
    request.with(csrf()).with(student.auth());
    try {
      var response = mvc.perform(request).andReturn().getResponse();
      return new Response(
          response.getStatus(), json.readTree(response.getContentAsString(StandardCharsets.UTF_8)));
    } catch (Exception e) {
      throw new IllegalStateException("POST " + path, e);
    }
  }

  /** Removes the current file of {@code slot}. */
  protected void removeFile(UUID student, String slot, Instant removedAt) {
    jdbc.update(
        "UPDATE profile_evidence_file SET removed_at = ? WHERE account_id = ? AND slot = ?"
            + " AND superseded_at IS NULL AND removed_at IS NULL",
        Timestamp.from(removedAt),
        student,
        slot);
  }

  /**
   * A student account with the given enrollment ({@code null} for blank), profile status and
   * account state.
   */
  protected Student student(String enrollment, String profileStatus, boolean active) {
    UUID id = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO user_account (id, login_email, classification, password_hash,"
            + " must_change_password, is_active, deactivated_at, created_at, updated_at, version)"
            + " VALUES (?, ?, 'STUDENT', 'fixture-not-a-hash', false, ?, ?, now(), now(), 0)",
        id,
        "applicant-" + id + "@example.test",
        active,
        active ? null : Timestamp.from(NOW.minusSeconds(3600)));
    boolean reviewed = !profileStatus.equals("PENDING");
    jdbc.update(
        "INSERT INTO student (account_id, student_id, full_name, enrollment_status,"
            + " profile_status, submitted_at, reviewed_at, reviewed_by, reviewed_by_role,"
            + " rejection_reason, created_at, updated_at)"
            + " VALUES (?, ?, 'Fixture Applicant', ?, ?, now(), ?, ?, ?, ?, now(), now())",
        id,
        HousingFixtures.unique("A"),
        enrollment,
        profileStatus,
        reviewed ? Timestamp.from(NOW.minusSeconds(7200)) : null,
        reviewed ? HousingPrincipals.HOUSING_MANAGER.accountId() : null,
        reviewed ? "HOUSING_MANAGER" : null,
        profileStatus.equals("REJECTED") ? "Fixture rejection" : null);
    RequestPostProcessor auth =
        authentication(
            new DmsAuthentication(
                new CurrentAccount(
                    id,
                    UUID.randomUUID(),
                    Classification.STUDENT,
                    Set.of(RoleCode.STUDENT),
                    false)));
    return new Student(id, auth);
  }

  /** A published intake open from a day before {@link #NOW} to ten days after. */
  protected UUID openIntake() {
    return intake(NOW.minusSeconds(86_400), NOW.plusSeconds(10 * 86_400), true, false);
  }

  /** An intake with the given window; review and allocation close follow the window. */
  protected UUID intake(Instant opensAt, Instant closesAt, boolean published, boolean cancelled) {
    UUID id = UUID.randomUUID();
    Instant reviewDeadline = closesAt.plusSeconds(7 * 86_400);
    jdbc.update(
        "INSERT INTO intake (id, name, opens_at, closes_at, stay_start, stay_end,"
            + " review_deadline, allocation_closes_at, eligibility_text, ranking_policy,"
            + " published_at, published_by, cancelled_at, cancelled_by, created_at, created_by,"
            + " version) VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'Sinh viên đang học', 'S2-APP-V1', ?, ?,"
            + " ?, ?, now(), ?, 0)",
        id,
        HousingFixtures.unique("Đợt"),
        Timestamp.from(opensAt),
        Timestamp.from(closesAt),
        STAY_START,
        STAY_END,
        Timestamp.from(reviewDeadline),
        Timestamp.from(reviewDeadline.plusSeconds(14 * 86_400)),
        published ? Timestamp.from(opensAt.minusSeconds(86_400)) : null,
        published ? HousingPrincipals.ACCOMMODATION_STAFF.accountId() : null,
        cancelled ? Timestamp.from(opensAt.minusSeconds(3_600)) : null,
        cancelled ? HousingPrincipals.ACCOMMODATION_STAFF.accountId() : null,
        HousingPrincipals.ACCOMMODATION_STAFF.accountId());
    return id;
  }

  protected static String submitJson(UUID intake, LocalDate start, LocalDate end) {
    return "{\"intakeId\":\""
        + intake
        + "\",\"stayStart\":\""
        + start
        + "\",\"stayEnd\":\""
        + end
        + "\",\"preferences\":\"Gần thư viện\",\"claimsDisability\":false,"
        + "\"claimsHardship\":true,\"declarationAccepted\":true}";
  }

  protected static String submitJson(UUID intake) {
    return submitJson(intake, STAY_START, STAY_END);
  }

  protected static String editJson(long revision, LocalDate start, LocalDate end) {
    return "{\"revision\":"
        + revision
        + ",\"stayStart\":\""
        + start
        + "\",\"stayEnd\":\""
        + end
        + "\",\"preferences\":\"Tầng thấp\",\"claimsDisability\":true,\"claimsHardship\":false}";
  }

  protected Response submit(Student student, String body) {
    return call(HttpMethod.POST, "/api/me/applications", body, student.auth());
  }

  /** A submitted application of {@code student} in {@code intake}. */
  protected Response submitted(Student student, UUID intake) {
    Response r = submit(student, submitJson(intake));
    if (r.status() != 201) {
      throw new IllegalStateException("application not submitted: " + r);
    }
    return r;
  }

  protected Response edit(Student student, UUID id, String body) {
    return call(HttpMethod.PATCH, "/api/me/applications/" + id, body, student.auth());
  }

  protected Response withdraw(Student student, UUID id, long revision, String reason) {
    String body =
        "{\"revision\":"
            + revision
            + (reason == null ? "" : ",\"reason\":\"" + reason + "\"")
            + "}";
    return call(HttpMethod.POST, "/api/me/applications/" + id + "/withdraw", body, student.auth());
  }

  protected Response read(Student student, UUID id) {
    return call(HttpMethod.GET, "/api/me/applications/" + id, null, student.auth());
  }

  protected long applications(UUID student) {
    return count(
        "SELECT count(*) FROM accommodation_application WHERE student_account_id = ?", student);
  }

  /** Sets a status straight in the database, as S4's reviews will. */
  protected void setStatus(UUID application, String status) {
    jdbc.update(
        "UPDATE accommodation_application SET status = ? WHERE id = ?", status, application);
  }

  /** A rejection review and a pending appeal against it (002-09; appeals are filed in S4). */
  protected void pendingAppeal(UUID application) {
    setStatus(application, "REJECTED");
    UUID review = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO application_review (id, application_id, application_revision, decision,"
            + " reason, disability_point, hardship_point, decided_by, decided_at,"
            + " appeal_open_until) VALUES (?, ?, 1, 'REJECTED', 'Thiếu giấy tờ', 0, 0, ?, ?, ?)",
        review,
        application,
        HousingPrincipals.ACCOMMODATION_STAFF.accountId(),
        Timestamp.from(NOW.minusSeconds(3_600)),
        Timestamp.from(NOW.plusSeconds(7 * 86_400)));
    jdbc.update(
        "INSERT INTO application_appeal (id, rejection_review_id, application_id, reason,"
            + " filed_at, status) VALUES (?, ?, ?, 'Tôi có giấy tờ', ?, 'PENDING')",
        UUID.randomUUID(),
        review,
        application,
        Timestamp.from(NOW.minusSeconds(1_800)));
  }

  // Staff review and appeals (slice S4) ----------------------------------------------------------

  protected static long revision(Response r) {
    return r.data().get("revision").asLong();
  }

  protected Response staffRead(UUID application) {
    return asStaff(HttpMethod.GET, "/api/applications/" + application, null);
  }

  protected Response approve(UUID application, long revision, int disability, int hardship) {
    return approve(
        HousingPrincipals.ACCOMMODATION_STAFF.auth(), application, revision, disability, hardship);
  }

  protected Response approve(
      RequestPostProcessor staff, UUID application, long revision, int disability, int hardship) {
    return approve(
        staff,
        application,
        revision,
        disability,
        hardship,
        currentRefs(application, disability, hardship));
  }

  /** An approval with the given {@link #ref references}. */
  protected Response approve(
      UUID application, long revision, int disability, int hardship, String refs) {
    return approve(
        HousingPrincipals.ACCOMMODATION_STAFF.auth(),
        application,
        revision,
        disability,
        hardship,
        refs);
  }

  private Response approve(
      RequestPostProcessor staff,
      UUID application,
      long revision,
      int disability,
      int hardship,
      String refs) {
    return call(
        HttpMethod.POST,
        "/api/applications/" + application + "/approve",
        "{\"revision\":"
            + revision
            + ",\"disabilityPoint\":"
            + disability
            + ",\"hardshipPoint\":"
            + hardship
            + ",\"evidenceRefs\":["
            + refs
            + "]}",
        staff);
  }

  /** One element of {@code evidenceRefs}. */
  protected static String ref(UUID file, int version) {
    return "{\"fileId\":\"" + file + "\",\"version\":" + version + "}";
  }

  /** The student's current files of each category that gets a point. */
  private String currentRefs(UUID application, int disability, int hardship) {
    return String.join(
        ",",
        jdbc.query(
            "SELECT f.id, f.version FROM profile_evidence_file f"
                + " JOIN accommodation_application a ON a.student_account_id = f.account_id"
                + " WHERE a.id = ? AND f.superseded_at IS NULL AND f.removed_at IS NULL"
                + " AND ((? = 1 AND f.slot LIKE 'disability%')"
                + " OR (? = 1 AND f.slot LIKE 'hardship%'))",
            (rs, n) -> ref(rs.getObject(1, UUID.class), rs.getInt(2)),
            application,
            disability,
            hardship));
  }

  protected Response reject(UUID application, long revision, String reason) {
    return asStaff(
        HttpMethod.POST,
        "/api/applications/" + application + "/reject",
        "{\"revision\":"
            + revision
            + (reason == null ? "" : ",\"reason\":\"" + reason + "\"")
            + "}");
  }

  protected Response fileAppeal(Student student, UUID application, String reason) {
    return call(
        HttpMethod.POST,
        "/api/me/applications/" + application + "/appeals",
        "{\"reason\":\"" + reason + "\"}",
        student.auth());
  }

  protected Response uphold(RequestPostProcessor staff, UUID appeal, int disability, int hardship) {
    UUID application =
        jdbc.queryForObject(
            "SELECT application_id FROM application_appeal WHERE id = ?", UUID.class, appeal);
    return uphold(
        staff, appeal, disability, hardship, currentRefs(application, disability, hardship));
  }

  protected Response uphold(
      RequestPostProcessor staff, UUID appeal, int disability, int hardship, String refs) {
    return call(
        HttpMethod.POST,
        "/api/appeals/" + appeal + "/uphold",
        "{\"decisionNote\":\"Đủ căn cứ\",\"disabilityPoint\":"
            + disability
            + ",\"hardshipPoint\":"
            + hardship
            + ",\"evidenceRefs\":["
            + refs
            + "]}",
        staff);
  }

  protected Response dismiss(RequestPostProcessor staff, UUID appeal, String note) {
    return call(
        HttpMethod.POST,
        "/api/appeals/" + appeal + "/dismiss",
        note == null ? "{}" : "{\"decisionNote\":\"" + note + "\"}",
        staff);
  }

  /**
   * A rejected application of a new eligible student with a pending appeal, filed through the API.
   */
  protected record Appealed(Student student, UUID application, UUID appeal) {}

  protected Appealed appealed(UUID intake) {
    Student student = eligibleStudent();
    Response s = submitted(student, intake);
    UUID application = s.id();
    if (reject(application, revision(s), "Thiếu giấy tờ").status() != 200) {
      throw new IllegalStateException("not rejected");
    }
    if (fileAppeal(student, application, "Tôi có giấy tờ").status() != 201) {
      throw new IllegalStateException("appeal not filed");
    }
    UUID appeal =
        jdbc.queryForObject(
            "SELECT id FROM application_appeal WHERE application_id = ?", UUID.class, application);
    return new Appealed(student, application, appeal);
  }

  /** Another Active Accommodation Staff account. */
  protected RequestPostProcessor otherStaff() {
    UUID id = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO user_account (id, login_email, classification, full_name, password_hash,"
            + " must_change_password, created_at, updated_at, version)"
            + " VALUES (?, ?, 'STAFF', 'Other staff', 'fixture-not-a-hash', false, now(), now(), 0)",
        id,
        "staff-" + id + "@example.test");
    return new HousingPrincipals.Principal(
            "otherStaff", id, java.util.List.of("ACCOMMODATION_STAFF"))
        .auth();
  }

  /**
   * Moves an intake's window so that it closed at {@code closesAt}: review deadline a week later,
   * allocation close two weeks after that.
   */
  protected void closeWindow(UUID intake, Instant closesAt, Instant reviewDeadline) {
    Instant opensAt = closesAt.minusSeconds(20 * 86_400);
    jdbc.update(
        "UPDATE intake SET opens_at = ?, closes_at = ?, review_deadline = ?,"
            + " allocation_closes_at = ?, published_at = ? WHERE id = ?",
        Timestamp.from(opensAt),
        Timestamp.from(closesAt),
        Timestamp.from(reviewDeadline),
        Timestamp.from(reviewDeadline.plusSeconds(14 * 86_400)),
        Timestamp.from(opensAt.minusSeconds(86_400)),
        intake);
  }

  protected void setEnrollment(UUID student, String enrollment) {
    jdbc.update(
        "UPDATE student SET enrollment_status = ? WHERE account_id = ?", enrollment, student);
  }

  protected String status(UUID application) {
    return scalar("SELECT status FROM accommodation_application WHERE id = ?", application);
  }

  protected long reviews(UUID application) {
    return count("SELECT count(*) FROM application_review WHERE application_id = ?", application);
  }
}
