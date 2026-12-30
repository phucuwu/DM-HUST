package vn.edu.hust.dmhust.modules.finance.application.billing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import java.math.BigInteger;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.accommodation.support.ResidencyIT;
import vn.edu.hust.dmhust.modules.finance.application.port.read.BillingIssueSelectionReadRepository;
import vn.edu.hust.dmhust.modules.finance.application.port.read.MonthResultReadRepository;
import vn.edu.hust.dmhust.modules.finance.contract.EffectiveHousingFactsPort;
import vn.edu.hust.dmhust.modules.finance.contract.FinanceBillingGuard;
import vn.edu.hust.dmhust.modules.finance.contract.ResidencyFactsPort;
import vn.edu.hust.dmhust.modules.finance.domain.BillingIssuePolicy;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.BillingBatchWriteRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.BillingIssueWriteRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.MonthResultWriteRepository;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.RequestWriteRepository;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;

/**
 * The production {@link MonthlyChargeAdmission} on PostgreSQL: residency made by D's own
 * allocation, check-in, transfer, checkout and correction (C-09), rent from housing's real {@code
 * room_type_association} / {@code room_type_rent_price} rows (FC-6), through the real preparer and
 * issuer.
 *
 * <p>The wired bean shares utility over the whole room ({@link RoomUtilityShares}, {@code
 * MonthlyUtilityAdmissionIT}); these rooms have no meter, so it reports their utility incomplete.
 * The tests of complete rent therefore build the same handler with a test-only utility part that
 * declares a room without metered utility ({@link #NO_METERED_UTILITY}); it is a fixture, not a
 * producer, and it is the only substitute. Rents: 3,100,000 VND a month in the twin room and
 * 6,200,000 in the single, so a March night costs 100,000 or 200,000.
 */
class MonthlyChargeAdmissionIT extends ResidencyIT {
  private static final YearMonth FEBRUARY = YearMonth.of(2027, 2);
  private static final LocalDate APR_1 = LocalDate.of(2027, 4, 1);
  private static final LocalDate DUE = LocalDate.of(2027, 4, 30);
  private static final ZoneId VIETNAM = ZoneId.of("Asia/Ho_Chi_Minh");

  /** Test-only: a room without metered utility, so a complete rent basis can be issued. */
  private static final ManageMonthlyChargeAdmissionHandler.RoomUtility NO_METERED_UTILITY =
      (student, month, room, type, nights, utility, at) ->
          new ManageMonthlyChargeAdmissionHandler.Share(List.of(), null, Set.of());

  @Autowired private MonthlyChargeAdmission wired;
  @Autowired private ManageBillingPrepareHandler wiredPreparer;
  @Autowired private ManageBillingIssueHandler wiredIssuer;
  @Autowired private ResidencyFactsPort residencyFacts;
  @Autowired private EffectiveHousingFactsPort housingFacts;
  @Autowired private FinanceBillingGuard guards;
  @Autowired private ObjectMapper mapper;
  @Autowired private RequestWriteRepository requests;
  @Autowired private BillingIssueSelectionReadRepository selections;
  @Autowired private MonthResultReadRepository results;
  @Autowired private MonthResultWriteRepository resultWrites;
  @Autowired private BillingBatchWriteRepository batchWrites;
  @Autowired private BillingIssueWriteRepository issues;

  private HousingFixtures.Type twinType;
  private UUID twin;
  private UUID single;
  private InvoiceLineBasisDecoder decoder;

  @BeforeEach
  void rooms() {
    var housing = fixtures.housing();
    twinType = housing.roomType(HousingFixtures.unique("Twin"), 2, 3_100_000L, "ACTIVE", SINCE);
    twin = housing.room(building, "3", twinType, SINCE);
    single =
        housing.room(
            building,
            "3",
            housing.roomType(HousingFixtures.unique("One"), 1, 6_200_000L, "ACTIVE", SINCE),
            SINCE);
    decoder = new InvoiceLineBasisDecoder(mapper);
  }

  private ManageMonthlyChargeAdmissionHandler complete() {
    return new ManageMonthlyChargeAdmissionHandler(
        clock,
        guards,
        new ReadMonthlyRentHandler(residencyFacts, housingFacts),
        housingFacts,
        NO_METERED_UTILITY,
        mapper);
  }

