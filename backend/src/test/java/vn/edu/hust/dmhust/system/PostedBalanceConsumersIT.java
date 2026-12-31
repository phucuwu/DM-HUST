package vn.edu.hust.dmhust.system;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigInteger;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceFilter;
import vn.edu.hust.dmhust.modules.finance.contract.BalanceRow;
import vn.edu.hust.dmhust.modules.finance.contract.PostedBalanceQuery;
import vn.edu.hust.dmhust.modules.housing.application.HousingObligations;
import vn.edu.hust.dmhust.modules.housing.contract.GeneratedObligationProbe.ChangeKind;
import vn.edu.hust.dmhust.modules.housing.contract.GeneratedObligationProbe.HousingChange;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.modules.identity.domain.RoleCode;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.system.Actor.Reply;

/**
 * S2-F15 balances as their consumers show them: the student's payment view, Finance's invoice, the
 * debt report and its CSV, and the clearance, for one student over HTTP with the production charge
 * calculation, S2-F16 claims and receipts, and reading corrections.
 *
 * <p>The room costs 600,000 a month, electricity 3,000 per kWh and water 8,000 per m3.
 */
class PostedBalanceConsumersIT extends SystemIT {

  /** What every consumer must show for one invoice, in whole VND. */
  private record Expected(
      UUID invoice,
      LocalDate due,
      long original,
      long adjusted,
      long received,
      long outstanding,
      long credit,
      boolean overdue) {}

  @Autowired private PostedBalanceQuery balances;
  @Autowired private HousingObligations obligations;
  @Autowired private PlatformTransactionManager transactions;

  private final Timeline t = newTimeline();
  private final YearMonth february = YearMonth.from(t.stayStart());
  private final YearMonth march = february.plusMonths(1);
  private final YearMonth april = february.plusMonths(2);

  private Actor manager;
  private Actor reviewer;
  private Actor assigner;
  private Actor finance;
  private Actor student;
  private BillingSteps billing;
  private Housing housing;
  private UUID assignment;
  private List<BillingSteps.RoomMeter> meters;

