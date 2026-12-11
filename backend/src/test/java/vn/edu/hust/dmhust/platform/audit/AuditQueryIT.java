package vn.edu.hust.dmhust.platform.audit;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import vn.edu.hust.dmhust.platform.audit.AuditQuery.AuditView;
import vn.edu.hust.dmhust.support.MutableClock;
import vn.edu.hust.dmhust.support.MutableClockConfig;
import vn.edu.hust.dmhust.support.PostgresIT;

/** S1-F03 T005: the read API over audit rows of one target. */
@Import(MutableClockConfig.class)
class AuditQueryIT extends PostgresIT {

  @Autowired AuditRecorder recorder;
  @Autowired AuditQuery query;
  @Autowired MutableClock clock;
  @Autowired PlatformTransactionManager transactions;

  private void record(UUID actor, String event, String target, Map<String, Object> values) {
    clock.advance(java.time.Duration.ofSeconds(1));
    new TransactionTemplate(transactions)
        .executeWithoutResult(s ->
            recorder.record(
                AuditEntry.byUser(actor, event, "STUDENT_PROFILE", target, null, values)));
  }

  @Test
  @Tag("AC-S1-F03-009-01")
  @Tag("AC-S1-F03-009-03")
  void onlyTheTargetsRowsOfTheNamedEventsNewestFirstInPages() {
    clock.set(Instant.parse("2026-11-01T00:00:00Z"));
    UUID actor = UUID.randomUUID();
    String mine = UUID.randomUUID().toString();
    String other = UUID.randomUUID().toString();
    record(actor, "PROFILE_SUBMITTED", mine, Map.of("n", 1));
    record(actor, "PASSWORD_CHANGED", mine, Map.of("n", 2));
    record(actor, "PROFILE_SUBMITTED", other, Map.of("n", 3));
    record(actor, "PROFILE_APPROVED", mine, Map.of("n", 4));
    record(actor, "PROFILE_CORRECTED", mine, Map.of("n", 5));

    Set<String> events = Set.of("PROFILE_SUBMITTED", "PROFILE_APPROVED", "PROFILE_CORRECTED");
    Page<AuditView> first = query.forTarget("STUDENT_PROFILE", mine, events, 0, 2);
    assertThat(first.getTotalElements()).isEqualTo(3);
    assertThat(first.getContent())
        .extracting(AuditView::eventType)
        .containsExactly("PROFILE_CORRECTED", "PROFILE_APPROVED");
    Page<AuditView> second = query.forTarget("STUDENT_PROFILE", mine, events, 1, 2);
    assertThat(second.getContent())
        .extracting(AuditView::eventType)
        .containsExactly("PROFILE_SUBMITTED");
    assertThat(second.getContent().get(0).newValues()).containsEntry("n", 1);
    assertThat(query.forTarget("STUDENT_PROFILE", mine, Set.of(), 0, 10).getTotalElements())
        .isZero();
    assertThat(query.latest("STUDENT_PROFILE", mine, Set.of("PROFILE_APPROVED")))
        .contains(clock.instant().minusSeconds(1));
  }

  @Test
  @Tag("AC-S1-F03-009-01")
  void rowsWithTheSameInstantListInTheOrderTheyWereWritten() {
    clock.set(Instant.parse("2026-11-02T00:00:00Z"));
    UUID actor = UUID.randomUUID();
    String mine = UUID.randomUUID().toString();
    for (int n = 1; n <= 6; n++) {
      Map<String, Object> values = Map.of("n", n);
      new TransactionTemplate(transactions)
          .executeWithoutResult(s ->
              recorder.record(
                  AuditEntry.byUser(
                      actor, "PROFILE_SUBMITTED", "STUDENT_PROFILE", mine, null, values)));
    }

    // Random ids would pass this by chance once in 720 runs.
    assertThat(
            query
                .forTarget("STUDENT_PROFILE", mine, Set.of("PROFILE_SUBMITTED"), 0, 10)
                .getContent())
        .extracting(v -> v.newValues().get("n"))
        .containsExactly(6, 5, 4, 3, 2, 1);
  }

  @Test
  @Tag("AC-S1-F03-009-02")
  void aReaderNeverReceivesTheActorsAccountId() {
    List<String> components =
        Arrays.stream(AuditView.class.getRecordComponents()).map(c -> c.getName()).toList();
    assertThat(components).containsExactly("occurredAt", "eventType", "oldValues", "newValues");
  }
}
