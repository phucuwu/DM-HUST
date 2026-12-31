package vn.edu.hust.dmhust.modules.finance.application.billing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.accommodation.support.ResidencyIT;
import vn.edu.hust.dmhust.modules.finance.application.port.read.BillingIssueSelectionReadRepository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.MonthResultReadRepository;
import vn.edu.hust.dmhust.modules.finance.contract.FinanceBillingGuard;
import vn.edu.hust.dmhust.modules.finance.domain.BillingIssuePolicy;
import vn.edu.hust.dmhust.modules.finance.domain.BillingIssueRecord;
import vn.edu.hust.dmhust.modules.finance.domain.FinanceEvidence;
import vn.edu.hust.dmhust.modules.finance.domain.Meter;
import vn.edu.hust.dmhust.modules.finance.domain.MeterAssignmentPolicy;
import vn.edu.hust.dmhust.modules.finance.domain.MeterReadingPolicy;
import vn.edu.hust.dmhust.modules.finance.domain.UtilityTariff;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.BillingIssueWriteRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.ReadingWriteRepository.AcceptedReading;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.RequestWriteRepository;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.EvidenceWriteRepositoryAdapter;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.MeterAssignmentWriteRepositoryAdapter;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.MeterWriteRepositoryAdapter;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.ReadingWriteRepositoryAdapter;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.TariffWriteRepositoryAdapter;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;

/**
 * US-S2-F15-005 on PostgreSQL through the wired beans: the production admission shares each room's
 * utility over every resident of the room (C-09 room roster), from Finance's own meter assignment,
 * reading and tariff rows, then prepares and issues it. Residency comes from D's own allocation,
 * check-in, transfer and checkout. Rents: 3,100,000 VND a month in the twin and 6,200,000 in the
 * single.
 */
class MonthlyUtilityAdmissionIT extends ResidencyIT {
  private static final YearMonth MARCH = YearMonth.of(2027, 3);
  private static final LocalDate MAR_1 = LocalDate.of(2027, 3, 1);
  private static final LocalDate MAR_11 = LocalDate.of(2027, 3, 11);
  private static final LocalDate APR_1 = LocalDate.of(2027, 4, 1);
  private static final LocalDate DUE = LocalDate.of(2027, 4, 30);
  private static final Instant OPEN = hanoi(MAR_1, 0);
  private static final Instant CLOSE = hanoi(APR_1, 0);

  @Autowired private MonthlyChargeAdmission wired;
  @Autowired private ManageBillingPrepareHandler wiredPreparer;
  @Autowired private ManageBillingIssueHandler wiredIssuer;
  @Autowired private ObjectMapper mapper;
  @Autowired private FinanceBillingGuard guards;
  @Autowired private RequestWriteRepository requests;
  @Autowired private BillingIssueSelectionReadRepository selections;
  @Autowired private MonthResultReadRepository results;
  @Autowired private BillingIssueWriteRepository issues;

  private UUID twin;
  private UUID single;
  private UUID evidence;
  private NamedParameterJdbcTemplate named;
  private InvoiceLineBasisDecoder decoder;

  @BeforeEach
  void rooms() {
    var housing = fixtures.housing();
    twin =
        housing.room(
            building,
            "3",
            housing.roomType(HousingFixtures.unique("Twin"), 2, 3_100_000L, "ACTIVE", SINCE),
            SINCE);
    single =
        housing.room(
            building,
            "3",
            housing.roomType(HousingFixtures.unique("One"), 1, 6_200_000L, "ACTIVE", SINCE),
            SINCE);
    named = new NamedParameterJdbcTemplate(jdbc);
    decoder = new InvoiceLineBasisDecoder(mapper);
    evidence = UUID.randomUUID();
    write(() ->
        new EvidenceWriteRepositoryAdapter(named)
            .store(
                FinanceEvidence.create(
                    evidence,
                    FinanceEvidence.Kind.READING_SOURCE,
                    "text/plain",
                    "Synthetic observed register values".getBytes(StandardCharsets.UTF_8),
                    staff,
                    OPEN.minusSeconds(3600))));
  }

  private void write(Runnable action) {
    new TransactionTemplate(transactions).executeWithoutResult(s -> action.run());
  }