  @Test
  @Tag("AC-S2-F15-007-03")
  @Tag("AC-S2-F15-007-04")
  @Tag("AC-S2-F15-008-01")
  @Tag("AC-S2-F15-008-05")
  @Tag("AC-S2-F15-009-01")
  void everyConsumerFollowsThePostedBalanceThroughClaimsCorrectionsAndDeparture() {
    checkedInStudent();
    LocalDate dueFebruary = march.atEndOfMonth();
    LocalDate dueMarch = april.atEndOfMonth();

    // February: 600,000 + 50 kWh + 5 m3 = 790,000, due on 31 March.
    at(march.atDay(1).atTime(9, 0));
    billing.recordStartOf(february, meters, List.of("10", "1"));
    billing.recordStartOf(march, meters, List.of("60", "6"));
    UUID feb = billing.bill(february, student.accountId());
    at(march.atDay(1).atTime(12, 0));
    UUID account = billing.receivingAccount(march.atDay(1).atTime(12, 0));
    Expected febUnpaid = new Expected(feb, dueFebruary, 790_000, 790_000, 0, 790_000, 0, false);
    assertConsumers(febUnpaid);

    // Reported transfers have no effect while pending, rejected or withdrawn.
    at(march.atDay(2).atTime(9, 0));
    UUID paying = claim(feb, "790000");
    UUID rejected = claim(feb, "300000");
    UUID withdrawn = claim(feb, "200000");
    assertConsumers(febUnpaid);
    at(march.atDay(2).atTime(10, 0));
    Reply refusal =
        finance.post(
            "/api/finance/payment-claims/" + rejected + "/reject",
            Map.of("requestId", UUID.randomUUID().toString(), "reason", "Không có giao dịch"));
    assertThat(refusal.status()).as(refusal.toString()).isEqualTo(200);
    Reply withdrawal =
        student.post(
            "/api/me/payment-claims/" + withdrawn + "/withdraw",
            Map.of("requestId", UUID.randomUUID().toString()));
    assertThat(withdrawal.status()).as(withdrawal.toString()).isEqualTo(200);
    assertThat(claimStatuses(feb))
        .containsOnly(
            Map.entry(paying, "PENDING"),
            Map.entry(rejected, "REJECTED"),
            Map.entry(withdrawn, "WITHDRAWN"));
    assertConsumers(febUnpaid);

    at(march.atDay(3).atTime(9, 0));
    billing.confirm(paying, account, march.atDay(2), "790000");
    assertConsumers(new Expected(feb, dueFebruary, 790_000, 790_000, 790_000, 0, 0, false));

    // March: 600,000 + 40 kWh + 3 m3 = 744,000, due on 30 April. The student leaves.
    at(april.atDay(1).atTime(9, 0));
    billing.recordStartOf(april, meters, List.of("100", "9"));
    UUID mar = billing.bill(march, student.accountId());
    UUID clearance = checkOutAtTheStartOf(april);
    Expected marUnpaid = new Expected(mar, dueMarch, 744_000, 744_000, 0, 744_000, 0, false);
    assertConsumers(
        new Expected(feb, dueFebruary, 790_000, 790_000, 790_000, 0, 0, false), marUnpaid);
    assertBlockedByDebt(clearance, feb, mar);

    // 5 kWh more for February, whose due date ended yesterday: overdue at the posting itself.
    at(april.atDay(1).atTime(11, 0));
    billing.correctStartOf(february, meters.getFirst(), "5");
    Expected febOverdue =
        new Expected(feb, dueFebruary, 790_000, 805_000, 790_000, 15_000, 0, true);
    assertConsumers(febOverdue, marUnpaid);
    assertThat(posted(feb, "ADJUSTMENT")).containsExactly(15_000L);

    // A March transfer is confirmed on February by mistake: a surplus there pays none of March.
    at(april.atDay(2).atTime(9, 0));
    UUID wrong = claim(feb, "700000");
    UUID right = claim(mar, "700000");
    UUID posting = billing.confirm(wrong, account, april.atDay(1), "700000");
    assertConsumers(
        new Expected(feb, dueFebruary, 790_000, 805_000, 1_490_000, 0, 685_000, false), marUnpaid);
    assertBlockedByDebt(clearance, feb, mar);

    // The authorized correction reverses it on February and posts it on March.
    at(april.atDay(2).atTime(11, 0));
    Reply moved =
        finance.post(
            "/api/finance/postings/" + posting + "/correct",
            Map.of(
                "requestId",
                UUID.randomUUID().toString(),
                "reason",
                "Ghi nhầm hóa đơn",
                "targetClaimId",
                right.toString()));
    assertThat(moved.status()).as(moved.toString()).isEqualTo(200);
    Expected marPartial = new Expected(mar, dueMarch, 744_000, 744_000, 700_000, 44_000, 0, false);
    assertConsumers(febOverdue, marPartial);

    // 35 kWh less for February: receipts now exceed its charges by 90,000.
    at(april.atDay(3).atTime(9, 0));
    long events = count("SELECT count(*) FROM finance_ledger_event");
    billing.correctStartOf(february, meters.getFirst(), "40");
    Expected febCredit =
        new Expected(feb, dueFebruary, 790_000, 700_000, 790_000, 0, 90_000, false);
    assertConsumers(febCredit, marPartial);
    assertThat(posted(feb, "ADJUSTMENT")).containsExactly(15_000L, -105_000L);
    assertThat(posted(mar, "ADJUSTMENT")).as("no offset or write-off").isEmpty();
    assertThat(count("SELECT count(*) FROM finance_ledger_event"))
        .as("the adjustment is the only posting: no refund, transfer or offset")
        .isEqualTo(events + 1);

    // The credit is larger than the only debt, which is not due before 30 April and is claimed.
    at(april.atDay(4).atTime(9, 0));
    UUID last = claim(mar, "44000");
    assertConsumers(febCredit, marPartial);
    assertBlockedByDebt(clearance, feb, mar);

    at(april.atDay(5).atTime(9, 0));
    billing.confirm(last, account, april.atDay(4), "44000");
    assertConsumers(febCredit, new Expected(mar, dueMarch, 744_000, 744_000, 744_000, 0, 0, false));
    journey().runClearanceJobs();
    JsonNode cleared = readClearance(clearance).data();
    assertThat(cleared.get("status").asText()).as(cleared.toString()).isEqualTo("FINAL");
    assertThat(cleared.get("blockingCategories")).isEmpty();
  }

