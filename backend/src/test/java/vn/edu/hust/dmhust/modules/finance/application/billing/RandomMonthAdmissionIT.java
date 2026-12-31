package vn.edu.hust.dmhust.modules.finance.application.billing;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import vn.edu.hust.dmhust.modules.accommodation.support.ResidencyIT;
import vn.edu.hust.dmhust.modules.finance.domain.BillingIssueRecord;
import vn.edu.hust.dmhust.modules.finance.domain.FinanceEvidence;
import vn.edu.hust.dmhust.modules.finance.domain.Meter;
import vn.edu.hust.dmhust.modules.finance.domain.MeterAssignmentPolicy;
import vn.edu.hust.dmhust.modules.finance.domain.MeterReadingPolicy;
import vn.edu.hust.dmhust.modules.finance.domain.UtilityTariff;
import vn.edu.hust.dmhust.modules.finance.domain.repository.write.ReadingWriteRepository.AcceptedReading;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.EvidenceWriteRepositoryAdapter;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.MeterAssignmentWriteRepositoryAdapter;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.MeterWriteRepositoryAdapter;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.ReadingWriteRepositoryAdapter;
import vn.edu.hust.dmhust.modules.finance.infrastructure.persistence.adapter.TariffWriteRepositoryAdapter;

/**
 * Random months with a fixed seed. An admission reads the sources of its whole selection together;
 * whatever the month looks like, each student must get what admitting that student alone gives, and
 * the residents of a room must pay its charge exactly once. The rooms share residents (arrivals,
 * moves at any instant, held places, visits), have one to three meters in the month and sometimes
 * lack a reading or a tariff or change their price.
 */
class RandomMonthAdmissionIT extends ResidencyIT {
  private static final long SEED = 20270301L;
  private static final int MONTHS = 5;
  private static final int ROOMS = 6;
  private static final int STUDENTS = 16;
  private static final LocalDate MAR_1 = LocalDate.of(2027, 3, 1);
  private static final Instant OPEN = hanoi(MAR_1, 0);
  private static final Instant CLOSE = hanoi(LocalDate.of(2027, 4, 1), 0);

  @Autowired private MonthlyChargeAdmission admission;
  @Autowired private ObjectMapper mapper;

  private NamedParameterJdbcTemplate named;
  private UUID evidence;

  @Test
  @Tag("AC-S2-F15-004-02")
  @Tag("AC-S2-F15-005-01")
  @Tag("AC-S2-F15-005-03")
  void everyStudentOfARandomMonthGetsTheBasisOfItsOwnAdmissionAndEachRoomIsPaidOnce() {
    named = new NamedParameterJdbcTemplate(jdbc);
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
    clock.set(CLOSE.plusSeconds(7200));
    var seen = new TreeSet<String>();
    for (int i = 0; i < MONTHS; i++) {
      var random = new Random(SEED + i);
      var rooms = new ArrayList<UUID>();
      for (int r = 0; r < ROOMS; r++) rooms.add(room(4));
      for (var room : rooms)
        for (var utility : Meter.Utility.values()) meters(random, room, utility);
      var students = new ArrayList<UUID>();
      for (int s = 0; s < STUDENTS; s++) {
        var student = studying();
        students.add(student);
        stays(random, student, rooms);
      }

      var all = admit(new HashSet<>(students));
      var alone = new HashMap<UUID, String>();
      for (var student : students) alone.put(student, content(admit(Set.of(student)).getFirst()));
      sameAsAlone(i, all, alone);
      var some = students.stream().filter(s -> random.nextInt(10) < 6).collect(Collectors.toSet());
      if (!some.isEmpty()) sameAsAlone(i, admit(some), alone);
      paidOnce(i, all);
      for (var calculation : all) kinds(calculation, seen);
    }
    // The seed must keep reaching the interesting months, or this test proves little.
    assertThat(seen)
        .contains("complete", "nothing to pay", "ROOM_UTILITY_SOURCES", "MULTI_TARIFF_ROOM_PRICING")
        .contains("several rooms");
  }

  private void sameAsAlone(
      int month, List<MonthlyChargeAdmission.Calculation> together, Map<UUID, String> alone) {
    for (var calculation : together)
      assertThat(content(calculation))
          .as("month %d, student %s", month, calculation.studentId())
          .isEqualTo(alone.get(calculation.studentId()));
  }

