package vn.edu.hust.dmhust.modules.finance.application.billing;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

import java.math.BigInteger;
import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.*;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import vn.edu.hust.dmhust.modules.finance.contract.*;
import vn.edu.hust.dmhust.modules.finance.contract.Coverage.SourceProblem;
import vn.edu.hust.dmhust.modules.finance.domain.Meter;

/** Pure behaviour over stand-in C-09 / FC-6 answers; the PostgreSQL proof is the IT. */
class ManageMonthlyChargeAdmissionHandlerTest {
  private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");
  private static final LocalDate MONTH = LocalDate.of(2027, 3, 1);
  private static final Instant FROM = MONTH.atStartOfDay(VN).toInstant();
  private static final Instant END = MONTH.plusMonths(1).atStartOfDay(VN).toInstant();
  private static final Instant AT = END.plusSeconds(3600);
  private final JsonMapper json = JsonMapper.builder().build();
  private final UUID student = UUID.randomUUID();
  private final UUID stay = UUID.randomUUID();
  private final UUID room = UUID.randomUUID();
  private final UUID type = UUID.randomUUID();
  private final String housingRows =
      "room_type_association:" + UUID.randomUUID() + ";room_type_rent_price:" + UUID.randomUUID();
  private final FinanceBillingGuard guards = mock(FinanceBillingGuard.class);
  private final List<String> events = new ArrayList<>();
  private final AtomicReference<String> stayRevision = new AtomicReference<>("7");
  private final AtomicReference<String> roomRevision = new AtomicReference<>("housing-v1:a");
  private final AtomicReference<String> status = new AtomicReference<>("CheckedIn");
  private final AtomicInteger housingReads = new AtomicInteger();

  private final ResidencyFactsPort residency =
      (students, from, to, expected) -> {
        events.add("residency");
        var segment =
            new ResidencySegment(
                student,
                stay,
                room,
                FROM,
                END,
                status.get(),
                "Allocated".equals(status.get()),
                FROM,
                stayRevision.get(),
                "ROOM_ASSIGNMENT:" + UUID.randomUUID());
        return new ResidencyFactsBatch(
            List.of(segment),
            Map.of(student, new Coverage(true, Set.of(), from, to)),
            Map.of(stay, stayRevision.get()));
      };

  private final EffectiveHousingFactsPort housing =
      (rooms, from, to, expected) -> {
        events.add("housing");
        housingReads.incrementAndGet();
        var revision = roomRevision.get();
        var problems =
            expected.containsKey(room) && !expected.get(room).equals(revision)
                ? Set.of(SourceProblem.REVISION_MISMATCH)
                : Set.<SourceProblem>of();
        return new HousingFactsBatch(
            List.of(
                new RentSegment(
                    room,
                    type,
                    from,
                    to,
                    BigInteger.valueOf(3_100_000),
                    from,
                    revision,
                    housingRows)),
            Map.of(room, new Coverage(problems.isEmpty(), problems, from, to)),
            Map.of(room, revision));
      };

  private ManageMonthlyChargeAdmissionHandler handler(
      ManageMonthlyChargeAdmissionHandler.RoomUtility utility) {
    doAnswer(inv -> events.add("guard")).when(guards).lock(any());
    return new ManageMonthlyChargeAdmissionHandler(
        Clock.fixed(AT, ZoneOffset.UTC),
        guards,
        new ReadMonthlyRentHandler(residency, housing),
        housing,
        utility,
        json);
  }

  private static final ManageMonthlyChargeAdmissionHandler.RoomUtility NONE =
      (s, m, r, t, n, u, at) ->
          new ManageMonthlyChargeAdmissionHandler.Share(List.of(), null, Set.of());

  private MonthlyChargeAdmission.Calculation admit(ManageMonthlyChargeAdmissionHandler handler) {
    return handler.admit(MONTH, Set.of(student), Set.of(student)).getFirst();
  }

  private JsonNode tree(String text) {
    return json.readTree(text);
  }

