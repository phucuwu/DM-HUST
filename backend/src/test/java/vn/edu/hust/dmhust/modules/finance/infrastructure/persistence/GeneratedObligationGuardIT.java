package vn.edu.hust.dmhust.modules.finance.infrastructure.persistence;

import static org.assertj.core.api.Assertions.*;

import java.math.BigInteger;
import java.sql.Connection;
import java.sql.Timestamp;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.finance.application.obligation.ReadGeneratedObligationHandler;
import vn.edu.hust.dmhust.modules.finance.contract.*;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.PublicationWriteRepository.*;
import vn.edu.hust.dmhust.modules.finance.infrastructure.housing.EffectiveHousingFactsAdapter;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.*;
import vn.edu.hust.dmhust.modules.finance.support.PaymentActionTestRows;
import vn.edu.hust.dmhust.modules.housing.application.room.ReadRoomRentHistoryHandler;
import vn.edu.hust.dmhust.modules.housing.infrastructure.persistence.adapter.RoomRentHistoryReadRepositoryAdapter;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;
import vn.edu.hust.dmhust.support.SharedPostgres;

/**
 * GeneratedObligationGuard v1 (record 29) on real Finance tables. Invoices and NO_CHARGE results
 * are written as the schema stores them; housing tables only supply the FK parents of the lines.
 */
class GeneratedObligationGuardIT {
  private static final ZoneOffset VN = ZoneOffset.ofHours(7);
  private static final Instant ISSUE = Instant.parse("2027-02-02T00:00:00Z");
  private static final LocalDate DUE = LocalDate.of(2027, 3, 1);
  private static final LocalDate SEP = LocalDate.of(2026, 9, 1);
  private static final LocalDate OCT = LocalDate.of(2026, 10, 1);
  private static final LocalDate NOV = LocalDate.of(2026, 11, 1);
  private static final LocalDate DEC = LocalDate.of(2026, 12, 1);
  private static final LocalDate JAN = LocalDate.of(2027, 1, 1);
  private static final LocalDate FEB = LocalDate.of(2027, 2, 1);

  @Test
  @Tag("AC-S2-F15-004-05")
  @Tag("BR-RT-03")
  @Tag("BR-RT-16")
  void paidAndUnpaidInvoicesInAffectedMonthsBlockWithTheirInvoiceList() throws Exception {
    var f = fixture();
    UUID paid = issue(f, f.student, OCT, f.roomA, f.typeX);
    post(f, paid, Kind.RECEIPT, -100);
    UUID unpaid = issue(f, f.student, NOV, f.roomA, f.typeX);

    var check = check(f, change(Set.of(f.roomA), Set.of(), Set.of(), start(OCT), null));

    assertThat(check.allowed()).isFalse();
    assertThat(check.conflicts())
        .extracting(
            ObligationConflict::kind, c -> c.invoiceId().orElseThrow(), c -> c.billingMonth())
        .containsExactly(
            tuple(ConflictKind.ISSUED_INVOICE, paid, OCT),
            tuple(ConflictKind.ISSUED_INVOICE, unpaid, NOV));
    assertThat(check.conflicts())
        .allSatisfy(c -> {
          assertThat(c.studentId()).isEqualTo(f.student);
          assertThat(c.roomId()).contains(f.roomA);
          assertThat(c.roomTypeId()).contains(f.typeX.id());
          assertThat(c.basisRevision()).isEqualTo(basisOf(f, c.invoiceId().orElseThrow()));
        });
    assertThat(check.invoiceIds()).containsExactly(paid, unpaid);
    assertThat(check.latestConflictMonth()).contains(NOV);
    assertThat(check.financeRevision()).isEqualTo(head(f));

    // Only December onwards is free of generated obligations.
    assertThat(check(f, change(Set.of(f.roomA), Set.of(), Set.of(), start(DEC), null)).allowed())
        .isTrue();
  }