  /**
   * No route offers a rent or room-type schedule yet, so the later changes are rows written as
   * housing would, and the protection is asked through housing's own call.
   */
  @Test
  @Tag("AC-S2-F15-004-05")
  @Tag("BR-RT-03")
  @Tag("BR-RT-04")
  @Tag("BR-RT-05")
  @Tag("BR-RT-14")
  @Tag("BR-RT-16")
  @Tag("BR-RT-32")
  @Tag("BR-RM-55")
  void eachMonthKeepsItsOwnTypeAndRentAndTheLatestBilledMonthIsProtected() {
    checkedInStudent();
    UUID oldType = housing.roomType();
    Reply created =
        manager.post(
            "/api/room-types",
            Map.of("name", code("Phòng "), "bedCapacity", 1, "monthlyRent", 900_000));
    assertThat(created.status()).as(created.toString()).isEqualTo(201);
    UUID newType = created.id("id");

    at(march.atDay(1).atTime(9, 0));
    billing.recordStartOf(february, meters, List.of("10", "1"));
    billing.recordStartOf(march, meters, List.of("60", "6"));
    // From 1 March the old type costs 700,000 and the room has the new type; from 1 April the new
    // type costs 950,000. All of it is known before the first bill.
    rent(oldType, 700_000, march.atDay(1));
    UUID version =
        jdbc.queryForObject(
            "SELECT id FROM room_type_capacity_version WHERE room_type_id = ?",
            UUID.class,
            newType);
    new HousingFixtures(jdbc)
        .association(housing.room(), new HousingFixtures.Type(newType, version), march.atDay(1));
    rent(newType, 950_000, april.atDay(1));

    UUID feb = billing.bill(february, student.accountId());
    assertRentLine(feb, february, oldType, "600000");
    at(march.atDay(2).atTime(9, 0));
    UUID account = billing.receivingAccount(march.atDay(2).atTime(9, 0));
    at(march.atDay(3).atTime(9, 0));
    billing.confirm(claim(feb, "790000"), account, march.atDay(3), "790000");
    JsonNode paidFebruary = charges(feb);

    // April is billed before March: a gap, then a later billed month.
    YearMonth may = april.plusMonths(1);
    at(may.atDay(1).atTime(9, 0));
    billing.recordStartOf(april, meters, List.of("100", "9"));
    billing.recordStartOf(may, meters, List.of("120", "11"));
    UUID apr = billing.bill(april, student.accountId());
    assertRentLine(apr, april, newType, "950000");
    JsonNode unpaidApril = charges(apr);

    assertProtected(Set.of(housing.room()), Set.of(), march.atDay(10), List.of(april));
    assertProtected(Set.of(), Set.of(newType), march.atDay(10), List.of(april));
    assertProtected(Set.of(housing.room()), Set.of(), february.atDay(10), List.of(february, april));
    assertProtected(Set.of(), Set.of(oldType), february.atDay(10), List.of(february));
    assertAllowed(Set.of(), Set.of(oldType), march.atDay(1));
    assertAllowed(Set.of(housing.room()), Set.of(), may.atDay(1));

    // A further price, in force when March is billed, changes neither March nor the others.
    rent(newType, 1_200_000, may.atDay(1));
    UUID mar = billing.bill(march, student.accountId(), may.atEndOfMonth());
    assertRentLine(mar, march, newType, "900000");
    assertThat(charges(feb)).as("the paid obligation").isEqualTo(paidFebruary);
    assertThat(charges(apr)).as("the unpaid obligation").isEqualTo(unpaidApril);
    assertProtected(
        Set.of(housing.room()), Set.of(), february.atDay(10), List.of(february, march, april));
  }

  // Consumers ------------------------------------------------------------------------------------