  @Test
  @Tag("AC-S2-F15-006-04")
  void theGuardsComeBeforeAnySourceAndTheScopeAndMonthAreChecked() {
    var handler = handler(NONE);
    var calculation = admit(handler);
    assertThat(events).first().isEqualTo("guard");
    assertThat(events).containsSubsequence("guard", "residency", "housing");
    assertThat(calculation.calculatedAt()).isEqualTo(AT);
    assertThatIllegalArgumentException()
        .as("a pending student outside the guarded selection")
        .isThrownBy(() -> handler.admit(MONTH, Set.of(student), Set.of(UUID.randomUUID())));
    var early =
        new ManageMonthlyChargeAdmissionHandler(
            Clock.fixed(END.minusSeconds(1), ZoneOffset.UTC),
            guards,
            new ReadMonthlyRentHandler(residency, housing),
            housing,
            NONE,
            json);
    assertThatIllegalArgumentException()
        .isThrownBy(() -> early.admit(MONTH, Set.of(student), Set.of(student)));
  }

  @Test
  @Tag("AC-S2-F15-004-04")
  @Tag("AC-S2-F15-005-03")
  @Tag("AC-S2-F15-006-02")
  void theFingerprintIgnoresNewLineIdsButFollowsEveryRetainedRevision() {
    var handler = handler(NONE);
    var basis = new MonthlyChargeBasis(json);
    var first = admit(handler);
    var second = admit(handler);
    assertThat(first.lines().getFirst().id()).isNotEqualTo(second.lines().getFirst().id());
    assertThat(basis.evaluate(first).fingerprint()).isEqualTo(basis.evaluate(second).fingerprint());
    assertThat(first.lines())
        .singleElement()
        .satisfies(l -> {
          assertThat(l.roundedAmount()).isEqualTo(BigInteger.valueOf(3_100_000));
          assertThat(l.rentRevision()).isEqualTo("housing-v1:a");
          assertThat(new InvoiceLineBasisDecoder(json).decode(l))
              .isInstanceOf(InvoiceLineBasisDecoder.Available.class);
        });

    stayRevision.set("8");
    assertThat(basis.evaluate(admit(handler)).fingerprint())
        .as("a residency correction")
        .isNotEqualTo(basis.evaluate(first).fingerprint());
    stayRevision.set("7");
    roomRevision.set("housing-v1:b");
    assertThat(basis.evaluate(admit(handler)).fingerprint())
        .as("a housing change")
        .isNotEqualTo(basis.evaluate(first).fingerprint());
  }

  @Test
  @Tag("AC-S2-F15-004-03")
  @Tag("AC-S2-F15-005-03")
  void aHeldOnlyMonthIsCompleteWithoutLinesAndAnUnknownStateIsIncomplete() {
    var handler = handler(NONE);
    status.set("Allocated");
    var held = admit(handler);
    assertThat(held.lines()).isEmpty();
    assertThat(tree(held.coverageJson()).get("complete").booleanValue()).isTrue();
    assertThat(housingReads).hasValue(0);

    status.set("Departed");
    var unknown = admit(handler);
    assertThat(unknown.lines()).isEmpty();
    var coverage = tree(unknown.coverageJson());
    assertThat(coverage.get("complete").booleanValue()).isFalse();
    assertThat(coverage.get("reasons"))
        .extracting(JsonNode::stringValue)
        .containsExactly("INCONSISTENT");
    assertThat(new MonthlyChargeBasis(json).evaluate(unknown).complete()).isFalse();
  }

  @Test
  @Tag("AC-S2-F15-005-03")
  void withoutARosterEveryBilledRoomIsIncompleteAndForeignLinesAreRefused() {
    var calculation =
        admit(handler(ManageMonthlyChargeAdmissionHandler.FULL_ROOM_ROSTER_UNAVAILABLE));
    var coverage = tree(calculation.coverageJson());
    assertThat(coverage.get("complete").booleanValue()).isFalse();
    assertThat(coverage.get("reasons"))
        .extracting(JsonNode::stringValue)
        .containsExactly("UNAVAILABLE");
    assertThat(tree(calculation.sourceBasisJson()).get("utility"))
        .extracting(u -> u.get("utility").stringValue())
        .containsExactly("ELECTRICITY", "WATER");

    var rent = admit(handler(NONE)).lines().getFirst();
    ManageMonthlyChargeAdmissionHandler.RoomUtility foreign =
        (s, m, r, t, n, u, at) ->
            new ManageMonthlyChargeAdmissionHandler.Share(List.of(rent), null, Set.of());
    assertThatIllegalStateException().isThrownBy(() -> admit(handler(foreign)));
    assertThatIllegalArgumentException()
        .as("a gap carries reasons and no line")
        .isThrownBy(() ->
            new ManageMonthlyChargeAdmissionHandler.Share(
                List.of(rent), "X", Set.of(SourceProblem.UNAVAILABLE)));
  }