  @Test
  @Tag("AC-S2-F15-004-05")
  @Tag("BR-RT-15")
  @Tag("BR-RT-32")
  @Tag("BR-RM-55")
  void aBilledMonthAfterAnUnbilledGapStillBlocks() throws Exception {
    var f = fixture();
    issue(f, f.student, OCT, f.roomA, f.typeX);
    UUID january = issue(f, f.student, JAN, f.roomA, f.typeX); // November and December unbilled

    var open = check(f, change(Set.of(), Set.of(f.typeX.id()), Set.of(), start(NOV), null));
    assertThat(open.allowed()).isFalse();
    assertThat(open.invoiceIds()).containsExactly(january);
    assertThat(open.latestConflictMonth()).contains(JAN);

    // A bounded change ending exactly at January's Vietnam midnight never touches January.
    assertThat(
            check(f, change(Set.of(), Set.of(f.typeX.id()), Set.of(), start(NOV), start(JAN)))
                .allowed())
        .isTrue();
    assertThat(
            check(f, change(Set.of(), Set.of(f.typeX.id()), Set.of(), start(FEB), null)).allowed())
        .isTrue();
  }

  @Test
  @Tag("AC-S2-F15-004-05")
  @Tag("BR-RT-32")
  void effectiveInstantsMapToVietnamMonthsAtLocalMidnight() throws Exception {
    var f = fixture();
    UUID october = issue(f, f.student, OCT, f.roomA, f.typeX);
    Instant lastSecondOfOctober = start(NOV).minusSeconds(1); // 2026-10-31T23:59:59+07:00
    assertThat(lastSecondOfOctober).isEqualTo(Instant.parse("2026-10-31T16:59:59Z"));

    var touching = check(f, change(Set.of(f.roomA), Set.of(), Set.of(), lastSecondOfOctober, null));
    assertThat(touching.invoiceIds()).containsExactly(october);
    // 2026-11-01T00:00+07:00 is still October 31 in UTC, but November in Vietnam.
    assertThat(check(f, change(Set.of(f.roomA), Set.of(), Set.of(), start(NOV), null)).allowed())
        .isTrue();

    assertThat(
            check(f, change(Set.of(f.roomA), Set.of(), Set.of(), start(SEP), start(OCT))).allowed())
        .isTrue();
    assertThat(
            check(
                    f,
                    change(
                        Set.of(f.roomA), Set.of(), Set.of(), start(SEP), start(OCT).plusSeconds(1)))
                .invoiceIds())
        .containsExactly(october);
  }

  @Test
  @Tag("AC-S2-F15-004-05")
  @Tag("BR-RT-32")
  @Tag("BR-RM-55")
  void aRoomTypeChangeAffectsOnlyRoomsBilledUnderThatType() throws Exception {
    var f = fixture();
    UUID other = f.housing.student();
    UUID roomB = issue(f, f.student, NOV, f.roomB, f.typeX);
    UUID roomC = issue(f, other, NOV, f.roomC, f.typeY);

    var type = check(f, change(Set.of(), Set.of(f.typeX.id()), Set.of(), start(OCT), null));
    assertThat(type.invoiceIds()).containsExactly(roomB);
    assertThat(type.conflicts().getFirst().roomId()).contains(f.roomB);
    assertThat(type.conflicts().getFirst().roomTypeId()).contains(f.typeX.id());

    // Room A shares type X but has no line; a change of room A alone is allowed.
    assertThat(check(f, change(Set.of(f.roomA), Set.of(), Set.of(), start(OCT), null)).allowed())
        .isTrue();
    assertThat(
            check(f, change(Set.of(), Set.of(f.typeY.id()), Set.of(), start(OCT), null))
                .invoiceIds())
        .containsExactly(roomC);
    assertThat(check(f, change(Set.of(), Set.of(), Set.of(other), start(OCT), null)).invoiceIds())
        .containsExactly(roomC);
  }