  /** Every resident is selected, so a priced room utility is paid in full: no more and no less. */
  private void paidOnce(int month, List<MonthlyChargeAdmission.Calculation> all) {
    var paid = new HashMap<List<Object>, BigInteger>();
    var charged = new HashMap<List<Object>, BigInteger>();
    var nights = new HashMap<List<Object>, Integer>();
    var roomNights = new HashMap<List<Object>, Integer>();
    for (var calculation : all)
      for (var line : calculation.lines()) {
        if (line.kind() == BillingIssueRecord.Kind.RENT) continue;
        List<Object> key = List.of(line.roomId(), line.kind());
        var basis = mapper.readTree(line.exactBasisJson()).get("calculation");
        paid.merge(key, line.roundedAmount(), BigInteger::add);
        nights.merge(key, line.nights(), Integer::sum);
        charged.put(key, new BigInteger(basis.get("roundedRoomChargeVnd").stringValue()));
        roomNights.put(key, basis.get("roomBillableNights").intValue());
      }
    assertThat(paid).as("month %d: paid", month).isNotEmpty().isEqualTo(charged);
    assertThat(nights).as("month %d: nights", month).isEqualTo(roomNights);
  }

  private void kinds(MonthlyChargeAdmission.Calculation calculation, Set<String> seen) {
    if (mapper.readTree(calculation.coverageJson()).get("complete").booleanValue())
      seen.add(calculation.lines().isEmpty() ? "nothing to pay" : "complete");
    if (calculation.lines().stream().map(BillingIssueRecord.Line::roomId).distinct().count() > 1)
      seen.add("several rooms");
    var utilities = mapper.readTree(calculation.sourceBasisJson()).get("utility");
    if (utilities != null)
      for (JsonNode utility : utilities)
        if (utility.path("gap").isString()) seen.add(utility.get("gap").stringValue());
  }

