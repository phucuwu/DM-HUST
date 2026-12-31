package vn.edu.hust.dmhust.system;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Tag;
import org.springframework.beans.factory.ListableBeanFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.accommodation.application.clearance.ManageClearanceHandler;
import vn.edu.hust.dmhust.modules.application.application.allocationqueue.ManageQueueCalculationHandler;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.notification.application.notice.ManageNoticeHandler;
import vn.edu.hust.dmhust.platform.scheduling.SingleRunJobs;
import vn.edu.hust.dmhust.support.IdentityFixtures;
import vn.edu.hust.dmhust.support.PostgresIT;
import vn.edu.hust.dmhust.support.SharedPostgres;
import vn.edu.hust.dmhust.system.Actor.Reply;

/**
 * Base of the S3-F22 system tests (research R-01): the whole application on a real PostgreSQL 17,
 * driven over HTTP through the production security chain by {@link Actor}s holding real cookies and
 * CSRF tokens, with a {@link JourneyClock} the test moves. Every system IT shares this one Spring
 * context and one database of its own: rows written centuries ahead would break the integration
 * tests that run later on the shared database, and the order of test classes is not fixed.
 *
 * <p>Only staff accounts come from {@link IdentityFixtures} (the journey's precondition, AC-001-01:
 * "a fresh database with only the bootstrap administrator and the journey's staff accounts"); every
 * student is created by self-registration. All other data is created through routes.
 *
 * <p>Each journey takes its own calendar year from {@value #FIRST_YEAR} on, far after the years
 * other integration tests use, so the ranked queue (one list over every intake whose allocation is
 * still open) and the intake window-overlap rule see only this journey's intake, without any
 * cleanup write. Years only grow, so the shared clock never moves backwards.
 */
@AutoConfigureMockMvc
@Import(JourneyClock.Config.class)
@Tag("system")
public abstract class SystemIT extends PostgresIT {

  static final int FIRST_YEAR = 2600;

  /** Over {@code DB_URL} of {@link PostgresIT}, which stays the shared database. */
  @DynamicPropertySource
  static void ownDatabase(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", () -> OwnDatabase.URL);
  }

  /** Created once, when the first system context starts. */
  private static final class OwnDatabase {
    static final String URL = SharedPostgres.freshDatabase();
  }

  private static final AtomicInteger YEARS = new AtomicInteger(FIRST_YEAR);

  protected static final String PASSWORD = "a long passphrase for the journey";

  protected static final byte[] PDF =
      "%PDF-1.4 system-test evidence".getBytes(StandardCharsets.US_ASCII);

  @Autowired protected MockMvc mvc;
  @Autowired protected ObjectMapper json;
  @Autowired protected JdbcTemplate jdbc;
  @Autowired protected JourneyClock clock;

  @Autowired
  @Qualifier("requestMappingHandlerMapping")
  protected RequestMappingHandlerMapping mappings;

  @Autowired private ManageQueueCalculationHandler calculations;
  @Autowired private ManageNoticeHandler notices;
  @Autowired private ObjectProvider<ManageClearanceHandler> clearances;
  @Autowired private SingleRunJobs singleRun;
  @Autowired private ListableBeanFactory beans;

  @Value("${dms.notification.polling.finance-enabled:false}")
  private boolean financeFeed;

  private JourneySupport journey;

  /** The journey support over the shared step log. */
  protected JourneySupport journey() {
    if (journey == null) {
      journey =
          new JourneySupport(
              JourneySupport.sharedLog(),
              mappings,
              clock,
              new JourneySupport.Jobs(
                  calculations,
                  notices,
                  clearances.getIfAvailable(),
                  singleRun,
                  beans,
                  financeFeed));
    }
    return journey;
  }

  // Actors ----------------------------------------------------------------------------------------

  protected static String email(String prefix) {
    return IdentityFixtures.email("sys-" + prefix);
  }

  /** A staff account written by the fixture, signed in through the login route. */
  protected Actor staff(String name, RoleCode... roles) {
    String email = email(name);
    new IdentityFixtures(jdbc).staff(email, PASSWORD, false, roles);
    Actor actor = new Actor(mvc, json, name, email, PASSWORD);
    assertThat(actor.signIn().status()).as("%s signs in", name).isEqualTo(200);
    return actor;
  }

  /** A browser with no account yet; register it with {@link #register}. */
  protected Actor newcomer(String name) {
    return new Actor(mvc, json, name, email(name), PASSWORD);
  }