  @Test
  @Tag("AC-S2-F15-004-05")
  @Tag("BR-RT-16")
  void aNoChargeMonthBlocksFailClosedAndAPreviewDoesNot() throws Exception {
    var f = fixture();
    UUID covered = f.housing.student(), elsewhere = f.housing.student();
    UUID noCharge = result(f, covered, NOV, "NO_CHARGE", basis(f.roomA, f.typeX.id(), NOV));
    result(f, elsewhere, NOV, "NO_CHARGE", basis(f.roomC, f.typeY.id(), NOV));
    result(f, f.student, DEC, "PREVIEW", basis(f.roomA, f.typeX.id(), DEC));

    var blocked = check(f, change(Set.of(f.roomA), Set.of(), Set.of(), start(OCT), null));
    assertThat(blocked.allowed()).isFalse();
    assertThat(blocked.conflicts()).hasSize(1);
    var conflict = blocked.conflicts().getFirst();
    assertThat(conflict.kind()).isEqualTo(ConflictKind.NO_CHARGE_RESULT);
    assertThat(conflict.invoiceId()).isEmpty();
    assertThat(conflict.monthResultId()).isEqualTo(noCharge);
    assertThat(conflict.studentId()).isEqualTo(covered);
    assertThat(conflict.billingMonth()).isEqualTo(NOV);
    assertThat(conflict.roomId()).contains(f.roomA);
    assertThat(conflict.roomTypeId()).contains(f.typeX.id());
    assertThat(blocked.invoiceIds()).isEmpty();
    // By type, and by student whatever room the basis names.
    assertThat(
            check(f, change(Set.of(), Set.of(f.typeX.id()), Set.of(), start(OCT), null))
                .conflicts())
        .extracting(ObligationConflict::monthResultId)
        .containsExactly(noCharge);
    assertThat(
            check(f, change(Set.of(), Set.of(), Set.of(elsewhere), start(OCT), null)).conflicts())
        .extracting(ObligationConflict::roomId)
        .containsExactly(Optional.of(f.roomC));
    // A preview is not an obligation.
    assertThat(check(f, change(Set.of(f.roomA), Set.of(), Set.of(), start(DEC), null)).allowed())
        .isTrue();

    // A retained basis that cannot show its rooms blocks any room-scoped change in its month.
    UUID unknown = f.housing.student();
    UUID unreadable = result(f, unknown, DEC, "NO_CHARGE", "{}");
    var failClosed = check(f, change(Set.of(f.roomC), Set.of(), Set.of(), start(DEC), null));
    assertThat(failClosed.conflicts())
        .singleElement()
        .satisfies(c -> {
          assertThat(c.monthResultId()).isEqualTo(unreadable);
          assertThat(c.roomId()).isEmpty();
          assertThat(c.roomTypeId()).isEmpty();
        });
    String badRoom =
        """
        {"version":"F15-SOURCE-ADMISSION-v1","lines":[{"roomId":"not-a-room","roomTypeId":"%s"}]}
        """
            .formatted(f.typeY.id());
    UUID malformed = result(f, f.housing.student(), JAN, "NO_CHARGE", badRoom);
    assertThat(
            check(f, change(Set.of(), Set.of(f.typeX.id()), Set.of(), start(JAN), null))
                .conflicts())
        .extracting(ObligationConflict::monthResultId)
        .containsExactly(malformed);
  }

  @Test
  @Tag("AC-S2-F15-004-05")
  @Tag("BR-RT-16")
  void aNoChargeBasisWithoutLinesCannotProveItsRoomsAndBlocks() throws Exception {
    var f = fixture();
    UUID student = f.housing.student();
    // A valid retained basis of an empty calculation: absent lines are not room non-membership.
    UUID empty =
        result(
            f,
            student,
            NOV,
            "NO_CHARGE",
            """
            {"version":"F15-SOURCE-ADMISSION-v1","sourceFingerprint":"synthetic","sources":{},
             "lines":[],"totalVnd":"0"}
            """);

    for (var scope :
        List.of(
            change(Set.of(f.roomC), Set.of(), Set.of(), start(OCT), null),
            change(Set.of(), Set.of(f.typeY.id()), Set.of(), start(NOV), start(DEC)))) {
      var check = check(f, scope);
      assertThat(check.allowed()).isFalse();
      assertThat(check.conflicts())
          .singleElement()
          .satisfies(c -> {
            assertThat(c.kind()).isEqualTo(ConflictKind.NO_CHARGE_RESULT);
            assertThat(c.monthResultId()).isEqualTo(empty);
            assertThat(c.studentId()).isEqualTo(student);
            assertThat(c.invoiceId()).isEmpty();
            assertThat(c.roomId()).isEmpty();
            assertThat(c.roomTypeId()).isEmpty();
          });
    }
    // Outside its month the result protects nothing.
    assertThat(check(f, change(Set.of(f.roomC), Set.of(), Set.of(), start(DEC), null)).allowed())
        .isTrue();
  }