  @Test
  @Tag("AC-S2-F15-004-05")
  @Tag("BR-RT-03")
  void theRecheckRereadsTheRetainedHousingRevisions() {
    var handler = handler(NONE);
    var calculation = admit(handler);
    int reads = housingReads.get();
    handler.recheck(MONTH, List.of(calculation));
    assertThat(housingReads).hasValue(reads + 1);

    roomRevision.set("housing-v1:changed");
    assertThatIllegalStateException()
        .isThrownBy(() -> handler.recheck(MONTH, List.of(calculation)))
        .withMessageContaining("Effective housing changed");

    status.set("Allocated");
    var noCharge = admit(handler);
    reads = housingReads.get();
    handler.recheck(MONTH, List.of(noCharge));
    assertThat(housingReads).as("no billed room, nothing to re-read").hasValue(reads);
    assertThatIllegalArgumentException()
        .isThrownBy(() -> handler.recheck(MONTH.plusMonths(1), List.of(noCharge)));
  }

  @Test
  @Tag("AC-S2-F15-005-03")
  @Tag("AC-S2-F15-006-04")
  void theRosterRevisionIsRetainedAndRecheckedAtTheEndOfAdmissionAndBeforeWriting() {
    var roster = new AtomicReference<>("room-roster-v1:a");
    var rechecks = new ArrayList<Map<UUID, String>>();
    var utility =
        new ManageMonthlyChargeAdmissionHandler.RoomUtility() {
          @Override
          public ManageMonthlyChargeAdmissionHandler.Share share(
              UUID s, YearMonth m, UUID r, UUID t, int n, Meter.Utility u, Instant at) {
            events.add("roster");
            return new ManageMonthlyChargeAdmissionHandler.Share(
                List.of(), null, Set.of(), "room-roster-v1:a");
          }

          @Override
          public void recheck(YearMonth m, Map<UUID, String> revisions) {
            events.add("roster-recheck");
            rechecks.add(revisions);
            if (!revisions.get(room).equals(roster.get()))
              throw new MonthlyChargeAdmission.SourceChanged(
                  MonthlyChargeAdmission.SourceChanged.Source.RESIDENCY_ROSTER, "changed");
          }
        };
    var handler = handler(utility);
    var calculation = admit(handler);
    verify(guards).lock(Set.of(student));
    assertThat(events).containsSubsequence("guard", "roster", "roster-recheck");
    assertThat(rechecks).containsExactly(Map.of(room, "room-roster-v1:a"));
    assertThat(tree(calculation.sourceBasisJson()).get("utility"))
        .allSatisfy(u -> assertThat(u.get("rosterRevision").stringValue()).isEqualTo(roster.get()));

    handler.recheck(MONTH, List.of(calculation));
    assertThat(rechecks).hasSize(2);
    roster.set("room-roster-v1:b");
    assertThatThrownBy(() -> handler.recheck(MONTH, List.of(calculation)))
        .isInstanceOf(MonthlyChargeAdmission.SourceChanged.class);
    assertThatThrownBy(() -> admit(handler))
        .as("a roster that moved while the admission ran")
        .isInstanceOf(MonthlyChargeAdmission.SourceChanged.class);
    assertThatThrownBy(() -> handler(NONE).recheck(MONTH, List.of(calculation)))
        .as("a retained roster with no producer to recheck it is refused")
        .isInstanceOf(MonthlyChargeAdmission.SourceChanged.class);
  }

  private static ResidencySegment lived(UUID student, UUID stay, UUID room) {
    return new ResidencySegment(
        student, stay, room, FROM, END, "CheckedIn", false, FROM, "7", "ROOM_ASSIGNMENT:x");
  }