  /**
   * A meter of {@code room} assigned before March, with a March tariff ({@code price}, or none) and
   * readings at the March opening and closing ({@code closing} null: no closing reading).
   */
  private void metered(
      UUID room, Meter.Utility utility, String opening, String closing, String price) {
    var meter = UUID.randomUUID();
    var assignment = UUID.randomUUID();
    var unit = utility == Meter.Utility.ELECTRICITY ? "kWh" : "m3";
    write(() -> {
      new MeterWriteRepositoryAdapter(named)
          .insert(Meter.create(meter, utility, unit, meter.toString(), new BigDecimal("100000")));
      new MeterAssignmentWriteRepositoryAdapter(named)
          .insert(
              assignment,
              new MeterAssignmentPolicy.Assignment(
                  meter, room, utility, OPEN.minusSeconds(86_400), null),
              evidence,
              staff,
              OPEN);
      if (price != null)
        new TariffWriteRepositoryAdapter(named)
            .insert(
                UUID.randomUUID(),
                new UtilityTariff.Rate(
                    assignment, utility, MARCH.atDay(1), new BigDecimal(price), 1, false),
                staff,
                OPEN);
      var readings = new ArrayList<AcceptedReading>();
      readings.add(reading(meter, OPEN, opening, unit));
      if (closing != null) readings.add(reading(meter, CLOSE, closing, unit));
      new ReadingWriteRepositoryAdapter(named).insertAll(readings);
    });
  }

  private AcceptedReading reading(UUID meter, Instant at, String value, String unit) {
    return new AcceptedReading(
        new MeterReadingPolicy.Reading(meter, at, new BigDecimal(value), unit),
        evidence,
        staff,
        CLOSE.plusSeconds(3600));
  }

  /** Electricity 100 kWh at 3,000 (300,000 VND) and water 7.5 m3 at 12,345.67 (92,593 VND). */
  private void standardMeters(UUID room) {
    metered(room, Meter.Utility.ELECTRICITY, "1000", "1100", "3000");
    metered(room, Meter.Utility.WATER, "50", "57.5", "12345.67");
  }

  /** The caller's early locks (actor, then students), as an authorized command would hold. */
  private <T> T locked(Set<UUID> students, Supplier<T> action) {
    return new TransactionTemplate(transactions)
        .execute(s -> {
          jdbc.queryForList("SELECT id FROM user_account WHERE id=? FOR SHARE", staff);
          for (var id : students.stream().sorted().toList())
            jdbc.queryForList(
                "SELECT account_id FROM student WHERE account_id=? FOR KEY SHARE", id);
          return action.get();
        });
  }

  private MonthlyChargeAdmission.Calculation admit(UUID student) {
    return locked(
            Set.of(student), () -> wired.admit(MARCH.atDay(1), Set.of(student), Set.of(student)))
        .getFirst();
  }

  private ManageBillingPrepareHandler.Outcome prepare(Set<UUID> students) {
    return locked(
        students, () -> wiredPreparer.prepare(staff, UUID.randomUUID(), MARCH.atDay(1), students));
  }

  private ManageBillingIssueHandler.Outcome issue(
      ManageBillingIssueHandler issuer, ManageBillingPrepareHandler.Outcome prepared) {
    var selected = new HashMap<UUID, UUID>();
    prepared.results().forEach(r -> selected.put(r.studentAccountId(), r.currentRevisionId()));
    return locked(
        selected.keySet(),
        () ->
            issuer.issue(
                staff, UUID.randomUUID(), MARCH.atDay(1), DUE, prepared.batchRevision(), selected));
  }

  private ManageBillingIssueHandler issuer(MonthlyChargeAdmission admission) {
    return new ManageBillingIssueHandler(
        transactions,
        clock,
        ZoneId.of("Asia/Ho_Chi_Minh"),
        requests,
        guards,
        selections,
        results,
        admission,
        issues,
        mapper,
        entry -> {});
  }

  private JsonNode tree(String text) {
    return mapper.readTree(text);
  }

  private static BigInteger vnd(long amount) {
    return BigInteger.valueOf(amount);
  }

  private static Map<BillingIssueRecord.Kind, BillingIssueRecord.Line> byKind(
      MonthlyChargeAdmission.Calculation calculation, UUID room) {
    var lines = new HashMap<BillingIssueRecord.Kind, BillingIssueRecord.Line>();
    for (var line : calculation.lines())
      if (line.roomId().equals(room)) assertThat(lines.put(line.kind(), line)).isNull();
    return lines;
  }

