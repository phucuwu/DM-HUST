package vn.edu.hust.dmhust.system;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.LocalDateTime;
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
import tools.jackson.databind.JsonNode;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.system.Actor.Reply;
import vn.edu.hust.dmhust.system.JourneySupport.Route;

/**
 * Journey J2, departure and clearance (US-S3-F22-001; task T014), over HTTP only, with a student of
 * its own taken to check-in by the same routes as J1.
 *
 * <p>The student leaves at the end of February and the departure is recorded the next morning,
 * after the February invoice is issued. The stay then touches no month but February, so the unpaid
 * invoice is the only thing between the student and the clearance, and each verdict below is about
 * it.
 *
 * <p>The released bed is shown by use: a neighbour's transfer into the one-bed room is refused
 * before the checkout and accepted after it.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class DepartureClearanceJourneyIT extends SystemIT {

  static final Route CHECKOUT = new Route("POST", "/api/room-assignments/{assignmentId}/checkout");

  static final Route CLEARANCE = new Route("GET", "/api/clearances/{clearanceId}");

  private final Timeline t = newTimeline();
  private final YearMonth month = YearMonth.from(t.stayStart());

  private Actor manager;
  private Actor reviewer;
  private Actor assigner;
  private Actor finance;
  private Actor student;
  private Actor neighbour;
  private BillingSteps billing;

  private Housing housing;
  private UUID assignment;
  private UUID neighbourAssignment;
  private UUID receivingAccount;
  private UUID invoice;
  private String owed;
  private UUID clearance;
  private UUID claim;

  private void at(LocalDateTime time) {
    journey().moveClockTo(time);
    signInAgain(manager, reviewer, assigner, finance, student, neighbour);
  }

  @Test
  @Order(1)
  @Tag("AC-S3-F22-001-02")
  void j21AnIssuedInvoiceThenACheckoutReleasesTheBed() {
    // TC-S3-F22-001-11
    journey()
        .requireRoutes(
            JourneySupport.TC_11,
            BillingSteps.concat(
                BillingSteps.METERING, BillingSteps.BILLING, new Route[] {CHECKOUT}));
    List<BillingSteps.RoomMeter> meters = checkedInStudentAndNeighbour();

    at(month.plusMonths(1).atDay(1).atTime(9, 0));
    billing.recordMonth(month, meters);
    invoice = billing.bill(month, student.accountId());
    owed = billing.invoice(invoice).get("outstandingVnd").asText();
    assertThat(Long.parseLong(owed)).as("an unpaid invoice").isPositive();

    Reply full = moveNeighbourIn();
    assertThat(full.status()).as(full.toString()).isEqualTo(409);
    assertThat(full.errorCode()).isEqualTo("ROOM_CAPACITY_EXCEEDED");

    Reply left =
        reviewer.post(
            "/api/room-assignments/" + assignment + "/checkout",
            Map.of(
                "effectiveAt",
                BillingSteps.monthStart(month.plusMonths(1)).toString(),
                "reason",
                "Sinh viên trả phòng cuối tháng"));
    assertThat(left.status()).as(left.toString()).isEqualTo(200);
    assertThat(left.data().get("assignment").get("status").asText()).isEqualTo("CHECKED_OUT");
    assertThat(left.data().get("clearance").get("status").asText()).isEqualTo("PENDING");
    clearance = UUID.fromString(left.data().get("clearance").get("id").asText());

    Reply moved = moveNeighbourIn();
    assertThat(moved.status()).as("the bed is free: %s", moved).isEqualTo(201);
    assertThat(
            count(
                "SELECT count(*) FROM room_assignment WHERE room_id = ?"
                    + " AND status IN ('ALLOCATED', 'CHECKED_IN')",
                housing.room()))
        .as("one bed, one holder")
        .isEqualTo(1);
    journey().pass(JourneySupport.TC_11);
  }

  @Test
  @Order(2)
  @Tag("AC-S3-F22-001-02")
  void j22ClearanceStaysNotClearedWithPositiveDebtAndAPendingClaim() {
    // TC-S3-F22-001-12
    journey().requirePassed(JourneySupport.TC_12, JourneySupport.TC_11);
    journey()
        .requireRoutes(
            JourneySupport.TC_12,
            BillingSteps.concat(BillingSteps.CLAIM, BillingSteps.RECEIPT, new Route[] {CLEARANCE}));
    LocalDateTime published = month.plusMonths(1).atDay(1).atTime(12, 0);
    at(published);
    receivingAccount = billing.receivingAccount(published);
    journey().runClearanceJobs();
    Instant unpaid = assertBlockedByDebtOnly();

    at(published.plusDays(1));
    claim = BillingSteps.claim(student, invoice, published.plusDays(1).toLocalDate(), owed);
    at(published.plusDays(1).plusHours(2));
    journey().runClearanceJobs();
    assertThat(assertBlockedByDebtOnly()).as("evaluated again after the claim").isAfter(unpaid);
    journey().pass(JourneySupport.TC_12);
  }

  @Test
  @Order(3)
  @Tag("AC-S3-F22-001-02")
  void j23ClearanceIsClearedAfterTheConfirmedReceipt() {
    // TC-S3-F22-001-13
    journey().requirePassed(JourneySupport.TC_13, JourneySupport.TC_12);
    journey()
        .requireRoutes(
            JourneySupport.TC_13,
            BillingSteps.concat(BillingSteps.RECEIPT, new Route[] {CLEARANCE}));
    at(month.plusMonths(1).atDay(3).atTime(9, 0));
    billing.confirm(claim, receivingAccount, month.plusMonths(1).atDay(2), owed);
    assertThat(billing.invoice(invoice).get("outstandingVnd").asText()).isEqualTo("0");

    journey().runClearanceJobs();
    JsonNode cleared = readClearance();
    assertThat(cleared.get("status").asText()).as(cleared.toString()).isEqualTo("FINAL");
    assertThat(cleared.get("blockingCategories")).isEmpty();
    assertThat(cleared.get("finalizedAt").isNull()).isFalse();
    journey().pass(JourneySupport.TC_13);
  }

  @Test
  @Order(4)
  @Tag("AC-S3-F22-001-03")
  void eachOutcomeOfTheDepartureJourneyReachesTheStudentOnce() {
    // The J2 half of TC-S3-F22-001-21, whose outcome J1 logs.
    journey().requirePassed(JourneySupport.TC_21, JourneySupport.TC_13);
    journey().pollNoticeFeeds();
    journey().pollNoticeFeeds();
    Reply inbox = student.get("/api/me/notices?size=100");
    assertThat(inbox.status()).as(inbox.toString()).isEqualTo(200);
    List<String> kinds = new ArrayList<>();
    inbox.data().get("items").forEach(n -> kinds.add(n.get("kind").asText()));
    assertThat(kinds)
        .containsExactlyInAnyOrder(
            "APPLICATION_APPROVED", "ROOM_ALLOCATED", "INVOICE_ISSUED", "PAYMENT_CLAIM_CONFIRMED");
  }

  private JsonNode readClearance() {
    Reply read = reviewer.get("/api/clearances/" + clearance);
    assertThat(read.status()).as(read.toString()).isEqualTo(200);
    return read.data();
  }

  /** The clearance waits, and only for the posted debt; returns when it was evaluated. */
  private Instant assertBlockedByDebtOnly() {
    JsonNode read = readClearance();
    assertThat(read.get("status").asText()).as(read.toString()).isEqualTo("PENDING");
    assertThat(read.get("finalizedAt").isNull()).isTrue();
    List<String> blocks = new ArrayList<>();
    read.get("blockingCategories").forEach(b -> blocks.add(b.asText()));
    assertThat(blocks).containsExactly("POSITIVE_POSTED_BALANCE");
    return Instant.parse(read.get("referenceTime").asText());
  }

  private Reply moveNeighbourIn() {
    return reviewer.post(
        "/api/room-assignments/" + neighbourAssignment + "/transfer",
        Map.of("targetRoomId", housing.room().toString(), "reason", "Chuyển sang phòng vừa trống"));
  }

  /** J1.1 to J1.5 for the student in a one-bed room and for a neighbour in another room. */
  private List<BillingSteps.RoomMeter> checkedInStudentAndNeighbour() {
    journey().moveClockTo(t.setUp());
    manager = staff("manager", RoleCode.HOUSING_MANAGER);
    reviewer = staff("reviewer", RoleCode.ACCOMMODATION_STAFF);
    assigner = staff("assigner", RoleCode.ACCOMMODATION_STAFF);
    finance = staff("finance", RoleCode.FINANCE_STAFF);
    billing = new BillingSteps(finance, json);
    student = approvedStudent("student-leaving", reviewer);
    neighbour = approvedStudent("student-neighbour", reviewer);
    Reply evidence = uploadEvidence(student, "hardship");
    assertThat(evidence.status()).as(evidence.toString()).isEqualTo(201);
    housing = housing(manager, 1, 600_000);
    Housing next = housing(manager, 1, 600_000);
    giveBuilding(assigner, reviewer, housing.building());
    giveBuilding(assigner, reviewer, next.building());
    UUID intake = publishedIntake(reviewer, t);

    at(t.inWindow());
    Reply first = apply(student, intake, t, true);
    assertThat(first.status()).as(first.toString()).isEqualTo(201);
    Reply second = apply(neighbour, intake, t, false);
    assertThat(second.status()).as(second.toString()).isEqualTo(201);

    at(t.review());
    approve(first.id("id"), evidence.id("fileId"));
    approve(second.id("id"), null);

    at(t.allocation());
    journey().runInitialRanking();
    assignment = allocateNext(housing.room(), first.id("id"));
    neighbourAssignment = allocateNext(next.room(), second.id("id"));
    List<BillingSteps.RoomMeter> meters =
        billing.equip(
            housing.room(),
            JourneySupport.vietnam(t.allocation()),
            month,
            List.of(
                new BillingSteps.MeterPlan("ELECTRICITY", "kWh", "10", "60", "3000"),
                new BillingSteps.MeterPlan("WATER", "m3", "1", "6", "8000")));

    at(t.arrival());
    for (UUID arriving : List.of(assignment, neighbourAssignment)) {
      Reply in = reviewer.post("/api/room-assignments/" + arriving + "/check-in", "{}");
      assertThat(in.status()).as(in.toString()).isEqualTo(200);
    }
    return meters;
  }

  private void approve(UUID application, UUID evidenceFile) {
    long revision =
        reviewer.get("/api/applications/" + application).data().get("revision").asLong();
    Reply approved =
        approveApplication(
            reviewer, application, revision, evidenceFile, evidenceFile == null ? null : 1);
    assertThat(approved.status()).as(approved.toString()).isEqualTo(200);
  }

  private UUID allocateNext(UUID room, UUID application) {
    JsonNode top = candidates(reviewer, room).data().get("items").get(0);
    assertThat(top.get("applicationId").asText()).isEqualTo(application.toString());
    Reply allocated =
        allocate(reviewer, room, application, top.get("applicationRevision").asLong());
    assertThat(allocated.status()).as(allocated.toString()).isEqualTo(201);
    return allocated.id("id");
  }
}