  @Test
  @Tag("AC-S2-F15-004-05")
  void theCheckJoinsTheCallerTransactionTakesNoLockAndWritesNothing() throws Exception {
    var f = fixture();
    UUID invoice = issue(f, f.student, NOV, f.roomA, f.typeX);
    var scope = change(Set.of(f.roomA), Set.of(), Set.of(), start(OCT), null);

    assertThatIllegalStateException().isThrownBy(() -> f.guard.checkChange(scope));

    // The caller's own uncommitted invoice is visible: the check runs in its transaction.
    f.tx.executeWithoutResult(s -> {
      UUID mine = issueInCurrentTransaction(f, f.student, DEC, f.roomA, f.typeX);
      assertThat(f.guard.checkChange(scope).invoiceIds()).containsExactly(invoice, mine);
      s.setRollbackOnly();
    });

    var before = counts(f);
    try (Connection writer = f.dataSource.getConnection()) {
      writer.setAutoCommit(false);
      try (var s = writer.createStatement()) {
        // A Finance writer mid-transaction holds the fence, the invoice, the result and the guard.
        s.execute("SELECT 1 FROM finance_publication_fence WHERE id=1 FOR UPDATE");
        s.execute("SELECT 1 FROM finance_invoice WHERE id='" + invoice + "' FOR UPDATE");
        s.execute(
            "SELECT 1 FROM finance_month_result WHERE student_account_id='"
                + f.student
                + "' FOR UPDATE");
        s.execute(
            "INSERT INTO finance_student_guard(student_account_id) VALUES ('"
                + f.student
                + "') ON CONFLICT (student_account_id) DO UPDATE"
                + " SET student_account_id=EXCLUDED.student_account_id");
      }
      var read =
          CompletableFuture.supplyAsync(() ->
              f.readOnly.execute(st -> {
                f.jdbc.execute("SET LOCAL lock_timeout = '2s'");
                var answer = f.guard.checkChange(scope);
                // No row lock of this transaction is left behind by the check.
                assertThat(
                        f.jdbc.queryForObject(
                            "SELECT count(*) FROM pg_locks WHERE pid=pg_backend_pid()"
                                + " AND locktype IN ('tuple','transactionid','advisory')",
                            Long.class))
                    .isZero();
                return answer;
              }));
      assertThat(read.get(20, TimeUnit.SECONDS).invoiceIds()).containsExactly(invoice);
      writer.rollback();
    }
    assertThat(counts(f)).isEqualTo(before);
  }

  @Test
  @Tag("AC-S2-F15-004-05")
  @Tag("BR-RT-32")
  void aRecheckInTheCallersTransactionSeesAnIssueCommittedMeanwhile() throws Exception {
    var f = fixture();
    var scope = change(Set.of(f.roomA), Set.of(), Set.of(), start(NOV), null);
    f.tx.executeWithoutResult(s -> {
      var first = f.guard.checkChange(scope);
      assertThat(first.allowed()).isTrue();
      // Another transaction issues November for the room and commits while housing still holds
      // its own locks; (c) means housing re-checks before commit rather than trusting the first.
      UUID late;
      try {
        late =
            CompletableFuture.supplyAsync(() -> issue(f, f.student, NOV, f.roomA, f.typeX))
                .get(20, TimeUnit.SECONDS);
      } catch (Exception e) {
        throw new IllegalStateException(e);
      }
      var recheck = f.guard.checkChange(scope);
      assertThat(recheck.invoiceIds()).containsExactly(late);
      assertThat(recheck.financeRevision()).isGreaterThan(first.financeRevision());
    });
  }

  @Test
  @Tag("AC-S2-F15-004-05")
  @Tag("BR-RT-16")
  void aNoChargeResultWithoutRetainedRoomsIsAttributedThroughResidency() throws Exception {
    var f = fixture();
    UUID nowhere = f.housing.student(), inC = f.housing.student(), unknown = f.housing.student();
    String empty =
        """
        {"version":"F15-SOURCE-ADMISSION-v1","sourceFingerprint":"synthetic","sources":{},
         "lines":[],"totalVnd":"0"}
        """;
    result(f, nowhere, NOV, "NO_CHARGE", empty);
    UUID resultC = result(f, inC, NOV, "NO_CHARGE", "{}");
    f.residency.lived(nowhere); // complete, lived in no room
    f.residency.lived(inC, f.roomC);

    // Room A: neither result rests on it.
    assertThat(check(f, change(Set.of(f.roomA), Set.of(), Set.of(), start(OCT), null)).allowed())
        .isTrue();
    // Room C, by room and by its type Y (from the real housing history).
    assertThat(check(f, change(Set.of(f.roomC), Set.of(), Set.of(), start(OCT), null)).conflicts())
        .singleElement()
        .satisfies(c -> {
          assertThat(c.kind()).isEqualTo(ConflictKind.NO_CHARGE_RESULT);
          assertThat(c.monthResultId()).isEqualTo(resultC);
          assertThat(c.roomId()).contains(f.roomC);
          assertThat(c.roomTypeId()).isEmpty();
        });
    assertThat(
            check(f, change(Set.of(), Set.of(f.typeY.id()), Set.of(), start(OCT), null))
                .conflicts())
        .singleElement()
        .satisfies(c -> {
          assertThat(c.roomId()).contains(f.roomC);
          assertThat(c.roomTypeId()).contains(f.typeY.id());
        });
    assertThat(
            check(f, change(Set.of(), Set.of(f.typeX.id()), Set.of(), start(OCT), null)).allowed())
        .isTrue();

    // Residency that cannot be decided keeps the result fail-closed for any room.
    UUID undecided = result(f, unknown, NOV, "NO_CHARGE", empty);
    assertThat(check(f, change(Set.of(f.roomA), Set.of(), Set.of(), start(OCT), null)).conflicts())
        .singleElement()
        .satisfies(c -> {
          assertThat(c.monthResultId()).isEqualTo(undecided);
          assertThat(c.roomId()).isEmpty();
        });
  }