  private void assertDecodes(MonthlyChargeAdmission.Calculation calculation) {
    for (var line : calculation.lines())
      assertThat(decoder.decode(line))
          .as("retained v1 line basis")
          .isInstanceOf(InvoiceLineBasisDecoder.Available.class);
  }

  private JsonNode calculationOf(BillingIssueRecord.Line line) {
    return tree(line.exactBasisJson()).get("calculation");
  }

  @Test
  @Tag("AC-S2-F15-005-01")
  @Tag("AC-S2-F15-005-02")
  @Tag("AC-S2-F15-006-02")
  @Tag("AC-S2-F15-002-07")
  void theRoomChargeIsSharedOverEveryResidentIncludingAnUnselectedOneAndIssued() {
    UUID first = allocated(twin);
    // Held from 1 February, arrives on 11 March: the held nights add nothing to the denominator.
    UUID second = allocated(twin);
    clock.set(ARRIVAL);
    checkIn(first, null);
    clock.set(hanoi(MAR_11, 9));
    checkIn(second, null);
    clock.set(hanoi(APR_1, 9));
    standardMeters(twin);
    UUID a = studentOf(first);
    UUID b = studentOf(second);

    // Only A is selected; B is still in A's denominator: 31 + 21 = 52 nights.
    var forA = admit(a);
    assertThat(tree(forA.coverageJson()).get("complete").booleanValue()).isTrue();
    var linesA = byKind(forA, twin);
    assertThat(linesA)
        .containsOnlyKeys(
            BillingIssueRecord.Kind.RENT,
            BillingIssueRecord.Kind.ELECTRICITY,
            BillingIssueRecord.Kind.WATER);
    var electricityA = linesA.get(BillingIssueRecord.Kind.ELECTRICITY);
    // 300,000 x 31/52 = 178,846.15; 300,000 x 21/52 = 121,153.85: the remaining dong goes to B.
    assertThat(electricityA.roundedAmount()).isEqualTo(vnd(178_846));
    assertThat(electricityA.nights()).isEqualTo(31);
    assertThat(electricityA.quantity()).isEqualByComparingTo("100");
    assertThat(calculationOf(electricityA).get("roomBillableNights").intValue()).isEqualTo(52);
    assertThat(calculationOf(electricityA).get("roundedRoomChargeVnd").stringValue())
        .isEqualTo("300000");
    // 92,592.525 rounds to 92,593; x 31/52 = 55,199.98 and x 21/52 = 37,393.01: A gets the dong.
    assertThat(linesA.get(BillingIssueRecord.Kind.WATER).roundedAmount()).isEqualTo(vnd(55_200));
    assertDecodes(forA);
    var utility = tree(forA.sourceBasisJson()).get("utility");
    assertThat(utility).hasSize(2);
    assertThat(utility)
        .allSatisfy(u -> {
          assertThat(u.get("complete").booleanValue()).isTrue();
          assertThat(u.get("rosterRevision").stringValue()).startsWith("room-roster-v1:");
        });
    assertThat(
            tree(electricityA.basisRefsJson())
                .get("sourceReferences")
                .valueStream()
                .map(r -> r.get("kind").stringValue())
                .distinct())
        .containsExactlyInAnyOrder("RESIDENCY", "METER_ASSIGNMENT", "TARIFF", "READING");

    var forB = admit(b);
    var linesB = byKind(forB, twin);
    assertThat(linesB.get(BillingIssueRecord.Kind.ELECTRICITY).roundedAmount())
        .isEqualTo(vnd(121_154));
    assertThat(linesB.get(BillingIssueRecord.Kind.WATER).roundedAmount()).isEqualTo(vnd(37_393));
    assertThat(
            electricityA
                .roundedAmount()
                .add(linesB.get(BillingIssueRecord.Kind.ELECTRICITY).roundedAmount()))
        .as("the shares sum to the room charge")
        .isEqualTo(vnd(300_000));
    assertThat(
            linesA
                .get(BillingIssueRecord.Kind.WATER)
                .roundedAmount()
                .add(linesB.get(BillingIssueRecord.Kind.WATER).roundedAmount()))
        .isEqualTo(vnd(92_593));

    var prepared = prepare(Set.of(a));
    var issued = issue(wiredIssuer, prepared);
    var item = issued.items().getFirst();
    assertThat(item.action()).isEqualTo(BillingIssuePolicy.Action.ISSUE);
    assertThat(item.amount()).isEqualTo(vnd(3_100_000 + 178_846 + 55_200));
    assertThat(
            jdbc.queryForList(
                "SELECT kind FROM finance_invoice_line WHERE invoice_id=? ORDER BY kind",
                String.class,
                item.invoiceId()))
        .containsExactly("ELECTRICITY", "RENT", "WATER");
  }