  /** The four consumers and the Finance query agree on exactly these invoices of the student. */
  private void assertConsumers(Expected... invoices) {
    var reference = balances.captureReadReference(clock.instant());
    LocalDate today = LocalDate.ofInstant(clock.instant(), JourneySupport.VIETNAM);
    var scope =
        new BalanceFilter(
            Optional.of(Set.of(student.accountId())),
            Optional.empty(),
            Optional.empty(),
            BalanceFilter.Status.ALL);
    List<BalanceRow> authority =
        balances.readReportAt(reference, scope, Optional.empty(), 100).rows();
    assertThat(authority).hasSize(invoices.length);

    JsonNode mine = ok(student.get("/api/me/invoices?size=100"));
    assertThat(mine.get("items")).hasSize(invoices.length);
    String filters =
        "?reference=" + clock.instant() + "&status=ALL&studentId=" + student.accountId();
    JsonNode report = ok(finance.get("/api/finance/debt-report" + filters));
    assertThat(report.get("coverage").get("complete").asBoolean()).isTrue();
    assertThat(report.get("coverage").get("sourceRevision").asLong())
        .as("the same ledger cut")
        .isEqualTo(reference.ledgerRevision());
    assertThat(report.get("rows")).hasSize(invoices.length);
    Reply csv =
        finance.get(
            "/api/finance/debt-report.csv"
                + filters
                + "&fingerprint="
                + report.get("resultFingerprint").asText());
    assertThat(csv.status()).as(csv.toString()).isEqualTo(200);
    List<String> lines = csv.raw().lines().toList();
    assertThat(lines).hasSize(1 + invoices.length);

    long outstanding = 0;
    long overdue = 0;
    long credit = 0;
    for (Expected e : invoices) {
      BalanceRow row =
          authority.stream()
              .filter(r -> r.invoiceId().equals(e.invoice()))
              .findFirst()
              .orElseThrow();
      assertThat(row.complete()).isTrue();
      assertThat(row.dueDate()).isEqualTo(e.due());
      assertThat(
              List.of(
                  row.originalTotal(),
                  row.netAdjustments(),
                  row.adjustedCharges(),
                  row.netReceipts(),
                  row.positiveOutstanding(),
                  row.credit()))
          .as("the Finance query")
          .containsExactly(
              vnd(e.original()),
              vnd(e.adjusted() - e.original()),
              vnd(e.adjusted()),
              vnd(e.received()),
              vnd(e.outstanding()),
              vnd(e.credit()));
      assertThat(row.positiveOutstanding().signum() > 0 && today.isAfter(row.dueDate()))
          .as("overdue by the Finance query's due date")
          .isEqualTo(e.overdue());

      JsonNode invoice = billing.invoice(e.invoice());
      assertThat(invoice.get("dueDate").asText()).isEqualTo(e.due().toString());
      assertThat(
              texts(
                  invoice,
                  "originalTotalVnd",
                  "netAdjustmentsVnd",
                  "netReceiptsVnd",
                  "outstandingVnd",
                  "creditVnd"))
          .as("Finance's invoice")
          .containsExactly(
              text(e.original()),
              text(e.adjusted() - e.original()),
              text(e.received()),
              text(e.outstanding()),
              text(e.credit()));

      JsonNode detail = ok(student.get("/api/me/invoices/" + e.invoice()));
      for (JsonNode shown :
          List.of(find(mine.get("items"), "id", e.invoice().toString()), detail)) {
        assertThat(shown.get("dueDate").asText()).isEqualTo(e.due().toString());
        assertThat(
                texts(
                    shown,
                    "originalVnd",
                    "adjustedVnd",
                    "netConfirmedVnd",
                    "outstandingVnd",
                    "creditVnd"))
            .as("the payment view")
            .containsExactly(
                text(e.original()),
                text(e.adjusted()),
                text(e.received()),
                text(e.outstanding()),
                text(e.credit()));
        assertThat(shown.get("overdue").asBoolean()).as("overdue").isEqualTo(e.overdue());
      }

      JsonNode reported = find(report.get("rows"), "invoiceRef", row.invoiceReference());
      List<String> amounts =
          List.of(
              text(e.original()),
              text(e.adjusted() - e.original()),
              text(e.adjusted()),
              text(e.received()),
              text(e.outstanding()),
              text(e.credit()));
      assertThat(reported.get("dueDate").asText()).isEqualTo(e.due().toString());
      assertThat(
              texts(
                  reported,
                  "originalCharges",
                  "netAdjustments",
                  "adjustedCharges",
                  "netConfirmedReceipts",
                  "outstanding",
                  "credit"))
          .as("the debt report")
          .isEqualTo(amounts);
      // A cell that starts with a minus sign gets an apostrophe (S2-F17 research R-06).
      List<String> cells = amounts.stream().map(a -> a.startsWith("-") ? "'" + a : a).toList();
      assertThat(lines)
          .as("the export")
          .filteredOn(line -> line.contains("," + row.invoiceReference() + ","))
          .singleElement()
          .satisfies(
              line -> assertThat(line).endsWith("," + e.due() + "," + String.join(",", cells)));
      outstanding += e.outstanding();
      overdue += e.overdue() ? e.outstanding() : 0;
      credit += e.credit();
    }
    assertThat(texts(report.get("totals"), "outstanding", "overdue", "credit"))
        .as("credit is never netted against outstanding")
        .containsExactly(text(outstanding), text(overdue), text(credit));
  }