  /** {@code POST /api/auth/register} by {@code student}'s browser (S1-F02 US-010). */
  protected Reply register(Actor student) {
    Reply reply =
        student.post("/api/auth/register", Map.of("email", student.email(), "password", PASSWORD));
    if (reply.status() == 201) {
      student.accountId(reply.id("accountId"));
    }
    return reply;
  }

  /** Signs every actor in again, after the clock moved past their 10-minute access tokens. */
  protected static void signInAgain(Actor... actors) {
    for (Actor actor : actors) {
      assertThat(actor.signIn().status()).as("%s signs in again", actor.name()).isEqualTo(200);
    }
  }

  // Profile (S1-F02 US-013, S2-F12) ----------------------------------------------------------

  protected static String uniqueStudentId() {
    return "S" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
  }

  protected static Map<String, Object> profile(String studentId, String fullName) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("studentId", studentId);
    body.put("fullName", fullName);
    body.put("faculty", "Công nghệ Thông tin");
    body.put("enrollmentStatus", "STUDYING");
    body.put("gender", "FEMALE");
    return body;
  }

  protected Reply submitProfile(Actor student, String studentId, String fullName) {
    return student.put("/api/me/student-profile", profile(studentId, fullName));
  }

  protected Reply approveProfile(Actor staff, UUID studentAccount, long version) {
    return staff.post(
        "/api/student-profiles/" + studentAccount + "/approve", Map.of("version", version));
  }

  protected Reply uploadEvidence(Actor student, String slot) {
    return student.upload(
        "/api/me/profile/evidence-files",
        new MockMultipartFile("file", "giay-xac-nhan.pdf", "application/pdf", PDF),
        Map.of("slot", slot));
  }

  /** A registered, signed-in student whose profile Accommodation Staff approved, by routes only. */
  protected Actor approvedStudent(String name, Actor reviewer) {
    Actor student = newcomer(name);
    assertThat(register(student).status()).as("%s registers", name).isEqualTo(201);
    assertThat(student.signIn().status()).isEqualTo(200);
    Reply submitted = submitProfile(student, uniqueStudentId(), "Sinh viên " + name);
    assertThat(submitted.status()).as(submitted.toString()).isEqualTo(200);
    Reply approved =
        approveProfile(reviewer, student.accountId(), submitted.data().get("version").asLong());
    assertThat(approved.status()).as(approved.toString()).isEqualTo(200);
    return student;
  }

  // Housing (S1-F04, S2-F12 N-11) -----------------------------------------------------------

  /** A building, a room type and one room, created by the Housing Manager. */
  protected record Housing(UUID building, UUID roomType, UUID room) {}

  protected static String code(String prefix) {
    return prefix + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase();
  }

  protected Housing housing(Actor manager, int bedCapacity, long monthlyRent) {
    Reply building =
        manager.post(
            "/api/buildings",
            Map.of("code", code("SB"), "address", "1 Đại Cồ Việt", "floorCount", 5));
    assertThat(building.status()).as(building.toString()).isEqualTo(201);
    Reply type =
        manager.post(
            "/api/room-types",
            Map.of("name", code("Phòng "), "bedCapacity", bedCapacity, "monthlyRent", monthlyRent));
    assertThat(type.status()).as(type.toString()).isEqualTo(201);
    Reply room =
        manager.post(
            "/api/rooms",
            Map.of(
                "buildingId",
                building.id("id").toString(),
                "floor",
                "2",
                "roomNumber",
                code("2"),
                "roomTypeId",
                type.id("id").toString()));
    assertThat(room.status()).as(room.toString()).isEqualTo(201);
    return new Housing(building.id("id"), type.id("id"), room.id("id"));
  }

  /** {@code assigner} puts {@code building} in {@code operator}'s scope (no self-assignment). */
  protected void giveBuilding(Actor assigner, Actor operator, UUID building) {
    Reply changed =
        assigner.put(
            "/api/staff-building-access/" + operator.accountId(),
            Map.of(
                "add",
                List.of(building.toString()),
                "remove",
                List.of(),
                "reason",
                "System-test journey"));
    assertThat(changed.status()).as(changed.toString()).isEqualTo(200);
  }

  // Intake and applications (S2-F13) ------------------------------------------------------------

  /** The dates of one journey, all in a year of its own. */
  protected record Timeline(int year) {

    LocalDateTime setUp() {
      return LocalDateTime.of(year, 1, 2, 9, 0);
    }

    LocalDateTime opens() {
      return LocalDateTime.of(year, 1, 5, 8, 0);
    }

    LocalDateTime inWindow() {
      return LocalDateTime.of(year, 1, 6, 10, 0);
    }

    LocalDateTime closes() {
      return LocalDateTime.of(year, 1, 10, 17, 0);
    }

    LocalDateTime review() {
      return LocalDateTime.of(year, 1, 11, 10, 0);
    }

    LocalDateTime reviewDeadline() {
      return LocalDateTime.of(year, 1, 12, 17, 0);
    }

    LocalDateTime allocation() {
      return LocalDateTime.of(year, 1, 13, 10, 0);
    }

    LocalDateTime allocationCloses() {
      return LocalDateTime.of(year, 1, 25, 17, 0);
    }

    LocalDate stayStart() {
      return LocalDate.of(year, 2, 1);
    }

    LocalDate stayEnd() {
      return LocalDate.of(year, 6, 30);
    }

    LocalDateTime arrival() {
      return LocalDateTime.of(year, 2, 1, 10, 0);
    }
  }

  /** A new timeline in a year no other journey of this JVM uses. */
  protected static Timeline newTimeline() {
    return new Timeline(YEARS.incrementAndGet());
  }

  protected Reply createIntake(Actor staff, Timeline t) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("name", "Đợt hệ thống " + t.year());
    body.put("opensAt", JourneySupport.vietnam(t.opens()).toString());
    body.put("closesAt", JourneySupport.vietnam(t.closes()).toString());
    body.put("stayStart", t.stayStart().toString());
    body.put("stayEnd", t.stayEnd().toString());
    body.put("reviewDeadline", JourneySupport.vietnam(t.reviewDeadline()).toString());
    body.put("allocationClosesAt", JourneySupport.vietnam(t.allocationCloses()).toString());
    body.put("eligibilityText", "Sinh viên đang học");
    body.put(
        "documentRules",
        Map.of(
            "DISABILITY", List.of("Giấy xác nhận khuyết tật"),
            "FINANCIAL_HARDSHIP", List.of("Giấy xác nhận hộ nghèo")));
    return staff.post("/api/intakes", body);
  }

  protected Reply publishIntake(Actor staff, UUID intake, long version) {
    return staff.post("/api/intakes/" + intake + "/publish", Map.of("version", version));
  }

  /** Created and published through the routes. */
  protected UUID publishedIntake(Actor staff, Timeline t) {
    Reply created = createIntake(staff, t);
    assertThat(created.status()).as(created.toString()).isEqualTo(201);
    Reply published =
        publishIntake(staff, created.id("id"), created.data().get("version").asLong());
    assertThat(published.status()).as(published.toString()).isEqualTo(200);
    return created.id("id");
  }

  protected Reply apply(Actor student, UUID intake, Timeline t, boolean claimsHardship) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("intakeId", intake.toString());
    body.put("stayStart", t.stayStart().toString());
    body.put("stayEnd", t.stayEnd().toString());
    body.put("preferences", "Gần thư viện");
    body.put("claimsDisability", false);
    body.put("claimsHardship", claimsHardship);
    body.put("declarationAccepted", true);
    return student.post("/api/me/applications", body);
  }

  /** Approval with the hardship point backed by {@code evidence}, or with no point. */
  protected Reply approveApplication(
      Actor staff, UUID application, long revision, UUID evidenceFile, Integer evidenceVersion) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("revision", revision);
    body.put("disabilityPoint", 0);
    body.put("hardshipPoint", evidenceFile == null ? 0 : 1);
    body.put(
        "evidenceRefs",
        evidenceFile == null
            ? List.of()
            : List.of(Map.of("fileId", evidenceFile.toString(), "version", evidenceVersion)));
    return staff.post("/api/applications/" + application + "/approve", body);
  }

  protected Reply candidates(Actor staff, UUID room) {
    return staff.get("/api/allocation-candidates?roomId=" + room);
  }

  protected Reply allocate(Actor staff, UUID room, UUID application, long revision) {
    return staff.post(
        "/api/room-assignments",
        Map.of(
            "roomId", room.toString(),
            "applicationId", application.toString(),
            "applicationRevision", revision));
  }

  protected long count(String sql, Object... args) {
    Long n = jdbc.queryForObject(sql, Long.class, args);
    return n == null ? 0 : n;
  }
}