  @Test
  @Tag("AC-S2-F15-005-01")
  @Tag("AC-S2-F15-005-02")
  @Tag("AC-S2-F15-004-02")
  void aMidnightTransferSharesEachRoomForItsOwnNights() {
    UUID mover = allocated(twin);
    UUID stayer = allocated(twin);
    clock.set(ARRIVAL);
    checkIn(mover, null);
    checkIn(stayer, null);
    clock.set(hanoi(MAR_11, 9));
    transfer(mover, single, hanoi(MAR_11, 0));
    clock.set(hanoi(APR_1, 9));
    standardMeters(twin);
    metered(single, Meter.Utility.ELECTRICITY, "10", "60", "3000");
    metered(single, Meter.Utility.WATER, "1", "3", "10000");

    var moved = admit(studentOf(mover));
    assertThat(tree(moved.coverageJson()).get("complete").booleanValue()).isTrue();
    var inTwin = byKind(moved, twin);
    var inSingle = byKind(moved, single);
    // Twin: 1 to 10 March (10 nights) against the stayer's 31: 300,000 x 10/41 = 73,170.73.
    assertThat(inTwin.get(BillingIssueRecord.Kind.ELECTRICITY).nights()).isEqualTo(10);
    assertThat(
            calculationOf(inTwin.get(BillingIssueRecord.Kind.ELECTRICITY))
                .get("roomBillableNights")
                .intValue())
        .isEqualTo(41);
    // Single: alone from 11 March, so the whole room charge.
    assertThat(inSingle.get(BillingIssueRecord.Kind.ELECTRICITY).roundedAmount())
        .isEqualTo(vnd(150_000));
    assertThat(inSingle.get(BillingIssueRecord.Kind.WATER).roundedAmount()).isEqualTo(vnd(20_000));
    assertThat(inSingle.get(BillingIssueRecord.Kind.ELECTRICITY).nights()).isEqualTo(21);
    assertDecodes(moved);

    var stayed = byKind(admit(studentOf(stayer)), twin);
    for (var kind : List.of(BillingIssueRecord.Kind.ELECTRICITY, BillingIssueRecord.Kind.WATER))
      assertThat(inTwin.get(kind).roundedAmount().add(stayed.get(kind).roundedAmount()))
          .as("twin %s shares sum to the room charge", kind)
          .isEqualTo(kind == BillingIssueRecord.Kind.ELECTRICITY ? vnd(300_000) : vnd(92_593));
    assertThat(inTwin.get(BillingIssueRecord.Kind.ELECTRICITY).roundedAmount())
        .isEqualTo(vnd(73_171));
  }

  @Test
  @Tag("AC-S2-F15-005-01")
  @Tag("AC-S2-F15-005-04")
  void aHeldPlaceAndANoShowAddNoNightAndAnEmptyRoomIsDeferredNotCharged() {
    UUID resident = allocated(twin);
    // Allocated in the twin, never arrives: no stay, no night.
    UUID noShow = allocated(twin);
    // Held in the single through March, arrives on 5 April: the single had no billable night.
    UUID held = allocated(single);
    clock.set(ARRIVAL);
    checkIn(resident, null);
    clock.set(hanoi(LocalDate.of(2027, 4, 5), 9));
    checkIn(held, null);
    clock.set(hanoi(LocalDate.of(2027, 4, 6), 9));
    standardMeters(twin);
    standardMeters(single);

    var alone = byKind(admit(studentOf(resident)), twin);
    assertThat(alone.get(BillingIssueRecord.Kind.ELECTRICITY).roundedAmount())
        .as("the only billable resident carries the whole room")
        .isEqualTo(vnd(300_000));
    assertThat(
            calculationOf(alone.get(BillingIssueRecord.Kind.WATER))
                .get("roomBillableNights")
                .intValue())
        .isEqualTo(31);

    var heldOnly = admit(studentOf(held));
    assertThat(tree(heldOnly.coverageJson()).get("complete").booleanValue()).isTrue();
    assertThat(heldOnly.lines())
        .as("the single's March charge is deferred: no zero line and no charge to anyone")
        .isEmpty();
    assertThat(tree(heldOnly.sourceBasisJson()).get("utility")).isEmpty();
    var noShowCase = admit(studentOf(noShow));
    assertThat(noShowCase.lines()).isEmpty();

    var prepared = prepare(Set.of(studentOf(held), studentOf(noShow)));
    assertThat(issue(wiredIssuer, prepared).items())
        .extracting(ManageBillingIssueHandler.Item::action)
        .containsOnly(BillingIssuePolicy.Action.NO_CHARGE);
  }