  private ManageBillingPrepareHandler preparer(MonthlyChargeAdmission admission) {
    return new ManageBillingPrepareHandler(
        transactions,
        clock,
        VIETNAM,
        requests,
        selections,
        admission,
        guards,
        resultWrites,
        batchWrites,
        mapper);
  }

  private ManageBillingIssueHandler issuer(MonthlyChargeAdmission admission) {
    return new ManageBillingIssueHandler(
        transactions,
        clock,
        VIETNAM,
        requests,
        guards,
        selections,
        results,
        admission,
        issues,
        mapper,
        entry -> {});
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

  private ManageBillingPrepareHandler.Outcome prepare(
      ManageBillingPrepareHandler handler, YearMonth month, Set<UUID> students) {
    return locked(
        students, () -> handler.prepare(staff, UUID.randomUUID(), month.atDay(1), students));
  }

  private ManageBillingIssueHandler.Outcome issue(
      ManageBillingIssueHandler handler,
      YearMonth month,
      ManageBillingPrepareHandler.Outcome prepared) {
    var selected = new HashMap<UUID, UUID>();
    prepared.results().forEach(r -> selected.put(r.studentAccountId(), r.currentRevisionId()));
    return locked(
        selected.keySet(),
        () ->
            handler.issue(
                staff, UUID.randomUUID(), month.atDay(1), DUE, prepared.batchRevision(), selected));
  }

  private MonthlyChargeAdmission.Calculation admit(
      MonthlyChargeAdmission admission, YearMonth month, UUID student) {
    return locked(
            Set.of(student),
            () -> admission.admit(month.atDay(1), Set.of(student), Set.of(student)))
        .getFirst();
  }

  private JsonNode tree(String text) {
    return mapper.readTree(text);
  }

  private List<BigInteger> invoiceLines(UUID invoice) {
    return jdbc.queryForList(
        "SELECT rounded_amount FROM finance_invoice_line WHERE invoice_id=?"
            + " ORDER BY rounded_amount",
        BigInteger.class,
        invoice);
  }

  private String stayRevision(UUID assignment) {
    return jdbc.queryForObject(
        "SELECT s.revision::text FROM residency_stay s JOIN room_assignment a ON a.stay_id=s.id"
            + " WHERE a.id=?",
        String.class,
        assignment);
  }

  private void assertDecodes(MonthlyChargeAdmission.Calculation calculation) {
    for (var line : calculation.lines())
      assertThat(decoder.decode(line))
          .as("retained v1 line basis")
          .isInstanceOf(InvoiceLineBasisDecoder.Available.class);
  }

  @Test
  @Tag("AC-S2-F15-004-01")
  @Tag("AC-S2-F15-004-02")
  @Tag("AC-S2-F15-004-04")
  @Tag("AC-S2-F15-006-02")
  void aMidnightTransferAndACheckoutArePricedPerNightAndRoomThenIssued() {
    UUID first = allocated(twin);
    clock.set(hanoi(LocalDate.of(2027, 3, 5), 9));
    checkIn(first, null);
    LocalDate mar11 = LocalDate.of(2027, 3, 11);
    clock.set(hanoi(mar11, 9));
    UUID moved = transfer(first, single, hanoi(mar11, 0)).created().assignment().id();
    clock.set(hanoi(APR_1, 9));
    checkOut(moved, hanoi(LocalDate.of(2027, 3, 21), 9));
    UUID student = studentOf(first);
    var march = YearMonth.of(2027, 3);

    var calculation = admit(complete(), march, student);
    // 5 to 10 March in the twin (6 nights), 11 to 20 March in the single (10 nights).
    assertThat(calculation.lines())
        .extracting(l -> l.roomId(), l -> l.nights(), l -> l.roundedAmount())
        .containsExactly(
            org.assertj.core.groups.Tuple.tuple(twin, 6, BigInteger.valueOf(600_000)),
            org.assertj.core.groups.Tuple.tuple(single, 10, BigInteger.valueOf(2_000_000)));
    assertThat(calculation.lines()).allSatisfy(l -> assertThat(l.monthDays()).isEqualTo(31));
    assertThat(tree(calculation.coverageJson()).get("complete").booleanValue()).isTrue();
    assertDecodes(calculation);
    var source = tree(calculation.sourceBasisJson());
    assertThat(source.path("residency").path("stays")).hasSize(1);
    assertThat(source.path("housing").path("rooms")).hasSize(2);

    var admission = complete();
    var prepared = prepare(preparer(admission), march, Set.of(student));
    var issued = issue(issuer(admission), march, prepared);
    var item = issued.items().getFirst();
    assertThat(item.action()).isEqualTo(BillingIssuePolicy.Action.ISSUE);
    assertThat(item.amount()).isEqualTo(BigInteger.valueOf(2_600_000));
    assertThat(invoiceLines(item.invoiceId()))
        .containsExactly(BigInteger.valueOf(600_000), BigInteger.valueOf(2_000_000));
  }

  @Test
  @Tag("AC-S2-F15-004-01")
  @Tag("AC-S2-F15-004-03")
  @Tag("AC-S2-F15-006-05")
  void heldOnlyNoShowAndSameDayMonthsAreCompleteNoChargeThroughTheWiredBeans() {
    // Held in March, arrives in April.
    UUID held = allocated(twin);
    // Allocated, never arrives.
    UUID noShow = allocated(twin);
    // Arrives and leaves on 10 March: no midnight passed.
    UUID sameDay = allocated(single);
    clock.set(hanoi(LocalDate.of(2027, 3, 10), 9));
    checkIn(sameDay, null);
    clock.set(hanoi(LocalDate.of(2027, 3, 10), 19));
    checkOut(sameDay, hanoi(LocalDate.of(2027, 3, 10), 18));
    clock.set(hanoi(LocalDate.of(2027, 4, 5), 9));
    checkIn(held, null);
    clock.set(hanoi(LocalDate.of(2027, 4, 6), 9));
    var march = YearMonth.of(2027, 3);
    var students = Set.of(studentOf(held), studentOf(noShow), studentOf(sameDay));

    assertThat(wired).isInstanceOf(ManageMonthlyChargeAdmissionHandler.class);
    var prepared = prepare(wiredPreparer, march, students);
    for (var result : prepared.results()) {
      var revision = results.find(result.resultId()).orElseThrow().currentRevision();
      assertThat(tree(revision.sourceCoverageJson()).get("complete").booleanValue()).isTrue();
      assertThat(tree(revision.basisJson()).get("lines")).isEmpty();
      assertThat(tree(revision.basisJson()).get("totalVnd").stringValue()).isEqualTo("0");
    }
    var issued = issue(wiredIssuer, march, prepared);
    assertThat(issued.items())
        .extracting(ManageBillingIssueHandler.Item::action)
        .containsOnly(BillingIssuePolicy.Action.NO_CHARGE);
  }

  @Test
  @Tag("AC-S2-F15-005-03")
  @Tag("AC-S2-F15-006-04")
  void theWiredBeanLeavesAnUnmeteredRoomIncompleteAndKeepsTheRosterOfAnUnselectedCoResident() {
    UUID selected = allocated(twin);
    UUID coResident = allocated(twin);
    clock.set(ARRIVAL);
    checkIn(selected, null);
    checkIn(coResident, null);
    clock.set(hanoi(APR_1, 9));
    var march = YearMonth.of(2027, 3);
    UUID student = studentOf(selected);
    assertThat(studentOf(coResident)).isNotEqualTo(student);

    var calculation = admit(wired, march, student);
    var coverage = tree(calculation.coverageJson());
    assertThat(coverage.get("complete").booleanValue()).isFalse();
    assertThat(coverage.get("reasons"))
        .extracting(JsonNode::stringValue)
        .containsExactly("MISSING");
    var utility = tree(calculation.sourceBasisJson()).get("utility");
    assertThat(utility).hasSize(2);
    assertThat(utility)
        .allSatisfy(u -> {
          assertThat(u.get("roomId").stringValue()).isEqualTo(twin.toString());
          assertThat(u.get("gap").stringValue()).isEqualTo("ROOM_UTILITY_SOURCES");
          assertThat(u.get("complete").booleanValue()).isFalse();
          assertThat(u.get("rosterRevision").stringValue()).startsWith("room-roster-v1:");
        });
    assertThat(calculation.lines())
        .as("rent is kept, no utility line and no zero")
        .extracting(l -> l.kind().name())
        .containsExactly("RENT");

    var prepared = prepare(wiredPreparer, march, Set.of(student));
    assertThatIllegalStateException()
        .isThrownBy(() -> issue(wiredIssuer, march, prepared))
        .withMessageContaining("BATCH_NOT_READY");
  }

  @Test
  @Tag("AC-S2-F15-004-03")
  @Tag("AC-S2-F15-004-04")
  void anOverstayKeepsBeingBilledAndFebruaryHasItsActualLength() {
    UUID student = studying();
    UUID id = allocated(twin, student, FEB_1, LocalDate.of(2027, 2, 15));
    clock.set(ARRIVAL);
    checkIn(id, null);
    clock.set(hanoi(APR_1, 9));

    var february = admit(complete(), FEBRUARY, student);
    assertThat(february.lines())
        .singleElement()
        .satisfies(l -> {
          assertThat(l.nights()).isEqualTo(28);
          assertThat(l.monthDays()).isEqualTo(28);
          assertThat(l.roundedAmount()).isEqualTo(BigInteger.valueOf(3_100_000));
        });
    var march = admit(complete(), YearMonth.of(2027, 3), student);
    assertThat(march.lines())
        .as("past the expected end, not checked out: still billed")
        .singleElement()
        .satisfies(l -> assertThat(l.nights()).isEqualTo(31));
    assertDecodes(february);
    assertDecodes(march);
  }

  @Test
  @Tag("AC-S2-F15-004-04")
  @Tag("AC-S2-F15-005-02")
  void twoRentSegmentsInOneMonthRoundTheTotalAndGiveTheRemainderByLargestRemainder() {
    var housing = fixtures.housing();
    var type = housing.roomType(HousingFixtures.unique("Seg"), 2, 1_000_000L, "ACTIVE", SINCE);
    UUID room = housing.room(building, "3", type, SINCE);
    jdbc.update(
        "INSERT INTO room_type_rent_price (id, room_type_id, monthly_rent, effective_from,"
            + " created_at) VALUES (?, ?, 1500000, ?, now())",
        UUID.randomUUID(),
        type.id(),
        LocalDate.of(2027, 3, 16));
    UUID id = resident(room);
    clock.set(hanoi(APR_1, 9));

    var calculation = admit(complete(), YearMonth.of(2027, 3), studentOf(id));
    // 1,000,000 x 15/31 = 483,870.97 and 1,500,000 x 16/31 = 774,193.55; total 1,258,064.52 is
    // 1,258,065, so the two remaining dong go to both segments.
    assertThat(calculation.lines())
        .extracting(l -> l.nights(), l -> l.roundedAmount())
        .containsExactly(
            org.assertj.core.groups.Tuple.tuple(15, BigInteger.valueOf(483_871)),
            org.assertj.core.groups.Tuple.tuple(16, BigInteger.valueOf(774_194)));
    assertThat(
            calculation.lines().stream()
                .map(l -> l.roundedAmount())
                .reduce(BigInteger.ZERO, BigInteger::add))
        .isEqualTo(BigInteger.valueOf(1_258_065));
    assertThat(calculation.lines()).extracting(l -> l.rentRevision()).doesNotContainNull();
    assertDecodes(calculation);
  }

  @Test
  @Tag("AC-S2-F15-005-03")
  void aRoomWithoutRentInForceGivesAnIncompleteBasisNeverAZero() {
    var housing = fixtures.housing();
    // The type's first rent starts on 10 March: before it the room has no rent in force.
    var type =
        housing.roomType(
            HousingFixtures.unique("Gap"), 2, 900_000L, "ACTIVE", LocalDate.of(2027, 3, 10));
    UUID room = housing.room(building, "3", type, SINCE);
    UUID id = resident(room);
    clock.set(hanoi(APR_1, 9));

    var calculation = admit(complete(), YearMonth.of(2027, 3), studentOf(id));
    var coverage = tree(calculation.coverageJson());
    assertThat(coverage.get("complete").booleanValue()).isFalse();
    assertThat(coverage.get("reasons"))
        .extracting(JsonNode::stringValue)
        .containsExactly("INCONSISTENT");
    assertThat(calculation.lines()).isEmpty();
    var prepared = prepare(preparer(complete()), YearMonth.of(2027, 3), Set.of(studentOf(id)));
    assertThatIllegalStateException()
        .isThrownBy(() -> issue(issuer(complete()), YearMonth.of(2027, 3), prepared))
        .withMessageContaining("BATCH_NOT_READY");
  }

  @Test
  @Tag("AC-S2-F15-005-03")
  @Tag("AC-S2-F15-006-02")
  @Tag("AC-S2-F15-006-04")
  void aLateResidencyCorrectionChangesTheStayRevisionAndMakesThePreviewStale() {
    UUID id = resident(twin);
    clock.set(hanoi(APR_1, 9));
    checkOut(id, hanoi(LocalDate.of(2027, 3, 21), 9));
    var march = YearMonth.of(2027, 3);
    UUID student = studentOf(id);
    var prepared = prepare(preparer(complete()), march, Set.of(student));
    String billed = stayRevision(id);

    clock.set(hanoi(APR_1, 10));
    correct(event(id, "CHECKED_OUT"), hanoi(LocalDate.of(2027, 3, 11), 9));
    assertThat(stayRevision(id)).isNotEqualTo(billed);
    clock.set(hanoi(APR_1, 11));

    assertThatIllegalStateException()
        .isThrownBy(() -> issue(issuer(complete()), march, prepared))
        .withMessageContaining("STALE_PREVIEW");
    var again = prepare(preparer(complete()), march, Set.of(student));
    var issued = issue(issuer(complete()), march, again);
    assertThat(issued.items().getFirst().amount())
        .as("1 to 10 March after the correction")
        .isEqualTo(BigInteger.valueOf(1_000_000));
  }

  @Test
  @Tag("AC-S2-F15-004-05")
  @Tag("AC-S2-F15-006-04")
  @Tag("BR-RT-03")
  void aHousingChangeCommittedWhileTheIssuerRunsIsDetectedBeforeItWrites() {
    UUID id = resident(twin);
    clock.set(hanoi(APR_1, 9));
    var march = YearMonth.of(2027, 3);
    UUID student = studentOf(id);
    var admission = complete();
    var prepared = prepare(preparer(admission), march, Set.of(student));
    var concurrent = new TransactionTemplate(transactions);
    concurrent.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    // Housing commits a new rent for the room's type after the issuer's admission read: it takes
    // no Finance guard, so only the recheck before writing can see it (G-3 a).
    MonthlyChargeAdmission racing =
        new MonthlyChargeAdmission() {
          @Override
          public List<Calculation> admit(LocalDate month, Set<UUID> selected, Set<UUID> pending) {
            var calculations = admission.admit(month, selected, pending);
            concurrent.executeWithoutResult(s ->
                jdbc.update(
                    "INSERT INTO room_type_rent_price (id, room_type_id, monthly_rent,"
                        + " effective_from, created_at) VALUES (?, ?, 3410000, ?, now())",
                    UUID.randomUUID(),
                    twinType.id(),
                    LocalDate.of(2027, 3, 20)));
            return calculations;
          }

          @Override
          public void recheck(LocalDate month, List<Calculation> calculations) {
            admission.recheck(month, calculations);
          }
        };

    assertThatIllegalStateException()
        .isThrownBy(() -> issue(issuer(racing), march, prepared))
        .withMessageContaining("Effective housing changed");
    assertThat(
            jdbc.queryForObject(
                "SELECT count(*) FROM finance_invoice i JOIN finance_month_result r"
                    + " ON r.id=i.month_result_id WHERE r.student_account_id=?",
                Integer.class,
                student))
        .isZero();
    assertThatIllegalStateException()
        .as("the retained preview rests on the old housing revision")
        .isThrownBy(() -> issue(issuer(admission), march, prepared))
        .withMessageContaining("STALE_PREVIEW");
  }
}