  private List<MonthlyChargeAdmission.Calculation> admit(Set<UUID> students) {
    return new TransactionTemplate(transactions)
        .execute(s -> {
          jdbc.queryForList("SELECT id FROM user_account WHERE id=? FOR SHARE", staff);
          for (var id : students.stream().sorted().toList())
            jdbc.queryForList(
                "SELECT account_id FROM student WHERE account_id=? FOR KEY SHARE", id);
          return admission.admit(MAR_1, students, students);
        });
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

  /** Any second of March, a midnight, or the last second before one. */
  private static Instant moment(Random random) {
    var midnight = hanoi(MAR_1.plusDays(1 + random.nextInt(30)), 0);
    return switch (random.nextInt(4)) {
      case 0 -> midnight;
      case 1 -> midnight.minusSeconds(1);
      default -> OPEN.plusSeconds(1 + random.nextInt(30 * 86_400));
    };
  }

  private void stays(Random random, UUID student, List<UUID> rooms) {
    if (random.nextInt(8) == 0) return; // never lived here
    var times = new TreeSet<Instant>();
    times.add(random.nextInt(4) == 0 ? moment(random) : OPEN.minus(Duration.ofDays(20)));
    for (int moves = random.nextInt(3); moves > 0; moves--) times.add(moment(random));
    var at = new ArrayList<>(times);
    var left = random.nextInt(4) == 0 ? at.getLast().plusSeconds(random.nextInt(400_000)) : null;
    var stay = stay(student, at.getFirst(), left);
    for (int i = 0; i < at.size(); i++) {
      var until = i + 1 < at.size() ? at.get(i + 1) : left;
      var held = i == 0 && random.nextInt(4) == 0 ? Duration.ofDays(3) : Duration.ZERO;
      var room = rooms.get(random.nextInt(rooms.size()));
      assignment(student, room, stay, at.get(i).minus(held), at.get(i), until);
    }
    if (left != null && random.nextInt(2) == 0) { // back for a visit, perhaps of no length at all
      var again = left.plusSeconds(3600);
      var gone = again.plusSeconds(random.nextInt(2) * 5000L);
      var room = rooms.get(random.nextInt(rooms.size()));
      assignment(student, room, stay(student, again, gone), again, again, gone);
    }
  }

  private UUID stay(UUID student, Instant from, Instant to) {
    var id = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO residency_stay(id,student_account_id,status,revision,opened_at,closed_at,"
            + "created_at,updated_at) VALUES (?,?,?,1,?,?,?,?)",
        id,
        student,
        to == null ? "OPEN" : "CLOSED",
        Timestamp.from(from),
        to == null ? null : Timestamp.from(to),
        Timestamp.from(from),
        Timestamp.from(from));
    return id;
  }

  private void assignment(
      UUID student, UUID room, UUID stay, Instant held, Instant from, Instant to) {
    var until = to == null ? null : Timestamp.from(to);
    jdbc.update(
        "INSERT INTO room_assignment(id,room_id,student_account_id,status,start_date,"
            + "checked_in_at,checked_out_at,created_at,updated_at,effective_start_at,"
            + "reserved_until,stay_id,end_reason) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?)",
        UUID.randomUUID(),
        room,
        student,
        to == null ? "CHECKED_IN" : "CHECKED_OUT",
        java.sql.Date.valueOf(LocalDate.ofInstant(held, java.time.ZoneOffset.ofHours(7))),
        Timestamp.from(from),
        until,
        Timestamp.from(held),
        Timestamp.from(held),
        Timestamp.from(held),
        until,
        stay,
        to == null ? null : "DEPARTURE");
  }

  /** One to three meters over the month; one room utility in five lacks something. */
  private void meters(Random random, UUID room, Meter.Utility utility) {
    int wrong = random.nextInt(20); // 0 a reading, 1 a tariff, 2 and 3 another price
    var bounds = new TreeSet<Instant>();
    int replaced = wrong == 2 || wrong == 3 ? 1 : Math.max(0, random.nextInt(5) - 2);
    while (bounds.size() < replaced) bounds.add(moment(random));
    var cuts = new ArrayList<Instant>(bounds);
    cuts.addFirst(OPEN.minus(Duration.ofDays(40)));
    var price = new BigDecimal(List.of("3000", "12345.67", "0", "2999.999").get(random.nextInt(4)));
    for (int i = 0; i < cuts.size(); i++) {
      var from = cuts.get(i);
      var to = i + 1 < cuts.size() ? cuts.get(i + 1) : null;
      var rate = wrong > 1 && wrong < 4 && i == 1 ? price.add(BigDecimal.TEN) : price;
      meter(random, room, utility, from, to, wrong == 1 ? null : rate, wrong == 0);
    }
  }

  private void meter(
      Random random,
      UUID room,
      Meter.Utility utility,
      Instant from,
      Instant to,
      BigDecimal price,
      boolean unread) {
    var meter = UUID.randomUUID();
    var assignment = UUID.randomUUID();
    var unit = utility == Meter.Utility.ELECTRICITY ? "kWh" : "m3";
    var first = from.isBefore(OPEN) ? OPEN : from;
    var last = to == null ? CLOSE : to;
    var points = new TreeSet<Instant>(List.of(first, last));
    long span = Duration.between(first, last).toSeconds();
    for (int extra = random.nextInt(4); extra > 0; extra--)
      points.add(first.plusSeconds((long) (random.nextDouble() * span)));
    if (unread) points.remove(last);
    var readings = new ArrayList<AcceptedReading>();
    var value = BigDecimal.valueOf(random.nextInt(5000));
    for (var at : points) {
      readings.add(
          new AcceptedReading(
              new MeterReadingPolicy.Reading(meter, at, value, unit),
              evidence,
              staff,
              CLOSE.plusSeconds(3600)));
      value = value.add(BigDecimal.valueOf(random.nextInt(40_000), 3));
    }
    write(() -> {
      new MeterWriteRepositoryAdapter(named)
          .insert(Meter.create(meter, utility, unit, meter.toString(), new BigDecimal("100000")));
      new MeterAssignmentWriteRepositoryAdapter(named)
          .insert(
              assignment,
              new MeterAssignmentPolicy.Assignment(meter, room, utility, from, to),
              evidence,
              staff,
              CLOSE);
      if (price != null)
        new TariffWriteRepositoryAdapter(named)
            .insert(
                UUID.randomUUID(),
                new UtilityTariff.Rate(assignment, utility, MAR_1, price, 1, false),
                staff,
                OPEN);
      new ReadingWriteRepositoryAdapter(named).insertAll(readings);
    });
  }

  private void write(Runnable action) {
    new TransactionTemplate(transactions).executeWithoutResult(s -> action.run());
  }
}