  @Test
  @Tag("AC-S2-F15-004-05")
  @Tag("BR-RT-16")
  void aBasisWithUnreadableLinesStaysFailClosedWhateverTheResidency() throws Exception {
    var f = fixture();
    UUID malformed = f.housing.student(), otherVersion = f.housing.student();
    UUID bad =
        result(
            f,
            malformed,
            NOV,
            "NO_CHARGE",
            """
            {"version":"F15-SOURCE-ADMISSION-v1","lines":[{"roomId":"not-a-room","roomTypeId":7}]}
            """);
    UUID foreign =
        result(
            f,
            otherVersion,
            DEC,
            "NO_CHARGE",
            """
            {"version":"F15-SOURCE-ADMISSION-v0","lines":[{"room":"somewhere"}]}
            """);
    // Both students provably lived in no room, yet a line the guard cannot read still blocks.
    f.residency.lived(malformed);
    f.residency.lived(otherVersion);

    for (var scope :
        List.of(
            change(Set.of(f.roomA), Set.of(), Set.of(), start(OCT), null),
            change(Set.of(), Set.of(f.typeX.id()), Set.of(), start(OCT), null))) {
      assertThat(check(f, scope).conflicts())
          .extracting(ObligationConflict::monthResultId, ObligationConflict::roomId)
          .containsExactly(tuple(bad, Optional.empty()), tuple(foreign, Optional.empty()));
    }
  }

  @Test
  @Tag("AC-S2-F15-004-05")
  @Tag("BR-RT-16")
  void aMonthThatHasNotStartedHasNoResidencyAndBlocksNoRoom() throws Exception {
    var f = fixture();
    LocalDate july = LocalDate.of(2027, 7, 1); // after the fixture's clock
    result(f, f.housing.student(), july, "NO_CHARGE", "{}");
    assertThat(check(f, change(Set.of(f.roomA), Set.of(), Set.of(), start(july), null)).allowed())
        .isTrue();
  }

  private record Fixture(
      DriverManagerDataSource dataSource,
      JdbcTemplate jdbc,
      TransactionTemplate tx,
      TransactionTemplate readOnly,
      HousingFixtures housing,
      UUID student,
      UUID roomA,
      UUID roomB,
      UUID roomC,
      HousingFixtures.Type typeX,
      HousingFixtures.Type typeY,
      PublicationWriteRepositoryAdapter publisher,
      Residency residency,
      GeneratedObligationGuard guard) {}

  /**
   * A residency double (C-09): by default every student's facts are incomplete, so a NO_CHARGE
   * result without retained rooms stays fail-closed; {@link #lived} makes a student's month
   * complete, in the given rooms.
   */
  private static final class Residency implements ResidencyFactsPort {
    private final Map<UUID, Set<UUID>> complete = new HashMap<>();

    void lived(UUID student, UUID... rooms) {
      complete.put(student, Set.of(rooms));
    }