  /** Two students in two rooms and one who did not live here, over sources that count each read. */
  private void readsPerSelection(Map<UUID, UUID> instantStays, int expectedResidencyReads) {
    var ids = List.of(new UUID(0, 1), new UUID(0, 2), new UUID(0, 3));
    var rooms = List.of(new UUID(1, 1), new UUID(1, 2));
    var stays = List.of(new UUID(2, 1), new UUID(2, 2));
    var facts =
        List.of(
            lived(ids.get(0), stays.get(0), rooms.get(0)),
            lived(ids.get(1), stays.get(1), rooms.get(1)));
    var residencyReads = new AtomicInteger();
    ResidencyFactsPort counted =
        (students, from, to, expected) -> {
          residencyReads.incrementAndGet();
          var own = facts.stream().filter(s -> students.contains(s.studentId())).toList();
          var coverage = new HashMap<UUID, Coverage>();
          var revisions = new HashMap<UUID, String>();
          for (var id : students) coverage.put(id, new Coverage(true, Set.of(), from, to));
          for (var s : own) revisions.put(s.stayId(), s.revision());
          instantStays.forEach((stay, owner) -> {
            if (students.contains(owner)) revisions.put(stay, "2");
          });
          return new ResidencyFactsBatch(own, coverage, revisions);
        };
    var roomReads = new ArrayList<Set<UUID>>();
    EffectiveHousingFactsPort priced =
        (asked, from, to, expected) -> {
          roomReads.add(asked);
          var rates = new ArrayList<RentSegment>();
          var coverage = new HashMap<UUID, Coverage>();
          var revisions = new HashMap<UUID, String>();
          for (var id : asked) {
            var rent = BigInteger.valueOf(id.equals(rooms.get(0)) ? 3_100_000 : 6_200_000);
            rates.add(
                new RentSegment(id, type, from, to, rent, from, "housing:" + id, housingRows));
            coverage.put(id, new Coverage(true, Set.of(), from, to));
            revisions.put(id, "housing:" + id);
          }
          return new HousingFactsBatch(rates, coverage, revisions);
        };
    var scopes = new ArrayList<Set<UUID>>();
    var utility =
        new ManageMonthlyChargeAdmissionHandler.RoomUtility() {
          @Override
          public ManageMonthlyChargeAdmissionHandler.Share share(
              UUID s, YearMonth m, UUID r, UUID t, int n, Meter.Utility u, Instant at) {
            return NONE.share(s, m, r, t, n, u, at);
          }

          @Override
          public ManageMonthlyChargeAdmissionHandler.RoomUtility scoped(
              YearMonth m, Set<UUID> roomIds) {
            scopes.add(Set.copyOf(roomIds));
            return this;
          }
        };
    var selection =
        new ManageMonthlyChargeAdmissionHandler(
                Clock.fixed(AT, ZoneOffset.UTC),
                guards,
                new ReadMonthlyRentHandler(counted, priced),
                priced,
                utility,
                json)
            .admit(MONTH, Set.copyOf(ids), Set.copyOf(ids));

    assertThat(residencyReads).hasValue(expectedResidencyReads);
    assertThat(roomReads).containsExactly(Set.copyOf(rooms));
    assertThat(scopes).containsExactly(Set.copyOf(rooms));
    assertThat(selection)
        .extracting(MonthlyChargeAdmission.Calculation::studentId)
        .containsExactlyElementsOf(ids);
    for (int i = 0; i < ids.size(); i++) {
      var id = ids.get(i);
      var source = tree(selection.get(i).sourceBasisJson());
      var ownStays = new ArrayList<String>();
      if (i < 2) ownStays.add(stays.get(i).toString());
      instantStays.forEach((stay, owner) -> {
        if (owner.equals(id)) ownStays.add(stay.toString());
      });
      assertThat(source.get("residency").get("stays"))
          .as("the stays of student %s", i)
          .extracting(s -> s.get("stayId").stringValue())
          .containsExactlyInAnyOrderElementsOf(ownStays);
      assertThat(source.get("housing").get("rooms"))
          .extracting(r -> r.get("roomId").stringValue())
          .containsExactlyElementsOf(i < 2 ? List.of(rooms.get(i).toString()) : List.of());
      assertThat(selection.get(i).lines())
          .extracting(l -> l.roundedAmount().longValue())
          .containsExactlyElementsOf(
              i == 0 ? List.of(3_100_000L) : i == 1 ? List.of(6_200_000L) : List.of());
    }
  }

  @Test
  @Tag("AC-S2-F15-004-02")
  @Tag("AC-S2-F15-004-04")
  void aSelectionReadsEachSourceOnceAndEachStudentKeepsOnlyItsOwnFacts() {
    readsPerSelection(Map.of(), 1);
  }

  @Test
  @Tag("AC-S2-F15-004-04")
  void aStayThatBeganAndEndedAtOneInstantStaysInItsStudentsBasis() {
    // The joint answer names the stay's revision but no owner, so each student is read again.
    readsPerSelection(Map.of(new UUID(2, 9), new UUID(0, 3)), 4);
    readsPerSelection(Map.of(new UUID(2, 9), new UUID(0, 1)), 4);
  }
}
