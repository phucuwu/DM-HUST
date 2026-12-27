package vn.edu.hust.dmhust.modules.application.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.modules.application.application.allocationqueue.ManageAllocationClaimHandler;
import vn.edu.hust.dmhust.modules.application.contract.AllocationClaim;
import vn.edu.hust.dmhust.modules.application.domain.repository.write.ApplicationWriteRepository;
import vn.edu.hust.dmhust.modules.application.support.ApplicationWebIT;
import vn.edu.hust.dmhust.modules.application.support.Claims;
import vn.edu.hust.dmhust.modules.application.support.Race;
import vn.edu.hust.dmhust.modules.student.contract.StudentEligibility;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;
import vn.edu.hust.dmhust.platform.error.DomainException;
import vn.edu.hust.dmhust.support.LockHolder;
import vn.edu.hust.dmhust.support.MutableClock;

/** S2-F13 T088: concurrent claims, and claims racing the student's own commands. */
class AllocationClaimRaceIT extends ApplicationWebIT {

  private static final int ROUNDS = 5;
  private static final String CLAIMED = "CLAIMED";

  @Autowired private AllocationClaim claims;
  @Autowired private StudentEligibility eligibility;
  @Autowired private ApplicationActor actor;
  @Autowired private ApplicationWriteRepository applications;
  @Autowired private AuditRecorder audit;
  @Autowired private PlatformTransactionManager transactions;

  /** An approved application (revision 2) in an open window. */
  private UUID approved(Student student) {
    Response s = submitted(student, openIntake());
    assertThat(approve(s.id(), 1, 0, 0).status()).isEqualTo(200);
    return s.id();
  }

  /** {@link #CLAIMED}, or the refusal code; takes 2.05's locks in its order. */
  private String claim(AllocationClaim producer, Student student, UUID id) {
    try {
      Claims.asStaff(() ->
          new TransactionTemplate(transactions)
              .execute(tx -> {
                eligibility.readLocked(student.id());
                return producer.claim(id, 2);
              }));
      return CLAIMED;
    } catch (DomainException refused) {
      return refused.code();
    }
  }

  private boolean allocated(UUID id) {
    return count(
            "SELECT count(*) FROM accommodation_application"
                + " WHERE id = ? AND allocated_at IS NOT NULL",
            id)
        == 1;
  }

  @Test
  @Tag("AC-S2-F13-007-03")
  void oneOfTwoConcurrentClaimsSucceeds() throws Exception {
    for (int round = 0; round < ROUNDS; round++) {
      Student student = eligibleStudent();
      UUID id = approved(student);
      List<Callable<String>> actions =
          List.of(() -> claim(claims, student, id), () -> claim(claims, student, id));

      assertThat(Race.run(actions))
          .containsExactlyInAnyOrder(CLAIMED, "APPLICATION_REVISION_CHANGED");

      assertThat(count("SELECT revision FROM accommodation_application WHERE id = ?", id))
          .isEqualTo(3);
      assertThat(
              count(
                  "SELECT count(*) FROM audit_event WHERE event_type = 'APPLICATION_CLAIMED'"
                      + " AND target_id = ?",
                  id.toString()))
          .isEqualTo(1);
    }
  }

  @Test
  @Tag("AC-S2-F13-007-02")
  void aClaimThatWaitsPastTheClosingInstantIsRefused() throws Exception {
    Student student = eligibleStudent();
    UUID id = approved(student);
    Instant closesAt =
        jdbc.queryForObject(
                "SELECT i.allocation_closes_at FROM intake i JOIN accommodation_application a"
                    + " ON a.intake_id = i.id WHERE a.id = ?",
                java.sql.Timestamp.class,
                id)
            .toInstant();
    MutableClock clock = new MutableClock(closesAt.minusMillis(1));
    AllocationClaim producer =
        new ManageAllocationClaimHandler(actor, applications, eligibility, audit, clock);

    String outcome =
        LockHolder.whileHolding(
            jdbc,
            transactions,
            () -> applications.findForUpdate(id).orElseThrow(),
            () -> claim(producer, student, id),
            () -> clock.set(closesAt));

    assertThat(outcome).isEqualTo("ALLOCATION_CLOSED");
    assertThat(allocated(id)).isFalse();
  }

  @Test
  @Tag("AC-S2-F13-004-07")
  void anEditRacingAClaimGivesOneSerialOrder() throws Exception {
    for (int round = 0; round < ROUNDS; round++) {
      Student student = eligibleStudent();
      UUID id = approved(student);
      List<Callable<String>> actions =
          List.of(
              () -> claim(claims, student, id),
              () -> outcome(edit(student, id, editJson(2, STAY_START, STAY_END))));

      List<String> results = Race.run(actions);

      assertThat(results).containsOnlyOnce("APPLICATION_REVISION_CHANGED");
      boolean claimed = results.get(0).equals(CLAIMED);
      assertThat(allocated(id)).isEqualTo(claimed);
      assertThat(status(id)).isEqualTo(claimed ? "APPROVED" : "UNDER_REVIEW");
      assertThat(count("SELECT count(*) FROM application_revision WHERE application_id = ?", id))
          .isEqualTo(claimed ? 1 : 2);
    }
  }

  @Test
  @Tag("AC-S2-F13-004-07")
  void aWithdrawalRacingAClaimGivesOneSerialOrder() throws Exception {
    for (int round = 0; round < ROUNDS; round++) {
      Student student = eligibleStudent();
      UUID id = approved(student);
      List<Callable<String>> actions =
          List.of(() -> claim(claims, student, id), () -> outcome(withdraw(student, id, 2, null)));

      List<String> results = Race.run(actions);

      assertThat(results).containsOnlyOnce("APPLICATION_REVISION_CHANGED");
      boolean claimed = results.get(0).equals(CLAIMED);
      assertThat(allocated(id)).isEqualTo(claimed);
      assertThat(status(id)).isEqualTo(claimed ? "APPROVED" : "WITHDRAWN");
    }
  }

  @Test
  @Tag("AC-S2-F13-004-07")
  void aWithdrawalRacingAnApprovalGivesOneSerialOrder() throws Exception {
    for (int round = 0; round < ROUNDS; round++) {
      Student student = eligibleStudent();
      UUID id = submitted(student, openIntake()).id();
      List<Callable<String>> actions =
          List.of(
              () -> outcome(approve(id, 1, 0, 0)), () -> outcome(withdraw(student, id, 1, null)));

      List<String> results = Race.run(actions);

      assertThat(results).containsExactlyInAnyOrder("OK", "APPLICATION_REVISION_CHANGED");
      boolean approved = results.get(0).equals("OK");
      assertThat(status(id)).isEqualTo(approved ? "APPROVED" : "WITHDRAWN");
      assertThat(reviews(id)).isEqualTo(approved ? 1 : 0);
    }
  }

  private static String outcome(Response r) {
    return r.status() == 200 ? "OK" : r.errorCode();
  }
}