    @Override
    public ResidencyFactsBatch readFacts(
        Set<UUID> students, Instant from, Instant to, Map<UUID, String> expected) {
      var facts = new ArrayList<ResidencySegment>();
      var coverage = new HashMap<UUID, Coverage>();
      var revisions = new HashMap<UUID, String>();
      for (UUID student : students) {
        var rooms = complete.get(student);
        coverage.put(
            student,
            rooms == null
                ? new Coverage(false, Set.of(Coverage.SourceProblem.UNAVAILABLE), from, to)
                : new Coverage(true, Set.of(), from, to));
        for (UUID room : rooms == null ? Set.<UUID>of() : rooms) {
          UUID stay = UUID.randomUUID();
          facts.add(
              new ResidencySegment(
                  student, stay, room, from, to, "CheckedIn", false, from, "1", "synthetic"));
          revisions.put(stay, "1");
        }
      }
      return new ResidencyFactsBatch(facts, coverage, revisions);
    }
  }

  private Fixture fixture() throws Exception {
    var ds =
        new DriverManagerDataSource(
            FinanceSchemaFixtureSupport.database(),
            SharedPostgres.CONTAINER.getUsername(),
            SharedPostgres.CONTAINER.getPassword());
    var jdbc = new JdbcTemplate(ds);
    var manager = new DataSourceTransactionManager(ds);
    var readOnly = new TransactionTemplate(manager);
    readOnly.setReadOnly(true);
    var housing = new HousingFixtures(jdbc);
    var opened = LocalDate.of(2026, 1, 1);
    var x = housing.roomType(2, opened);
    var y = housing.roomType(4, opened);
    UUID building = housing.building(1);
    var named = new NamedParameterJdbcTemplate(jdbc);
    var residency = new Residency();
    // Every month of these tests has ended; the housing history is the real FC-6 reader.
    var clock = Clock.fixed(Instant.parse("2027-06-01T00:00:00Z"), ZoneOffset.UTC);
    var history =
        new EffectiveHousingFactsAdapter(
            new ReadRoomRentHistoryHandler(
                new RoomRentHistoryReadRepositoryAdapter(named), new BusinessCalendar(clock)));
    return new Fixture(
        ds,
        jdbc,
        new TransactionTemplate(manager),
        readOnly,
        housing,
        housing.student(),
        housing.room(building, "1", x, opened),
        housing.room(building, "1", x, opened),
        housing.room(building, "1", y, opened),
        x,
        y,
        new PublicationWriteRepositoryAdapter(named),
        residency,
        new ReadGeneratedObligationHandler(
            new GeneratedObligationReadRepositoryAdapter(named), residency, history, clock));
  }

  private static Instant start(LocalDate month) {
    return month.atStartOfDay().toInstant(VN);
  }

  private static ObligationChange change(
      Set<UUID> rooms, Set<UUID> types, Set<UUID> students, Instant from, Instant to) {
    return new ObligationChange(rooms, types, students, from, Optional.ofNullable(to), "RENT_RATE");
  }

  private static ObligationCheck check(Fixture f, ObligationChange change) {
    return f.tx.execute(s -> f.guard.checkChange(change));
  }

  private static String basis(UUID room, UUID type, LocalDate month) {
    return """
    {"version":"F15-SOURCE-ADMISSION-v1","sourceFingerprint":"synthetic","sources":{},
     "lines":[{"roomId":"%s","roomTypeId":"%s","serviceMonth":"%s","kind":"RENT"}],
     "totalVnd":"0"}
    """
        .formatted(room, type, month);
  }

  /** A committed month result without an invoice, written as the schema stores one. */
  private static UUID result(Fixture f, UUID student, LocalDate month, String state, String basis) {
    return f.tx.execute(s -> {
      UUID result = UUID.randomUUID(), revision = UUID.randomUUID();
      f.jdbc.update(
          "INSERT INTO finance_month_result(id,student_account_id,billing_month,revision,state,current_revision_id) VALUES (?,?,?,1,?,?)",
          result,
          student,
          month,
          state,
          revision);
      f.jdbc.update(
          "INSERT INTO finance_month_result_revision(id,result_id,revision,state,basis_json,source_coverage_json,recorded_at,actor_id) VALUES (?,?,1,?,CAST(? AS jsonb),'{}',?,?)",
          revision,
          result,
          state,
          basis,
          Timestamp.from(ISSUE),
          f.student);
      return result;
    });
  }

  private static UUID issue(
      Fixture f, UUID student, LocalDate month, UUID room, HousingFixtures.Type type) {
    return f.tx.execute(s -> issueInCurrentTransaction(f, student, month, room, type));
  }

