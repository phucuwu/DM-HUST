package vn.edu.hust.dmhust.modules.accommodation.support;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.function.Supplier;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.PlatformTransactionManager;
import vn.edu.hust.dmhust.modules.accommodation.application.allocation.ManageRoomAssignmentHandler;
import vn.edu.hust.dmhust.modules.accommodation.application.roomassignment.StaffAssignmentResult;
import vn.edu.hust.dmhust.modules.housing.support.HousingFixtures.Type;
import vn.edu.hust.dmhust.modules.identity.contract.Classification;
import vn.edu.hust.dmhust.modules.identity.contract.CurrentAccount;
import vn.edu.hust.dmhust.modules.identity.contract.RoleCode;
import vn.edu.hust.dmhust.modules.identity.infrastructure.security.DmsAuthentication;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.support.IdentityFixtures;
import vn.edu.hust.dmhust.support.LockHolder;

/**
 * Base of the S3 allocation tests: an in-scope staff member, a room of capacity 2 and an intake
 * whose allocation closes at {@link #CLOSES}, with {@link ApplicationQueueDouble} for 2.04.
 */
@Import(ApplicationQueueDouble.Config.class)
public abstract class AllocationIT extends AccommodationWebIT {

  protected static final Instant CLOSES = Instant.parse("2027-01-20T10:00:00Z");
  protected static final LocalDate SINCE = LocalDate.of(2026, 1, 1);
  protected static final LocalDate FEB_1 = LocalDate.of(2027, 2, 1);
  protected static final LocalDate JUN_30 = LocalDate.of(2027, 6, 30);

  /** An approved application in the queue. */
  public record Applied(UUID id, UUID student, long revision) {}

  @Autowired protected ApplicationQueueDouble queue;
  @Autowired protected ManageRoomAssignmentHandler allocations;
  @Autowired protected PlatformTransactionManager transactions;

  protected UUID building;
  protected UUID room;
  protected UUID staff;
  private UUID intake;
  private int applied;