  @Test
  @Tag("AC-S2-F15-005-03")
  @Tag("AC-S2-F15-006-04")
  @Tag("AC-S2-F15-002-07")
  @Tag("AC-S2-F15-003-02")
  void aMissingReadingOrTariffGivesAnIncompleteBasisNeverAZero() {
    UUID id = resident(twin);
    clock.set(hanoi(APR_1, 9));
    // Electricity without a March tariff; water without a closing reading.
    metered(twin, Meter.Utility.ELECTRICITY, "1000", "1100", null);
    metered(twin, Meter.Utility.WATER, "50", null, "12345.67");
    UUID student = studentOf(id);

    var calculation = admit(student);
    var coverage = tree(calculation.coverageJson());
    assertThat(coverage.get("complete").booleanValue()).isFalse();
    assertThat(coverage.get("reasons"))
        .extracting(JsonNode::stringValue)
        .containsExactly("MISSING");
    assertThat(tree(calculation.sourceBasisJson()).get("utility"))
        .allSatisfy(u -> {
          assertThat(u.get("complete").booleanValue()).isFalse();
          assertThat(u.get("gap").stringValue()).isEqualTo("ROOM_UTILITY_SOURCES");
        });
    assertThat(calculation.lines()).extracting(l -> l.kind().name()).containsExactly("RENT");
    var prepared = prepare(Set.of(student));
    assertThatThrownBy(() -> issue(wiredIssuer, prepared))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("BATCH_NOT_READY");
  }

  private UUID room(String number, int beds, long rent) {
    var housing = fixtures.housing();
    return housing.room(
        building,
        number,
        housing.roomType(HousingFixtures.unique("Mixed"), beds, rent, "ACTIVE", SINCE),
        SINCE);
  }

  /** The calculation without its random line ids and its time. */
  private static String content(MonthlyChargeAdmission.Calculation c) {
    var text = new StringBuilder(c.sourceBasisJson()).append(c.coverageJson());
    for (var l : c.lines())
      text.append('\n')
          .append(List.of(l.roomId(), l.roomTypeId(), l.serviceMonth(), l.kind(), l.nights()))
          .append(List.of(l.monthDays(), l.quantity(), l.roundedAmount(), l.exactBasisJson()))
          .append(List.of(l.assignmentRevision(), l.basisRefsJson(), l.roundingRuleVersion()))
          .append(l.rentRevision())
          .append(l.readingRevision())
          .append(l.tariffRevision());
    return text.toString();
  }

  private void sameTogetherAsAlone(Set<UUID> students) {
    var together = locked(students, () -> wired.admit(MARCH.atDay(1), students, students));
    assertThat(together).hasSize(students.size());
    for (var calculation : together)
      assertThat(content(calculation)).isEqualTo(content(admit(calculation.studentId())));
  }