  /** An issued, unpaid original invoice with rent and water lines of one room, and its posting. */
  private static UUID issueInCurrentTransaction(
      Fixture f, UUID student, LocalDate month, UUID room, HousingFixtures.Type type) {
    long next =
        f.jdbc.queryForObject(
            "SELECT ledger_revision+1 FROM finance_publication_fence WHERE id=1", Long.class);
    UUID result = UUID.randomUUID(), revision = UUID.randomUUID(), invoice = UUID.randomUUID();
    f.jdbc.update(
        "INSERT INTO finance_month_result(id,student_account_id,billing_month,revision,state,current_revision_id) VALUES (?,?,?,1,'ISSUED',?)",
        result,
        student,
        month,
        revision);
    f.jdbc.update(
        "INSERT INTO finance_month_result_revision(id,result_id,revision,state,basis_json,source_coverage_json,recorded_at,actor_id) VALUES (?,?,1,'ISSUED','{}','{}',?,?)",
        revision,
        result,
        Timestamp.from(ISSUE),
        f.student);
    f.jdbc.update(
        "INSERT INTO finance_invoice(id,month_result_id,reference,issued_at,due_date,original_total,basis_revision,issued_ledger_revision) VALUES (?,?,?,?,?,100,?,?)",
        invoice,
        result,
        invoice.toString(),
        Timestamp.from(ISSUE),
        DUE,
        revision,
        next);
    f.jdbc.update(
        "INSERT INTO finance_invoice_line(id,invoice_id,room_id,room_type_id,service_month,kind,nights,month_days,quantity,exact_basis,rounded_amount,rounding_rule_version,assignment_revision,rent_revision,basis_refs_json) VALUES (?,?,?,?,?,'RENT',1,?,1,'{}',60,'v1','synthetic-residency-revision','synthetic-rent-revision','{}')",
        UUID.randomUUID(),
        invoice,
        room,
        type.id(),
        month,
        month.lengthOfMonth());
    f.jdbc.update(
        "INSERT INTO finance_invoice_line(id,invoice_id,room_id,room_type_id,service_month,kind,nights,month_days,quantity,exact_basis,rounded_amount,rounding_rule_version,assignment_revision,reading_revision,tariff_revision,basis_refs_json) VALUES (?,?,?,?,?,'WATER',1,?,1,'{}',40,'v1','synthetic-residency-revision','synthetic-reading-revision','synthetic-tariff-revision','{}')",
        UUID.randomUUID(),
        invoice,
        room,
        type.id(),
        month,
        month.lengthOfMonth());
    lock(f, invoice);
    f.publisher.publish(
        List.of(posting(f, invoice, Kind.ORIGINAL, 100, invoice)), List.of(), ISSUE);
    return invoice;
  }

  private static void lock(Fixture f, UUID invoice) {
    f.jdbc.queryForList("SELECT id FROM user_account WHERE id=? FOR KEY SHARE", f.student);
    f.jdbc.queryForList("SELECT id FROM finance_invoice WHERE id=? FOR UPDATE", invoice);
  }

  private static Posting posting(Fixture f, UUID invoice, Kind kind, long amount, UUID source) {
    return new Posting(
        UUID.randomUUID(), invoice, kind, BigInteger.valueOf(amount), source, f.student);
  }

  /** A synthetic already-posted receipt that settles the invoice. */
  private static void post(Fixture f, UUID invoice, Kind kind, long amount) {
    f.tx.executeWithoutResult(s -> {
      lock(f, invoice);
      f.publisher.publish(
          List.of(posting(f, invoice, kind, amount, UUID.randomUUID())),
          List.of(),
          ISSUE.plusSeconds(60));
      PaymentActionTestRows.mirrorLedger(f.jdbc, invoice);
    });
  }

  private static String basisOf(Fixture f, UUID invoice) {
    return f.jdbc.queryForObject(
        "SELECT basis_revision::text FROM finance_invoice WHERE id=?", String.class, invoice);
  }

  private static long head(Fixture f) {
    return f.jdbc.queryForObject(
        "SELECT ledger_revision FROM finance_publication_fence WHERE id=1", Long.class);
  }

  private static List<Long> counts(Fixture f) {
    var out = new ArrayList<Long>();
    for (var table :
        List.of(
            "finance_ledger_event",
            "finance_outcome",
            "finance_month_result",
            "finance_month_result_revision",
            "finance_invoice",
            "finance_invoice_line",
            "finance_student_guard"))
      out.add(f.jdbc.queryForObject("SELECT count(*) FROM " + table, Long.class));
    out.add(head(f));
    return out;
  }
}
