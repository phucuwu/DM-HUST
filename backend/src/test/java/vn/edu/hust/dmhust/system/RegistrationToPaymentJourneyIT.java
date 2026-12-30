package vn.edu.hust.dmhust.system;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.modules.notification.contract.AccommodationOutcomeFeed;
import vn.edu.hust.dmhust.system.Actor.Reply;
import vn.edu.hust.dmhust.system.JourneySupport.Route;

/**
 * Journey J1, registration to payment (US-S3-F22-001; tasks T007 to T013), over HTTP only.
 *
 * <p>Student S registers, signs in with real cookies and CSRF, and is taken through profile,
 * application, ranking, allocation and check-in by staff acting through their routes. A second
 * student T registers and has an approved profile but takes no part; T must get no notice and is
 * refused on every one of S's records. The ranking and notice-feed jobs run through their own entry
 * points ({@link JourneySupport}). Billing (J1.6) and payment (J1.7, J1.8) have no route on this
 * commit, so those cases are checked against the request mappings and BLOCKED, never simulated by a
 * handler call or a database write.
 *
 * <p>Profile evidence: the pre-approval gate (AC-S1-F02-013-01) lets a student whose profile is not
 * approved call only the profile routes, so the evidence file is uploaded right after approval and
 * before the application, within J1.1 to J1.2; the refused early upload is asserted in J1.1.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class RegistrationToPaymentJourneyIT extends SystemIT {

  /** The S2-F15 billing-batch routes (contracts/http-api.md of 015, OPEN-7). */
  static final Route[] BILLING =
      new Route[] {
        new Route("POST", "/api/finance/billing-batches"),
        new Route("GET", "/api/finance/billing-batches/{batchId}"),
        new Route("POST", "/api/finance/billing-batches/{batchId}/issue")
      };

  /** The S2-F16 student routes of J1.7 (016 http-handoff, OPEN-2). */
  static final Route[] CLAIM =
      new Route[] {
        new Route("GET", "/api/me/invoices/{id}"),
        new Route("POST", "/api/me/invoices/{id}/payment-claims")
      };

  /** The S2-F16 Finance route of J1.8. */
  static final Route[] RECEIPT =
      new Route[] {new Route("POST", "/api/finance/payment-claims/{id}/confirm")};

  private static final long MONTHLY_RENT = 600_000;

  @Autowired private ObjectProvider<AccommodationOutcomeFeed> accommodationFeed;

  private final Timeline t = newTimeline();

  private Actor manager;
  private Actor reviewer;
  private Actor assigner;
  private Actor s;
  private Actor other;
  private Actor finance;

  private String studentId;
  private long profileVersion;
  private UUID evidenceFile;
  private int evidenceVersion;
  private Housing housing;
  private UUID intake;
  private UUID application;
  private long applicationRevision;
  private UUID assignment;
  private final List<UUID> notices = new ArrayList<>();

  /** What T got back for each of S's records, probed after each step that ran (TC-001-22). */
  private record Probe(String stage, String request, int expected, Reply foreign, Reply missing) {}

  private final List<Probe> probes = new ArrayList<>();

  private void signInEveryone() {
    signInAgain(manager, reviewer, assigner, s, other);
  }

  @Test
  @Order(1)
  @Tag("AC-S3-F22-001-01")
  void j11TheStudentRegistersSignsInAndSubmitsTheProfile() {
    // TC-S3-F22-001-01
    journey().requireRoutes(JourneySupport.TC_01);
    journey().moveClockTo(t.setUp());
    manager = staff("manager", RoleCode.HOUSING_MANAGER);
    reviewer = staff("reviewer", RoleCode.ACCOMMODATION_STAFF);
    assigner = staff("assigner", RoleCode.ACCOMMODATION_STAFF);

    s = newcomer("student-s");
    Reply registered = register(s);
    assertThat(registered.status()).as(registered.toString()).isEqualTo(201);
    assertThat(s.signIn().status()).as("S signs in by the login route").isEqualTo(200);
    Reply me = s.get("/api/me");
    assertThat(me.status()).isEqualTo(200);
    assertThat(me.data().get("accountId").asText()).isEqualTo(s.accountId().toString());
    assertThat(me.data().get("classification").asText()).isEqualTo("STUDENT");

    // Before approval only the profile routes are open (AC-S1-F02-013-01).
    Reply early = uploadEvidence(s, "hardship");
    assertThat(early.status()).isEqualTo(403);
    assertThat(early.errorCode()).isEqualTo("PROFILE_NOT_APPROVED");

    studentId = uniqueStudentId();
    Reply submitted = submitProfile(s, studentId, "Nguyễn Thị Hệ Thống");
    assertThat(submitted.status()).as(submitted.toString()).isEqualTo(200);
    assertThat(submitted.data().get("status").asText()).isEqualTo("PENDING");
    profileVersion = submitted.data().get("version").asLong();
    Reply own = s.get("/api/me/student-profile");
    assertThat(own.status()).isEqualTo(200);
    assertThat(own.data().get("studentId").asText()).isEqualTo(studentId);

    // T registers the same way; it takes no further part in the journey.
    other = newcomer("student-t");
    assertThat(register(other).status()).isEqualTo(201);
    assertThat(other.signIn().status()).isEqualTo(200);
    Reply otherProfile = submitProfile(other, uniqueStudentId(), "Trần Văn Khác");
    assertThat(otherProfile.status()).isEqualTo(200);
    Reply otherApproved =
        approveProfile(reviewer, other.accountId(), otherProfile.data().get("version").asLong());
    assertThat(otherApproved.status()).isEqualTo(200);

    probe("J1.1", HttpMethod.GET, "/api/students/%s", s.accountId(), null, 403);
    journey().pass(JourneySupport.TC_01);
  }

  @Test
  @Order(2)
  @Tag("AC-S3-F22-001-01")
  void j12AccommodationStaffApproveTheProfile() {
    // TC-S3-F22-001-02
    journey().requirePassed(JourneySupport.TC_02, JourneySupport.TC_01);
    Reply approved = approveProfile(reviewer, s.accountId(), profileVersion);
    assertThat(approved.status()).as(approved.toString()).isEqualTo(200);
    assertThat(approved.data().get("status").asText()).isEqualTo("APPROVED");
    assertThat(s.get("/api/me").data().get("profileStatus").asText()).isEqualTo("APPROVED");

    Reply uploaded = uploadEvidence(s, "hardship");
    assertThat(uploaded.status()).as(uploaded.toString()).isEqualTo(201);
    evidenceFile = uploaded.id("fileId");
    evidenceVersion = uploaded.data().get("version").asInt();
    assertThat(evidenceVersion).isEqualTo(1);
    Reply files = s.get("/api/me/profile/evidence-files");
    assertThat(files.status()).isEqualTo(200);
    assertThat(files.data()).hasSize(1);

    probe(
        "J1.2",
        HttpMethod.GET,
        "/api/me/profile/evidence-files/%s/content",
        evidenceFile,
        null,
        404);
    journey().pass(JourneySupport.TC_02);
  }

  @Test
  @Order(3)
  @Tag("AC-S3-F22-001-01")
  void j13StaffPublishAnIntakeAndTheStudentApplies() {
    // TC-S3-F22-001-03
    journey().requirePassed(JourneySupport.TC_03, JourneySupport.TC_02);
    housing = housing(manager, 2, MONTHLY_RENT);
    giveBuilding(assigner, reviewer, housing.building());
    intake = publishedIntake(reviewer, t);

    journey().moveClockTo(t.inWindow());
    signInEveryone();
    Reply open = s.get("/api/me/intakes");
    assertThat(open.status()).as(open.toString()).isEqualTo(200);
    assertThat(open.raw()).contains(intake.toString());

    Reply submitted = apply(s, intake, t, true);
    assertThat(submitted.status()).as(submitted.toString()).isEqualTo(201);
    application = submitted.id("id");
    assertThat(submitted.data().get("status").asText()).isEqualTo("SUBMITTED");
    Reply own = s.get("/api/me/applications/" + application);
    assertThat(own.status()).isEqualTo(200);
    assertThat(own.data().get("intakeId").asText()).isEqualTo(intake.toString());

    probe("J1.3", HttpMethod.GET, "/api/me/applications/%s", application, null, 404);
    probe("J1.3", HttpMethod.GET, "/api/applications/%s", application, null, 403);
    journey().pass(JourneySupport.TC_03);
  }

  @Test
  @Order(4)
  @Tag("AC-S3-F22-001-01")
  void j14StaffApproveTheRankingJobRunsAndTheBedIsAllocatedBeforeTheCutoff() {
    // TC-S3-F22-001-04
    journey().requirePassed(JourneySupport.TC_04, JourneySupport.TC_03);
    journey().moveClockTo(t.review());
    signInEveryone();
    Reply read = reviewer.get("/api/applications/" + application);
    assertThat(read.status()).as(read.toString()).isEqualTo(200);
    Reply approved =
        approveApplication(
            reviewer,
            application,
            read.data().get("revision").asLong(),
            evidenceFile,
            evidenceVersion);
    assertThat(approved.status()).as(approved.toString()).isEqualTo(200);
    assertThat(approved.data().get("status").asText()).isEqualTo("APPROVED");

    // After the review deadline the ranking job records the intake's first ranking (S2-F13 006-02).
    journey().moveClockTo(t.allocation());
    signInEveryone();
    String ranked =
        "SELECT count(*) FROM queue_calculation WHERE intake_id = ? AND trigger = 'INITIAL_RANKING'";
    assertThat(count(ranked, intake)).as("not ranked before the job").isZero();
    journey().runInitialRanking();
    assertThat(count(ranked, intake)).as("ranked once by the job").isEqualTo(1);

    Reply queue = reviewer.get("/api/allocation-candidates?roomId=" + housing.room());
    assertThat(queue.status()).as(queue.toString()).isEqualTo(200);
    assertThat(queue.data().get("firstQualifyingApplicationId").asText())
        .isEqualTo(application.toString());
    JsonNode top = queue.data().get("items").get(0);
    assertThat(top.get("applicationId").asText()).isEqualTo(application.toString());
    assertThat(top.get("score").asInt()).as("the hardship point").isEqualTo(1);
    assertThat(top.get("result").asText()).isEqualTo("QUALIFIES");
    assertThat(top.get("allocationClosesAt").asText())
        .as("the published cutoff, still ahead")
        .isEqualTo(JourneySupport.vietnam(t.allocationCloses()).toString());
    applicationRevision = top.get("applicationRevision").asLong();

    Reply allocated = allocate(reviewer, housing.room(), application, applicationRevision);
    assertThat(allocated.status()).as(allocated.toString()).isEqualTo(201);
    assignment = allocated.id("id");
    assertThat(allocated.data().get("status").asText()).isEqualTo("ALLOCATED");
    assertThat(allocated.data().get("startDate").asText()).isEqualTo(t.stayStart().toString());
    assertThat(allocated.data().get("student").get("accountId").asText())
        .isEqualTo(s.accountId().toString());
    Reply mine = s.get("/api/me/room-assignments/" + assignment);
    assertThat(mine.status()).isEqualTo(200);
    assertThat(mine.data().get("status").asText()).isEqualTo("ALLOCATED");

    probe("J1.4", HttpMethod.GET, "/api/me/room-assignments/%s", assignment, null, 404);
    probe("J1.4", HttpMethod.GET, "/api/room-assignments/%s", assignment, null, 403);
    journey().pass(JourneySupport.TC_04);
  }

  @Test
  @Order(5)
  @Tag("AC-S3-F22-001-01")
  void j15StaffCheckTheStudentIn() {
    // TC-S3-F22-001-05
    journey().requirePassed(JourneySupport.TC_05, JourneySupport.TC_04);
    journey().moveClockTo(t.arrival());
    signInEveryone();
    Reply checkedIn = reviewer.post("/api/room-assignments/" + assignment + "/check-in", "{}");
    assertThat(checkedIn.status()).as(checkedIn.toString()).isEqualTo(200);
    assertThat(checkedIn.data().get("alreadyCompleted").asBoolean()).isFalse();
    assertThat(checkedIn.data().get("assignment").get("status").asText()).isEqualTo("CHECKED_IN");
    Reply mine = s.get("/api/me/room-assignments/" + assignment);
    assertThat(mine.data().get("status").asText()).isEqualTo("CHECKED_IN");

    probe("J1.5", HttpMethod.GET, "/api/me/room-assignments/%s", assignment, null, 404);
    journey().pass(JourneySupport.TC_05);
  }

  @Test
  @Order(6)
  @Tag("AC-S3-F22-001-03")
  void eachOutcomeOfTheStepsThatRanReachesTheStudentOnceAndTheOtherStudentNone() {
    // TC-S3-F22-001-21
    journey()
        .requirePassed(
            JourneySupport.TC_21, JourneySupport.TC_03, JourneySupport.TC_04, JourneySupport.TC_05);
    journey().pollNoticeFeeds();
    journey().pollNoticeFeeds(); // a second run creates nothing more (one notice per outcome)
    boolean residencyFeed = accommodationFeed.getIfAvailable() != null;

    // In-scope outcomes of J1.1 to J1.5 (S2-F17 AC-001-01): the application approved and the room
    // allocated. A profile review, an intake and a check-in create none.
    Reply inbox = s.get("/api/me/notices?size=100");
    assertThat(inbox.status()).as(inbox.toString()).isEqualTo(200);
    List<JsonNode> approvedNotices = new ArrayList<>();
    List<JsonNode> allocatedNotices = new ArrayList<>();
    List<String> kinds = new ArrayList<>();
    inbox
        .data()
        .get("items")
        .forEach(n -> {
          kinds.add(n.get("kind").asText());
          notices.add(UUID.fromString(n.get("id").asText()));
          if (n.get("kind").asText().equals("APPLICATION_APPROVED")) {
            approvedNotices.add(n);
          } else if (n.get("kind").asText().equals("ROOM_ALLOCATED")) {
            allocatedNotices.add(n);
          }
        });
    assertThat(kinds)
        .as("only in-scope kinds")
        .isSubsetOf("APPLICATION_APPROVED", "ROOM_ALLOCATED");
    assertThat(approvedNotices).as("one notice for the approval").hasSize(1);
    assertThat(approvedNotices.getFirst().get("recordType").asText()).isEqualTo("APPLICATION");
    assertThat(approvedNotices.getFirst().get("recordRef").asText())
        .isEqualTo(application.toString());
    assertThat(allocatedNotices)
        .as("one notice for the allocation when the residency feed is wired, else none")
        .hasSize(residencyFeed ? 1 : 0);
    assertThat(inbox.data().get("totalElements").asLong()).isEqualTo(kinds.size());
    assertThat(inbox.data().get("unreadCount").asLong()).isEqualTo(kinds.size());

    Reply none = other.get("/api/me/notices?size=100");
    assertThat(none.status()).isEqualTo(200);
    assertThat(none.data().get("totalElements").asLong()).isZero();
    assertThat(none.data().get("items")).isEmpty();

    // NoticeFeedJobs.pollResidency reads S2-F14's outcomes through AccommodationOutcomeFeed; with
    // no
    // implementation of it in the application, the allocation notice cannot be produced.
    journey()
        .requirePresent(
            JourneySupport.TC_21,
            residencyFeed,
            "AccommodationOutcomeFeed implementation (S2-F14 residency outcomes for"
                + " NoticeFeedJobs.pollResidency, S2-F17 producer-contracts.md)");
    // S2-F14 C-11 / S2-F17 record 26 Q13-A-2: an allocation links to ROOM_ASSIGNMENT, the
    // assignment id (AccommodationOutcomeFeedAdapter); a check-in is not sent.
    assertThat(allocatedNotices.getFirst().get("recordType").asText()).isEqualTo("ROOM_ASSIGNMENT");
    assertThat(allocatedNotices.getFirst().get("recordRef").asText())
        .isEqualTo(assignment.toString());
    journey().pass(JourneySupport.TC_21);
  }

  @Test
  @Order(7)
  @Tag("AC-S3-F22-001-04")
  void theOtherStudentIsRefusedOnEveryRecordOfTheJourneyAndNothingChanges() {
    // TC-S3-F22-001-22
    journey()
        .requirePassed(
            JourneySupport.TC_22,
            JourneySupport.TC_01,
            JourneySupport.TC_03,
            JourneySupport.TC_04,
            JourneySupport.TC_05);
    assertThat(notices).as("S's notices were read in TC-001-21").isNotEmpty();
    for (UUID notice : notices) {
      probe("J1.9", HttpMethod.POST, "/api/me/notices/%s/read", notice, null, 404);
      probe("J1.9", HttpMethod.POST, "/api/me/notices/%s/open", notice, null, 404);
    }
    probe(
        "J1.5",
        HttpMethod.POST,
        "/api/me/room-assignments/%s/cancellation-requests",
        assignment,
        Map.of("reason", "Không phải của tôi"),
        404);
    probe(
        "J1.5",
        HttpMethod.POST,
        "/api/me/applications/%s/withdraw",
        application,
        Map.of("revision", applicationRevision),
        404);

    assertThat(probes).hasSizeGreaterThanOrEqualTo(10);
    for (Probe p : probes) {
      String what = p.stage() + " " + p.request();
      assertThat(p.foreign().status()).as(what + ": " + p.foreign()).isEqualTo(p.expected());
      assertThat(p.foreign().errorCode())
          .as(what + ": answered exactly as a missing record")
          .isEqualTo(p.missing().errorCode());
      assertThat(p.missing().status()).as(what).isEqualTo(p.expected());
      assertThat(p.foreign().raw())
          .as(what + ": no record content")
          .doesNotContain(s.accountId().toString())
          .doesNotContain(studentId)
          .doesNotContain("Nguyễn Thị Hệ Thống")
          .doesNotContain("\"success\":true");
    }

    // S's records are unchanged by T's attempts.
    Reply mine = s.get("/api/me/room-assignments/" + assignment);
    assertThat(mine.data().get("status").asText()).isEqualTo("CHECKED_IN");
    Reply app = s.get("/api/me/applications/" + application);
    assertThat(app.data().get("status").asText()).isEqualTo("APPROVED");
    assertThat(app.data().get("withdrawnAt").isNull()).isTrue();
    assertThat(s.get("/api/me/notices").data().get("unreadCount").asLong())
        .isEqualTo(notices.size());
    assertThat(s.get("/api/me/student-profile").data().get("studentId").asText())
        .isEqualTo(studentId);
    assertThat(
            count("SELECT count(*) FROM cancellation_request WHERE assignment_id = ?", assignment))
        .isZero();
    journey().pass(JourneySupport.TC_22);
  }

  @Test
  @Order(8)
  @Tag("AC-S3-F22-001-01")
  void j16MonthEndBillingIssuesOneInvoiceForTheStudentMonth() {
    // TC-S3-F22-001-06
    journey().requirePassed(JourneySupport.TC_06, JourneySupport.TC_05);
    journey().requireRoutes(JourneySupport.TC_06, BILLING);
    // After the end of S's first resident month, Finance prepares that month for S and reads it
    // back (S2-F15 http-api.md, FinanceBillingBatchController), with the production admission.
    YearMonth month = YearMonth.from(t.stayStart());
    journey().moveClockTo(month.plusMonths(1).atDay(1).atTime(9, 0));
    finance = staff("finance", RoleCode.FINANCE_STAFF);
    signInEveryone();
    Reply prepared =
        finance.post(
            "/api/finance/billing-batches",
            Map.of(
                "billingMonth", month.atDay(1).toString(),
                "studentAccountIds", List.of(s.accountId().toString()),
                "requestId", UUID.randomUUID().toString()));
    assertThat(prepared.status()).as(prepared.toString()).isEqualTo(201);
    UUID batch = prepared.id("id");
    assertThat(prepared.data().get("billingMonth").asText()).isEqualTo(month.atDay(1).toString());
    Reply read = finance.get("/api/finance/billing-batches/" + batch);
    assertThat(read.status()).as(read.toString()).isEqualTo(200);
    JsonNode data = read.data();
    assertThat(data.get("revision").asText()).isEqualTo(prepared.data().get("revision").asText());
    assertThat(data.get("cases")).hasSize(1);
    JsonNode only = data.get("cases").get(0);
    assertThat(only.get("studentAccountId").asText()).isEqualTo(s.accountId().toString());
    String invoices =
        "SELECT count(*) FROM finance_invoice i JOIN finance_month_result r"
            + " ON r.id = i.month_result_id WHERE r.student_account_id = ? AND r.billing_month = ?";

    if (!data.get("ready").asBoolean()) {
      // The production admission could not complete S's case: the batch says so and is not
      // issued (a batch is issued whole or not at all, AC-S2-F15-006-02).
      assertThat(only.get("complete").asBoolean()).isFalse();
      assertThat(only.get("state").asText()).isEqualTo("PREVIEW");
      assertThat(only.get("reasons")).isNotEmpty();
      assertThat(only.get("totalVnd").isNull()).isTrue();
      List<String> reasons = new ArrayList<>();
      only.get("reasons").forEach(r -> reasons.add(r.asText()));
      List<String> lines = new ArrayList<>();
      only.get("lines").forEach(l -> lines.add(l.get("kind").asText()));
      assertThat(count(invoices, s.accountId(), month.atDay(1))).isZero();
      // Which source is missing: the admission's own record of each utility of the prepared
      // result (read only; ManageMonthlyChargeAdmissionHandler writes "utility" items with "gap").
      List<String> gaps = new ArrayList<>();
      jdbc.queryForList(
              "SELECT rv.basis_json::text FROM finance_month_result r"
                  + " JOIN finance_month_result_revision rv ON rv.id = r.current_revision_id"
                  + " WHERE r.student_account_id = ? AND r.billing_month = ?",
              String.class,
              s.accountId(),
              month.atDay(1))
          .forEach(text ->
              json.readTree(text)
                  .path("sources")
                  .path("utility")
                  .forEach(item -> {
                    if (item.hasNonNull("gap")) {
                      gaps.add(item.get("utility").asText() + " " + item.get("gap").asText());
                    }
                  }));
      assertThat(gaps).as("the admission records which utility source is missing").isNotEmpty();
      journey()
          .requirePresent(
              JourneySupport.TC_06,
              false,
              "case incomplete in the production configuration: reasons "
                  + reasons
                  + ", lines "
                  + lines
                  + ", utility gaps "
                  + gaps
                  + "; a room's electricity and water need a meter assignment, readings and a"
                  + " tariff (RoomUtilityShares ROOM_UTILITY_SOURCES), and the Finance meter,"
                  + " assignment, import/reading and tariff routes are off by default"
                  + " (dms.finance.meter-read-api, assignment-api, import-read-api,"
                  + " reading-read-api, tariff-read-api); not issued");
    }

    Reply issued =
        finance.post(
            "/api/finance/billing-batches/" + batch + "/issue",
            Map.of(
                "expectedRevision", data.get("revision").asText(),
                "dueDate", month.plusMonths(1).atEndOfMonth().toString(),
                "requestId", UUID.randomUUID().toString()));
    assertThat(issued.status()).as(issued.toString()).isEqualTo(200);
    assertThat(issued.data().get("invoiceIds")).hasSize(1);
    assertThat(count(invoices, s.accountId(), month.atDay(1)))
        .as("one original invoice for the student-month")
        .isEqualTo(1);
    journey().pass(JourneySupport.TC_06);
  }

  @Test
  @Order(9)
  @Tag("AC-S3-F22-001-01")
  void j17TheStudentReadsTheOwnInvoiceAndSubmitsAPaymentClaim() {
    // TC-S3-F22-001-07
    journey().requireRoutes(JourneySupport.TC_07, CLAIM);
    // The routes exist but the step is not written yet: logged BLOCKED, never PASS, and CI
    // stays green for the producers' own merges (T010).
    journey()
        .requirePresent(
            JourneySupport.TC_07,
            false,
            "journey step not written yet (T010): The S2-F16 student payment routes exist now: implement J1.7 (task T010)");
  }

  @Test
  @Order(10)
  @Tag("AC-S3-F22-001-01")
  void j18FinanceConfirmsTheReceiptAndThePostedBalanceIsZero() {
    // TC-S3-F22-001-08
    journey().requireRoutes(JourneySupport.TC_08, RECEIPT);
    // The routes exist but the step is not written yet: logged BLOCKED, never PASS, and CI
    // stays green for the producers' own merges (T010).
    journey()
        .requirePresent(
            JourneySupport.TC_08,
            false,
            "journey step not written yet (T010): The S2-F16 receipt route exists now: implement J1.8 (task T010)");
  }

  @Test
  @Order(11)
  @Tag("AC-S3-F22-001-05")
  void theJourneyInvoiceEqualsTheHandComputedTableAndTheBalanceIsZeroAfterTheReceipt() {
    // TC-S3-F22-001-23
    journey().requireRoutes(JourneySupport.TC_23, concat(BILLING, CLAIM, RECEIPT));
    // The routes exist but the step is not written yet: logged BLOCKED, never PASS, and CI
    // stays green for the producers' own merges (T011).
    journey()
        .requirePresent(
            JourneySupport.TC_23,
            false,
            "journey step not written yet (T011): Billing and payment routes exist now: implement the expected-values table (T011)");
  }

  static Route[] concat(Route[]... groups) {
    List<Route> all = new ArrayList<>();
    for (Route[] group : groups) {
      all.addAll(List.of(group));
    }
    return all.toArray(Route[]::new);
  }

  /** T asks for S's record and for a random id on the same route; both answers are kept. */
  private void probe(
      String stage, HttpMethod method, String pathFormat, UUID id, Object body, int expected) {
    String foreignPath = String.format(pathFormat, id);
    String missingPath = String.format(pathFormat, UUID.randomUUID());
    probes.add(
        new Probe(
            stage,
            method + " " + pathFormat,
            expected,
            other.send(method, foreignPath, body),
            other.send(method, missingPath, body)));
  }
}