  /**
   * The clearance, evaluated now, waits for posted debt only, as the debt report at the clearance's
   * own reference says; staff of D see neither an amount nor an invoice.
   */
  private void assertBlockedByDebt(UUID clearance, UUID... invoices) {
    journey().runClearanceJobs();
    Reply read = readClearance(clearance);
    assertThat(read.data().get("status").asText()).as(read.toString()).isEqualTo("PENDING");
    List<String> blocks = new ArrayList<>();
    read.data().get("blockingCategories").forEach(b -> blocks.add(b.asText()));
    assertThat(blocks)
        .as("debt present, and Finance's answer complete")
        .containsExactly("POSITIVE_POSTED_BALANCE");
    String reference = read.data().get("referenceTime").asText();
    assertThat(reference).isEqualTo(clock.instant().toString());
    assertThat(read.data().propertyNames())
        .containsExactlyInAnyOrder(
            "id",
            "stayId",
            "status",
            "openedAt",
            "blockingCategories",
            "referenceTime",
            "finalizedAt",
            "room",
            "student");
    for (UUID invoice : invoices) {
      assertThat(read.raw()).doesNotContain(invoice.toString());
    }
    assertThat(read.raw().toLowerCase())
        .doesNotContain("vnd", "amount", "outstanding", "credit", "receipt", "invoice");
    JsonNode report =
        ok(
            finance.get(
                "/api/finance/debt-report?status=ALL&reference="
                    + reference
                    + "&studentId="
                    + student.accountId()));
    assertThat(report.get("totals").get("outstanding").asLong()).isPositive();
  }

  private Reply readClearance(UUID clearance) {
    Reply read = reviewer.get("/api/clearances/" + clearance);
    assertThat(read.status()).as(read.toString()).isEqualTo(200);
    return read;
  }

  /** The signed amounts of the invoice's ledger rows of {@code kind}, in posting order. */
  private List<Long> posted(UUID invoice, String kind) {
    return jdbc.queryForList(
        "SELECT signed_amount::bigint FROM finance_ledger_event WHERE invoice_id = ? AND kind = ?"
            + " ORDER BY ledger_revision",
        Long.class,
        invoice,
        kind);
  }

  private Map<UUID, String> claimStatuses(UUID invoice) {
    Map<UUID, String> statuses = new java.util.HashMap<>();
    ok(student.get("/api/me/invoices/" + invoice))
        .get("claims")
        .forEach(
            c -> statuses.put(UUID.fromString(c.get("id").asText()), c.get("status").asText()));
    return statuses;
  }

  // Housing history ------------------------------------------------------------------------------

  private void rent(UUID type, long amount, LocalDate from) {
    jdbc.update(
        "INSERT INTO room_type_rent_price (id, room_type_id, monthly_rent, effective_from,"
            + " created_at) VALUES (?, ?, ?, ?, now())",
        UUID.randomUUID(),
        type,
        amount,
        from);
  }

  private void assertRentLine(UUID invoice, YearMonth month, UUID type, String amount) {
    List<JsonNode> rents = new ArrayList<>();
    billing
        .invoice(invoice)
        .get("lines")
        .forEach(line -> {
          assertThat(line.get("roomId").asText()).isEqualTo(housing.room().toString());
          assertThat(line.get("roomTypeId").asText()).isEqualTo(type.toString());
          assertThat(line.get("serviceMonth").asText()).isEqualTo(month.atDay(1).toString());
          if (line.get("kind").asText().equals("RENT")) {
            rents.add(line);
          }
        });
    assertThat(rents)
        .singleElement()
        .satisfies(line -> assertThat(line.get("amountVnd").asText()).isEqualTo(amount));
  }

  /** The issued charges of the invoice, which nothing later may change. */
  private JsonNode charges(UUID invoice) {
    JsonNode read = billing.invoice(invoice);
    return json.valueToTree(
        Map.of(
            "lines", read.get("lines"),
            "original", read.get("originalTotalVnd"),
            "adjustments", read.get("netAdjustmentsVnd"),
            "receipts", read.get("netReceiptsVnd"),
            "due", read.get("dueDate")));
  }

  private void check(Set<UUID> rooms, Set<UUID> types, LocalDate from) {
    new TransactionTemplate(transactions)
        .executeWithoutResult(s ->
            obligations.requireNoneGenerated(
                new HousingChange(
                    rooms,
                    types,
                    JourneySupport.vietnam(from.atStartOfDay()),
                    Optional.empty(),
                    types.isEmpty() ? ChangeKind.ROOM_TYPE : ChangeKind.RENT_RATE)));
  }