  @Test
  @Tag("AC-S2-F15-004-02")
  @Tag("AC-S2-F15-005-01")
  @Tag("AC-S2-F15-005-03")
  void aMixedSelectionGivesEachStudentTheBasisOfItsOwnAdmission() {
    UUID unmetered = room("7", 1, 1_550_000L);
    UUID untariffed = room("8", 1, 930_000L);
    UUID mover = allocated(twin);
    UUID stayer = allocated(twin);
    UUID inUnmetered = allocated(unmetered);
    UUID inUntariffed = allocated(untariffed);
    UUID noShow = allocated(room("9", 1, 620_000L));
    clock.set(ARRIVAL);
    for (var id : List.of(mover, stayer, inUnmetered, inUntariffed)) checkIn(id, null);
    clock.set(hanoi(MAR_11, 9));
    transfer(mover, single, hanoi(MAR_11, 0));
    clock.set(hanoi(APR_1, 9));
    standardMeters(twin);
    metered(single, Meter.Utility.ELECTRICITY, "10", "60", "3000");
    metered(single, Meter.Utility.WATER, "1", "3", "10000");
    metered(untariffed, Meter.Utility.ELECTRICITY, "10", "60", null);
    metered(untariffed, Meter.Utility.WATER, "1", null, "10000");
    var students = new java.util.HashSet<UUID>();
    for (var id : List.of(mover, stayer, inUnmetered, inUntariffed, noShow))
      students.add(studentOf(id));

    sameTogetherAsAlone(students);

    // The student who never arrived also has a stay that began and ended at one instant.
    var stay = UUID.randomUUID();
    var instant = java.sql.Timestamp.from(hanoi(LocalDate.of(2027, 3, 15), 10));
    jdbc.update(
        """
        INSERT INTO residency_stay(id,student_account_id,status,revision,opened_at,closed_at,
          created_at,updated_at) VALUES (?,?,'CLOSED',1,?,?,?,?)
        """,
        stay,
        studentOf(noShow),
        instant,
        instant,
        instant,
        instant);
    jdbc.update(
        """
        INSERT INTO room_assignment(id,room_id,student_account_id,status,start_date,
          expected_end_date,checked_in_at,checked_out_at,created_at,updated_at,effective_start_at,
          reserved_until,stay_id,end_reason)
        VALUES (?,?,?,'CHECKED_OUT','2027-03-15','2027-03-15',?,?,?,?,?,?,?,'DEPARTURE')
        """,
        UUID.randomUUID(),
        twin,
        studentOf(noShow),
        instant,
        instant,
        instant,
        instant,
        instant,
        instant,
        stay);
    sameTogetherAsAlone(students);
    var stays =
        locked(students, () -> wired.admit(MARCH.atDay(1), students, students)).stream()
            .filter(c -> c.studentId().equals(studentOf(noShow)))
            .map(c -> tree(c.sourceBasisJson()).get("residency").get("stays"))
            .findFirst()
            .orElseThrow();
    assertThat(stays)
        .extracting(s -> s.get("stayId").stringValue())
        .containsExactly(stay.toString());
  }

  @Test
  @Tag("AC-S2-F15-005-03")
  @Tag("AC-S2-F15-004-05")
  @Tag("AC-S2-F15-006-04")
  void anUnselectedCoResidentsChangeAfterTheReadIsRefusedAsStaleBeforeWriting() throws Exception {
    UUID selected = allocated(twin);
    UUID coResident = allocated(twin);
    clock.set(ARRIVAL);
    checkIn(selected, null);
    checkIn(coResident, null);
    clock.set(hanoi(APR_1, 9));
    standardMeters(twin);
    UUID student = studentOf(selected);
    var prepared = prepare(Set.of(student));
    // D checks the co-resident out, backdated into March, after the issuer's admission read. It
    // takes only the co-resident's guard, never the selected student's, so it commits meanwhile.
    MonthlyChargeAdmission racing =
        new MonthlyChargeAdmission() {
          @Override
          public List<Calculation> admit(LocalDate month, Set<UUID> chosen, Set<UUID> pending) {
            var calculations = wired.admit(month, chosen, pending);
            try (var thread = Executors.newSingleThreadExecutor()) {
              thread.submit(() -> checkOut(coResident, hanoi(LocalDate.of(2027, 3, 21), 9))).get();
            } catch (Exception e) {
              throw new IllegalStateException(e);
            }
            return calculations;
          }

          @Override
          public void recheck(LocalDate month, List<Calculation> calculations) {
            wired.recheck(month, calculations);
          }
        };

    assertThatThrownBy(() -> issue(issuer(racing), prepared))
        .isInstanceOfSatisfying(
            MonthlyChargeAdmission.SourceChanged.class,
            e ->
                assertThat(e.source())
                    .isEqualTo(MonthlyChargeAdmission.SourceChanged.Source.RESIDENCY_ROSTER))
        .hasMessageContaining("Residency roster changed");
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM finance_invoice i JOIN finance_month_result r"
                    + " ON r.id=i.month_result_id WHERE r.student_account_id=?",
                Integer.class,
                student))
        .isZero();
    assertThatThrownBy(() -> issue(wiredIssuer, prepared))
        .as("the retained preview rests on the old roster")
        .hasMessageContaining("STALE_PREVIEW");

    var again = prepare(Set.of(student));
    var issued = issue(wiredIssuer, again);
    // The co-resident now has 20 nights: 300,000 x 31/51 = 182,352.94 for the selected student.
    assertThat(issued.items().getFirst().amount()).isEqualTo(vnd(3_100_000 + 182_353 + 56_282));
  }
}