  @BeforeEach
  void allocationSetUp() {
    queue.reset();
    applied = 0;
    building = fixtures.housing().building(10);
    room = room(2);
    staff = staffOf(building);
    intake = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO intake (id, name, allocation_closes_at, created_at, created_by)"
            + " VALUES (?, 'Fixture intake', ?, now(), ?)",
        intake,
        Timestamp.from(CLOSES),
        staff);
  }

  /** An Available room of {@code beds} in the staff member's building. */
  protected UUID room(int beds) {
    return fixtures.housing().room(building, "3", fixtures.housing().roomType(beds, SINCE), SINCE);
  }

  protected UUID staffOf(UUID... buildings) {
    UUID account =
        new IdentityFixtures(jdbc)
            .staff(
                IdentityFixtures.email("alloc"),
                "fixture password 1",
                false,
                vn.edu.hust.dmhust.modules.identity.domain.RoleCode.ACCOMMODATION_STAFF);
    inScope(account, buildings);
    return account;
  }

  protected void inScope(UUID account, UUID... buildings) {
    jdbc.update("INSERT INTO staff_scope (account_id) VALUES (?) ON CONFLICT DO NOTHING", account);
    for (UUID id : buildings) {
      jdbc.update(
          "INSERT INTO staff_building_assignment (id, account_id, building_id, assigned_at,"
              + " assigned_by) VALUES (?, ?, ?, now(), ?)",
          UUID.randomUUID(),
          account,
          id,
          account);
    }
  }

  /** An Active student with an approved profile, STUDYING, without a recorded gender. */
  protected UUID studying() {
    UUID student = fixtures.student();
    jdbc.update(
        "UPDATE student SET profile_status = 'APPROVED', enrollment_status = 'STUDYING',"
            + " reviewed_at = now(), reviewed_by = ?, reviewed_by_role = 'ACCOMMODATION_STAFF'"
            + " WHERE account_id = ?",
        staff,
        student);
    return student;
  }

  protected void enrollment(UUID student, String status) {
    jdbc.update("UPDATE student SET enrollment_status = ? WHERE account_id = ?", status, student);
  }

  /** The next application in the queue, after every earlier one of the same score. */
  protected Applied apply(UUID student, int score, LocalDate start, LocalDate end) {
    UUID id = UUID.randomUUID();
    int order = applied++;
    Timestamp at = Timestamp.from(Instant.parse("2027-01-01T00:00:00Z").plusSeconds(order));
    jdbc.update(
        "INSERT INTO accommodation_application (id, reference, intake_id, student_account_id,"
            + " status, stay_start, stay_end, preferences, claims_disability, claims_hardship,"
            + " declaration_accepted, submitted_at, application_time, revision)"
            + " VALUES (?, ?, ?, ?, 'APPROVED', ?, ?, 'Building Z, please', false, false, true, ?,"
            + " ?, 3)",
        id,
        "A" + id.toString().replace("-", "").substring(0, 15),
        intakeFor(student),
        student,
        start,
        end,
        at,
        at);
    queue.enroll(id, score);
    return new Applied(id, student, 3);
  }

  /** A new intake for a student's second application: one is active per intake and student. */
  private UUID intakeFor(UUID student) {
    Boolean used =
        jdbc.queryForObject(
            "SELECT EXISTS (SELECT 1 FROM accommodation_application"
                + " WHERE intake_id = ? AND student_account_id = ?)",
            Boolean.class,
            intake,
            student);
    if (!Boolean.TRUE.equals(used)) {
      return intake;
    }
    UUID next = UUID.randomUUID();
    jdbc.update(
        "INSERT INTO intake (id, name, allocation_closes_at, created_at, created_by)"
            + " SELECT ?, name, allocation_closes_at, created_at, created_by FROM intake"
            + " WHERE id = ?",
        next,
        intake);
    return next;
  }

  protected Applied apply() {
    return apply(studying(), 0, FEB_1, JUN_30);
  }

  protected StaffAssignmentResult allocate(UUID roomId, Applied application) {
    return allocateAs(staff, roomId, application);
  }

  protected StaffAssignmentResult allocateAs(UUID account, UUID roomId, Applied application) {
    return asStaff(
        account, () -> allocations.allocate(roomId, application.id(), application.revision()));
  }

  protected static <T> T asStaff(UUID account, Supplier<T> action) {
    SecurityContextHolder.getContext()
        .setAuthentication(
            new DmsAuthentication(
                new CurrentAccount(
                    account,
                    UUID.randomUUID(),
                    Classification.STAFF,
                    Set.of(RoleCode.ACCOMMODATION_STAFF),
                    false)));
    try {
      return action.get();
    } finally {
      SecurityContextHolder.clearContext();
    }
  }

  /** Refused with {@code code}, and nothing but the REJECTED audit row is left (001-10). */
  protected void assertRefused(UUID roomId, Applied application, String code) {
    Map<String, Object> before = trace(roomId, application);
    long rejected = rejected(roomId, code);

    assertThatThrownBy(() -> allocate(roomId, application))
        .isInstanceOfSatisfying(DomainException.class, e -> assertThat(e.code()).isEqualTo(code));

    assertThat(trace(roomId, application))
        .as("nothing but the audit row changed")
        .isEqualTo(before);
    assertThat(rejected(roomId, code)).isEqualTo(rejected + 1);
  }

  protected long rejected(UUID roomId, String code) {
    return fixtures.auditRows("ROOM_ALLOCATED", roomId, "REJECTED").stream()
        .filter(r -> code.equals(r.get("reason")))
        .count();
  }

  /** Everything an allocation writes, for the room, the student and the application. */
  protected Map<String, Object> trace(UUID roomId, Applied application) {
    return Map.of(
        "application",
        jdbc.queryForList("SELECT * FROM accommodation_application WHERE id = ?", application.id()),
        "assignments",
        jdbc.queryForList(
            "SELECT * FROM room_assignment WHERE room_id = ? OR student_account_id = ? ORDER BY id",
            roomId,
            application.student()),
        "events",
        count("residency_event"),
        "skips",
        count("allocation_skip"),
        "outcomes",
        count("assignment_outcome"),
        "sequence",
        jdbc.queryForList("SELECT last_sequence FROM assignment_outcome_sequence", Long.class),
        "success",
        count("audit_event WHERE event_type = 'ROOM_ALLOCATED' AND outcome = 'SUCCESS'"));
  }

  protected long count(String table) {
    return jdbc.queryForObject("SELECT count(*) FROM " + table, Long.class);
  }

  protected List<Map<String, Object>> skipsOf(UUID assignment) {
    return jdbc.queryForList(
        "SELECT skipped_application_id, queue_position, reason_code FROM allocation_skip"
            + " WHERE allocated_assignment_id = ? ORDER BY queue_position",
        assignment);
  }

  /** {@link LockHolder#whileHolding}, answering the code of a refused waiter. */
  protected Object whileHolding(Runnable holder, Callable<Object> waiter, Runnable meanwhile)
      throws Exception {
    return LockHolder.whileHolding(
        jdbc,
        transactions,
        holder,
        () -> {
          try {
            return waiter.call();
          } catch (DomainException refused) {
            return refused.code();
          }
        },
        meanwhile);
  }

  protected Type type(int beds, String status) {
    return fixtures
        .housing()
        .roomType(
            vn.edu.hust.dmhust.modules.housing.support.HousingFixtures.unique("T"),
            beds,
            1_000_000L,
            status,
            SINCE);
  }
}