  private void assertAllowed(Set<UUID> rooms, Set<UUID> types, LocalDate from) {
    check(rooms, types, from);
  }

  private void assertProtected(
      Set<UUID> rooms, Set<UUID> types, LocalDate from, List<YearMonth> billed) {
    assertThatThrownBy(() -> check(rooms, types, from))
        .isInstanceOfSatisfying(
            DomainException.class,
            e -> {
              assertThat(e.code()).isEqualTo("GENERATED_OBLIGATIONS_EXIST");
              assertThat(e.getMessage()).contains("only after " + billed.getLast());
              assertThat(e.details())
                  .extracting(d -> d.message())
                  .containsExactlyElementsOf(billed.stream().map(YearMonth::toString).toList());
            });
  }

  // Journey --------------------------------------------------------------------------------------

  private void at(LocalDateTime time) {
    journey().moveClockTo(time);
    signInAgain(manager, reviewer, assigner, finance, student);
  }

  private UUID claim(UUID invoice, String amount) {
    return BillingSteps.claim(
        student, invoice, LocalDate.ofInstant(clock.instant(), JourneySupport.VIETNAM), amount);
  }

  private UUID checkOutAtTheStartOf(YearMonth month) {
    Reply left =
        reviewer.post(
            "/api/room-assignments/" + assignment + "/checkout",
            Map.of(
                "effectiveAt",
                BillingSteps.monthStart(month).toString(),
                "reason",
                "Sinh viên trả phòng cuối tháng"));
    assertThat(left.status()).as(left.toString()).isEqualTo(200);
    return UUID.fromString(left.data().get("clearance").get("id").asText());
  }

  /** One student in a one-bed metered room from 1 February. */
  private void checkedInStudent() {
    journey().moveClockTo(t.setUp());
    manager = staff("manager", RoleCode.HOUSING_MANAGER);
    reviewer = staff("reviewer", RoleCode.ACCOMMODATION_STAFF);
    assigner = staff("assigner", RoleCode.ACCOMMODATION_STAFF);
    finance = staff("finance", RoleCode.FINANCE_STAFF);
    billing = new BillingSteps(finance, json);
    student = approvedStudent("student-balances", reviewer);
    housing = housing(manager, 1, 600_000);
    giveBuilding(assigner, reviewer, housing.building());
    UUID intake = publishedIntake(reviewer, t);

    at(t.inWindow());
    Reply applied = apply(student, intake, t, false);
    assertThat(applied.status()).as(applied.toString()).isEqualTo(201);
    UUID application = applied.id("id");

    at(t.review());
    long revision =
        reviewer.get("/api/applications/" + application).data().get("revision").asLong();
    Reply approved = approveApplication(reviewer, application, revision, null, null);
    assertThat(approved.status()).as(approved.toString()).isEqualTo(200);

    at(t.allocation());
    journey().runInitialRanking();
    JsonNode top = candidates(reviewer, housing.room()).data().get("items").get(0);
    Reply allocated =
        allocate(reviewer, housing.room(), application, top.get("applicationRevision").asLong());
    assertThat(allocated.status()).as(allocated.toString()).isEqualTo(201);
    assignment = allocated.id("id");
    meters =
        billing.equip(
            housing.room(),
            JourneySupport.vietnam(t.allocation()),
            february,
            List.of(
                new BillingSteps.MeterPlan("ELECTRICITY", "kWh", "10", "60", "3000"),
                new BillingSteps.MeterPlan("WATER", "m3", "1", "6", "8000")));

    at(t.arrival());
    Reply in = reviewer.post("/api/room-assignments/" + assignment + "/check-in", "{}");
    assertThat(in.status()).as(in.toString()).isEqualTo(200);
  }

  // Values ---------------------------------------------------------------------------------------

  private static JsonNode ok(Reply reply) {
    assertThat(reply.status()).as(reply.toString()).isEqualTo(200);
    return reply.data();
  }

  private static JsonNode find(JsonNode items, String field, String value) {
    for (JsonNode item : items) {
      if (item.get(field).asText().equals(value)) {
        return item;
      }
    }
    throw new AssertionError("no " + field + " " + value + " in " + items);
  }

  private static List<String> texts(JsonNode node, String... fields) {
    List<String> values = new ArrayList<>();
    for (String field : fields) {
      values.add(node.get(field).asText());
    }
    return values;
  }

  private static String text(long amount) {
    return Long.toString(amount);
  }

  private static BigInteger vnd(long amount) {
    return BigInteger.valueOf(amount);
  }
}
