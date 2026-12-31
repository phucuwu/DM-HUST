package vn.edu.hust.dmhust.system;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDateTime;
import java.time.Year;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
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

/**
 * Journey J1, registration to payment (US-S3-F22-001; tasks T007 to T013), over HTTP only.
 *
 * <p>Student S registers, signs in with real cookies and CSRF, and is taken through profile,
 * application, ranking, allocation and check-in by staff acting through their routes. A second
 * student T registers and has an approved profile but takes no part; T must get no notice and is
 * refused on every one of S's records. A third student R shares S's room from the middle of the
 * month, so S's part of the electricity and water is a real share. The ranking and notice-feed jobs
 * run through their own entry points ({@link JourneySupport}). Billing (J1.6) and payment (J1.7,
 * J1.8) go through the Finance and student routes ({@link BillingSteps}); a missing route makes the
 * case BLOCKED, never simulated by a handler call or a database write.
 *
 * <p>Profile evidence: the pre-approval gate (AC-S1-F02-013-01) lets a student whose profile is not
 * approved call only the profile routes, so the evidence file is uploaded right after approval and
 * before the application, within J1.1 to J1.2; the refused early upload is asserted in J1.1.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class RegistrationToPaymentJourneyIT extends SystemIT {

  private static final long MONTHLY_RENT = 600_000;

  // The expected-values table of TC-S3-F22-001-23, worked out by hand from the inputs below for a
  // February of 28 days. Never fill it from the application's output.
  //
  //   Nights: S arrives on 4 February, so nights 4 to 28 = 25. R arrives on 15 February, so nights
  //   15 to 28 = 14. The room has 25 + 14 = 39 resident-nights.
  //
  //   Rent          600,000 x 25 / 28 = 535,714.28...                          -> 535,714
  //   Electricity   205.75 - 120.5 = 85.25 kWh x 3,000 = 255,750 for the room
  //                 S 255,750 x 25 / 39 = 163,942.307...  R 91,807.692...
  //                 whole parts leave 1 VND, which goes to R (larger remainder) -> 163,942
  //   Water         17.7 - 10.2 = 7.5 m3 x 8,000 = 60,000 for the room
  //                 S 60,000 x 25 / 39 = 38,461.538...    R 21,538.461...
  //                 whole parts leave 1 VND, which goes to S (larger remainder) ->  38,462
  //   Total         535,714 + 163,942 + 38,462                                 -> 738,118
  private static final BillingSteps.MeterPlan ELECTRICITY =
      new BillingSteps.MeterPlan("ELECTRICITY", "kWh", "120.5", "205.75", "3000");
  private static final BillingSteps.MeterPlan WATER =
      new BillingSteps.MeterPlan("WATER", "m3", "10.2", "17.7", "8000");
  private static final int S_ARRIVAL_DAY = 4;
  private static final int R_ARRIVAL_DAY = 15;
  private static final int EXPECTED_S_NIGHTS = 25;
  private static final int EXPECTED_ROOM_NIGHTS = 39;
  private static final String EXPECTED_RENT = "535714";
  private static final String EXPECTED_ELECTRICITY = "163942";
  private static final String EXPECTED_WATER = "38462";
  private static final String EXPECTED_TOTAL = "738118";

  @Autowired private ObjectProvider<AccommodationOutcomeFeed> accommodationFeed;

  private final Timeline t = commonYear();

  /** A year whose February has 28 days, as the table above assumes. */
  private static Timeline commonYear() {
    Timeline next = newTimeline();
    return Year.isLeap(next.year()) ? newTimeline() : next;
  }

  private Actor manager;
  private Actor reviewer;
  private Actor assigner;
  private Actor s;
  private Actor other;
  private Actor roommate;
  private Actor finance;
  private BillingSteps billing;

  private String studentId;
  private long profileVersion;
  private UUID evidenceFile;
  private int evidenceVersion;
  private Housing housing;
  private UUID intake;
  private UUID application;
  private long applicationRevision;
  private UUID assignment;
  private UUID roommateApplication;
  private UUID roommateAssignment;
  private List<BillingSteps.RoomMeter> meters;
  private UUID receivingAccount;
  private UUID invoice;
  private UUID claim;
  private final List<UUID> notices = new ArrayList<>();

  /** What T got back for each of S's records, probed after each step that ran (TC-001-22). */
  private record Probe(String stage, String request, int expected, Reply foreign, Reply missing) {}

  private final List<Probe> probes = new ArrayList<>();

  private void signInEveryone() {
    signInAgain(manager, reviewer, assigner, s, other);
    if (roommate != null) {
      signInAgain(roommate);
    }
    if (finance != null) {
      signInAgain(finance);
    }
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
    roommate = approvedStudent("student-r", reviewer);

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

    Reply roommateApplied = apply(roommate, intake, t, false);
    assertThat(roommateApplied.status()).as(roommateApplied.toString()).isEqualTo(201);
    roommateApplication = roommateApplied.id("id");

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
    Reply roommateApproved =
        approveApplication(
            reviewer,
            roommateApplication,
            reviewer
                .get("/api/applications/" + roommateApplication)
                .data()
                .get("revision")
                .asLong(),
            null,
            null);
    assertThat(roommateApproved.status()).as(roommateApproved.toString()).isEqualTo(200);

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

    JsonNode next = candidates(reviewer, housing.room()).data().get("items").get(0);
    assertThat(next.get("applicationId").asText()).isEqualTo(roommateApplication.toString());
    Reply second =
        allocate(
            reviewer,
            housing.room(),
            roommateApplication,
            next.get("applicationRevision").asLong());
    assertThat(second.status()).as(second.toString()).isEqualTo(201);
    roommateAssignment = second.id("id");

    probe("J1.4", HttpMethod.GET, "/api/me/room-assignments/%s", assignment, null, 404);
    probe("J1.4", HttpMethod.GET, "/api/room-assignments/%s", assignment, null, 403);
    journey().pass(JourneySupport.TC_04);
  }

  /**
   * First half of J1.6: tariffs are scheduled before their month, so Finance equips the room in
   * January. The case's outcome is logged by the second half.
   */
  @Test
  @Order(5)
  @Tag("AC-S3-F22-001-01")
  void j16FinancePutsMetersAndTariffsOnTheRoomBeforeTheMonth() {
    // TC-S3-F22-001-06
    journey().requirePassed(JourneySupport.TC_06, JourneySupport.TC_04);
    journey().requireRoutes(JourneySupport.TC_06, BillingSteps.METERING);
    journey().moveClockTo(t.allocation().plusHours(2));
    finance = staff("finance", RoleCode.FINANCE_STAFF);
    billing = new BillingSteps(finance, json);
    meters =
        billing.equip(
            housing.room(),
            JourneySupport.vietnam(t.allocation()),
            YearMonth.from(t.stayStart()),
            List.of(ELECTRICITY, WATER));
    assertThat(meters).hasSize(2);
  }

  @Test
  @Order(6)
  @Tag("AC-S3-F22-001-01")
  void j15StaffCheckTheStudentIn() {
    // TC-S3-F22-001-05
    journey().requirePassed(JourneySupport.TC_05, JourneySupport.TC_04);
    journey().moveClockTo(arrivalOn(S_ARRIVAL_DAY));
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

  private LocalDateTime arrivalOn(int day) {
    return t.arrival().withDayOfMonth(day);
  }

  @Test
  @Order(7)
  @Tag("AC-S3-F22-001-01")
  void j16MonthEndBillingIssuesOneInvoiceForTheStudentMonth() {
    // TC-S3-F22-001-06
    journey().requirePassed(JourneySupport.TC_06, JourneySupport.TC_05);
    journey().requireRoutes(JourneySupport.TC_06, BillingSteps.BILLING);
    assertThat(meters).as("the room was equipped in January").isNotNull();
    journey().moveClockTo(arrivalOn(R_ARRIVAL_DAY));
    signInEveryone();
    Reply second = reviewer.post("/api/room-assignments/" + roommateAssignment + "/check-in", "{}");
    assertThat(second.status()).as(second.toString()).isEqualTo(200);

    // After the end of S's first resident month, Finance records the readings and bills the month.
    YearMonth month = YearMonth.from(t.stayStart());
    journey().moveClockTo(month.plusMonths(1).atDay(1).atTime(9, 0));
    signInEveryone();
    billing.recordMonth(month, meters);
    invoice = billing.bill(month, s.accountId());
    assertThat(
            count(
                "SELECT count(*) FROM finance_invoice i JOIN finance_month_result r"
                    + " ON r.id = i.month_result_id"
                    + " WHERE r.student_account_id = ? AND r.billing_month = ?",
                s.accountId(),
                month.atDay(1)))
        .as("one original invoice for the student-month")
        .isEqualTo(1);

    probe("J1.6", HttpMethod.GET, "/api/me/invoices/%s", invoice, null, 404);
    probe("J1.6", HttpMethod.GET, "/api/finance/invoices/%s", invoice, null, 403);
    journey().pass(JourneySupport.TC_06);
  }

  @Test
  @Order(8)
  @Tag("AC-S3-F22-001-01")
  void j17TheStudentReadsTheOwnInvoiceAndSubmitsAPaymentClaim() {
    // TC-S3-F22-001-07
    journey().requirePassed(JourneySupport.TC_07, JourneySupport.TC_06);
    journey()
        .requireRoutes(
            JourneySupport.TC_07, BillingSteps.concat(BillingSteps.CLAIM, BillingSteps.RECEIPT));
    // Finance publishes the account first: a transfer is proved against the account valid then.
    LocalDateTime published = YearMonth.from(t.stayStart()).plusMonths(1).atDay(1).atTime(12, 0);
    journey().moveClockTo(published);
    signInEveryone();
    receivingAccount = billing.receivingAccount(published);

    journey().moveClockTo(published.plusDays(1));
    signInEveryone();
    Reply mine = s.get("/api/me/invoices/" + invoice);
    assertThat(mine.status()).as(mine.toString()).isEqualTo(200);
    assertThat(mine.data().get("settlement").asText()).isEqualTo("UNPAID");
    String owed = mine.data().get("outstandingVnd").asText();
    assertThat(owed).isEqualTo(mine.data().get("originalVnd").asText());
    assertThat(mine.data().get("claims")).isEmpty();
    probeClaim();

    claim = BillingSteps.claim(s, invoice, published.plusDays(1).toLocalDate(), owed);

    // A claim is only a report: nothing is posted before Finance confirms it.
    Reply after = s.get("/api/me/invoices/" + invoice);
    assertThat(after.data().get("claims")).hasSize(1);
    assertThat(after.data().get("claims").get(0).get("id").asText()).isEqualTo(claim.toString());
    assertThat(after.data().get("outstandingVnd").asText()).isEqualTo(owed);
    assertThat(after.data().get("postings")).isEmpty();

    probe("J1.7", HttpMethod.GET, "/api/me/payment-claims/%s/evidence", claim, null, 404);
    probe(
        "J1.7",
        HttpMethod.POST,
        "/api/me/payment-claims/%s/withdraw",
        claim,
        Map.of("requestId", UUID.randomUUID().toString()),
        404);
    journey().pass(JourneySupport.TC_07);
  }

  @Test
  @Order(9)
  @Tag("AC-S3-F22-001-01")
  void j18FinanceConfirmsTheReceiptAndThePostedBalanceIsZero() {
    // TC-S3-F22-001-08
    journey().requirePassed(JourneySupport.TC_08, JourneySupport.TC_07);
    journey().requireRoutes(JourneySupport.TC_08, BillingSteps.RECEIPT);
    LocalDateTime paid = YearMonth.from(t.stayStart()).plusMonths(1).atDay(2).atTime(12, 0);
    journey().moveClockTo(paid.plusDays(1));
    signInEveryone();
    String owed = billing.invoice(invoice).get("outstandingVnd").asText();
    billing.confirm(claim, receivingAccount, paid.toLocalDate(), owed);

    JsonNode posted = billing.invoice(invoice);
    assertThat(posted.get("complete").asBoolean()).isTrue();
    assertThat(posted.get("outstandingVnd").asText()).isEqualTo("0");
    assertThat(posted.get("creditVnd").asText()).isEqualTo("0");
    JsonNode mine = s.get("/api/me/invoices/" + invoice).data();
    assertThat(mine.get("settlement").asText()).isEqualTo("PAID");
    assertThat(mine.get("outstandingVnd").asText()).isEqualTo("0");
    assertThat(mine.get("postings")).hasSize(1);
    assertThat(mine.get("claims").get(0).get("status").asText()).isEqualTo("CONFIRMED");
    journey().pass(JourneySupport.TC_08);
  }

  @Test
  @Order(10)
  @Tag("AC-S3-F22-001-05")
  void theJourneyInvoiceEqualsTheHandComputedTableAndTheBalanceIsZeroAfterTheReceipt() {
    // TC-S3-F22-001-23
    journey().requirePassed(JourneySupport.TC_23, JourneySupport.TC_06, JourneySupport.TC_08);
    signInEveryone();
    JsonNode issued = billing.invoice(invoice);
    Map<String, JsonNode> lines = new HashMap<>();
    issued.get("lines").forEach(line -> lines.put(line.get("kind").asText(), line));
    assertThat(issued.get("lines")).hasSize(3);
    assertThat(lines.keySet()).containsExactlyInAnyOrder("RENT", "ELECTRICITY", "WATER");
    assertThat(lines.get("RENT").get("amountVnd").asText()).isEqualTo(EXPECTED_RENT);
    assertThat(lines.get("ELECTRICITY").get("amountVnd").asText()).isEqualTo(EXPECTED_ELECTRICITY);
    assertThat(lines.get("WATER").get("amountVnd").asText()).isEqualTo(EXPECTED_WATER);
    lines
        .values()
        .forEach(line ->
            assertThat(line.get("calculation").get("residentBillableNights").asInt())
                .as(line.toString())
                .isEqualTo(EXPECTED_S_NIGHTS));
    for (String utility : List.of("ELECTRICITY", "WATER")) {
      assertThat(lines.get(utility).get("calculation").get("roomBillableNights").asInt())
          .isEqualTo(EXPECTED_ROOM_NIGHTS);
    }
    assertThat(issued.get("originalTotalVnd").asText()).isEqualTo(EXPECTED_TOTAL);
    assertThat(issued.get("netReceiptsVnd").asText()).isEqualTo(EXPECTED_TOTAL);
    assertThat(issued.get("outstandingVnd").asText()).isEqualTo("0");
    journey().pass(JourneySupport.TC_23);
  }

  @Test
  @Order(11)
  @Tag("AC-S3-F22-001-03")
  void eachOutcomeOfTheStepsThatRanReachesTheStudentOnceAndTheOtherStudentNone() {
    // TC-S3-F22-001-21
    journey()
        .requirePassed(
            JourneySupport.TC_21, JourneySupport.TC_03, JourneySupport.TC_04, JourneySupport.TC_05);
    signInEveryone();
    journey().pollNoticeFeeds();
    journey().pollNoticeFeeds(); // a second run creates nothing more (one notice per outcome)
    boolean residencyFeed = accommodationFeed.getIfAvailable() != null;

    // In-scope outcomes of J1 (S2-F17 AC-001-01): the application approved, the room allocated, and
    // of the billing steps that ran the invoice issued and the claim confirmed. A profile review,
    // an intake, a check-in and a claim still pending create none.
    boolean billed = journey().log().isPassed(JourneySupport.TC_06);
    boolean confirmed = journey().log().isPassed(JourneySupport.TC_08);
    Reply inbox = s.get("/api/me/notices?size=100");
    assertThat(inbox.status()).as(inbox.toString()).isEqualTo(200);
    List<JsonNode> approvedNotices = new ArrayList<>();
    List<JsonNode> allocatedNotices = new ArrayList<>();
    List<JsonNode> invoiceNotices = new ArrayList<>();
    List<JsonNode> claimNotices = new ArrayList<>();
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
          } else if (n.get("kind").asText().equals("INVOICE_ISSUED")) {
            invoiceNotices.add(n);
          } else if (n.get("kind").asText().equals("PAYMENT_CLAIM_CONFIRMED")) {
            claimNotices.add(n);
          }
        });
    assertThat(kinds)
        .as("only in-scope kinds")
        .isSubsetOf(
            "APPLICATION_APPROVED", "ROOM_ALLOCATED", "INVOICE_ISSUED", "PAYMENT_CLAIM_CONFIRMED");
    assertThat(invoiceNotices).as("one notice for the invoice").hasSize(billed ? 1 : 0);
    assertThat(claimNotices).as("one notice for the receipt").hasSize(confirmed ? 1 : 0);
    if (billed) {
      assertThat(invoiceNotices.getFirst().get("recordType").asText()).isEqualTo("INVOICE");
      assertThat(invoiceNotices.getFirst().get("recordRef").asText()).isEqualTo(invoice.toString());
    }
    if (confirmed) {
      // The receipt's outcome is recorded on the payment action, which leads to S's invoice.
      assertThat(claimNotices.getFirst().get("recordType").asText()).isEqualTo("PAYMENT_ACTION");
      Reply action =
          s.get(
              "/api/me/payment-actions/"
                  + claimNotices.getFirst().get("recordRef").asText()
                  + "/invoices");
      assertThat(action.status()).as(action.toString()).isEqualTo(200);
      assertThat(action.raw()).contains(invoice.toString());
    }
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
  @Order(12)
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
    signInEveryone();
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
      if (invoice != null) {
        assertThat(p.foreign().raw()).as(what).doesNotContain("Vnd");
      }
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
    if (journey().log().isPassed(JourneySupport.TC_08)) {
      JsonNode paid = s.get("/api/me/invoices/" + invoice).data();
      assertThat(paid.get("outstandingVnd").asText()).isEqualTo("0");
      assertThat(paid.get("claims")).as("only S's own claim").hasSize(1);
      assertThat(paid.get("claims").get(0).get("status").asText()).isEqualTo("CONFIRMED");
    }
    journey().pass(JourneySupport.TC_22);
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

  /** T tries to claim a payment on S's invoice, and on one that does not exist. */
  private void probeClaim() {
    String format = "/api/me/invoices/%s/payment-claims";
    Map<String, String> fields =
        BillingSteps.claimFields(
            YearMonth.from(t.stayStart()).plusMonths(1).atDay(2), EXPECTED_TOTAL);
    probes.add(
        new Probe(
            "J1.7",
            "POST " + format,
            404,
            other.submitForm(
                String.format(format, invoice), "evidence", BillingSteps.pdf(), fields),
            other.submitForm(
                String.format(format, UUID.randomUUID()), "evidence", BillingSteps.pdf(), fields)));
  }
}
