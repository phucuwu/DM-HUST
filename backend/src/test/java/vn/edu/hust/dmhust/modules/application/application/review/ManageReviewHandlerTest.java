package vn.edu.hust.dmhust.modules.application.application.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;
import vn.edu.hust.dmhust.modules.application.application.ApplicationActor;
import vn.edu.hust.dmhust.modules.application.application.ApplicationEvidence;
import vn.edu.hust.dmhust.modules.application.application.allocationqueue.ManageQueueCalculationHandler;
import vn.edu.hust.dmhust.modules.application.application.port.read.StaffApplicationReadRepository;
import vn.edu.hust.dmhust.modules.application.domain.Application;
import vn.edu.hust.dmhust.modules.application.domain.ApplicationDetails;
import vn.edu.hust.dmhust.modules.application.domain.ApplicationOutcome;
import vn.edu.hust.dmhust.modules.application.domain.ApplicationStatus;
import vn.edu.hust.dmhust.modules.application.domain.ReviewDecision;
import vn.edu.hust.dmhust.modules.application.domain.ReviewResult;
import vn.edu.hust.dmhust.modules.application.domain.StayRange;
import vn.edu.hust.dmhust.modules.application.domain.repository.write.ApplicationWriteRepository;
import vn.edu.hust.dmhust.modules.application.domain.repository.write.ApplicationWriteRepository.Overdue;
import vn.edu.hust.dmhust.modules.student.contract.StudentEligibility;
import vn.edu.hust.dmhust.platform.audit.ActorType;
import vn.edu.hust.dmhust.platform.audit.AuditEntry;
import vn.edu.hust.dmhust.platform.audit.AuditRecorder;
import vn.edu.hust.dmhust.platform.time.BusinessCalendar;

/** Unit tests for batched deadline rejection in {@link ManageReviewHandler#rejectOverdue(int)}. */
class ManageReviewHandlerTest {

  private static final Instant NOW = Instant.parse("2026-11-25T10:00:00Z");
  private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
  private static final BusinessCalendar CALENDAR = new BusinessCalendar(CLOCK);

  @Test
  @Tag("AC-S2-F13-005-08")
  void rejectOverdueSkipsAllWritesWhenNothingIsOverdue() {
    ApplicationWriteRepository applications = mock(ApplicationWriteRepository.class);
    AuditRecorder audit = mock(AuditRecorder.class);
    when(applications.overdueForUpdate(NOW, 100)).thenReturn(List.of());

    ManageReviewHandler handler = handler(applications, audit);

    assertThat(handler.rejectOverdue(100)).isZero();
    verify(applications, never()).save(any(), any(), anyBoolean());
    verify(applications, never()).saveRejectedBatch(any());
    verify(applications, never()).createReview(any());
    verify(applications, never()).createReviewsBatch(any());
    verify(applications, never()).createOutcomes(any());
    verifyNoInteractions(audit);
  }

  @Test
  @Tag("AC-S2-F13-005-08")
  @Tag("AC-S2-F13-009-03")
  @SuppressWarnings("unchecked")
  void rejectOverdueBatchesUpdatesReviewsAndAuditEntriesInOrder() {
    ApplicationWriteRepository applications = mock(ApplicationWriteRepository.class);
    AuditRecorder audit = mock(AuditRecorder.class);
    Instant d1 = NOW.minusSeconds(7_200);
    Instant d2 = NOW.minusSeconds(3_600);
    Application first = app(ApplicationStatus.SUBMITTED, 1L);
    Application second = app(ApplicationStatus.UNDER_REVIEW, 3L);
    when(applications.overdueForUpdate(NOW, 100))
        .thenReturn(List.of(new Overdue(first, d1), new Overdue(second, d2)));

    ManageReviewHandler handler = handler(applications, audit);
    int done = handler.rejectOverdue(100);

    assertThat(done).isEqualTo(2);
    verify(applications, never()).save(any(), any(), anyBoolean());
    verify(applications, never()).createReview(any());
    verify(audit, never()).record(any());

    ArgumentCaptor<List<Application>> appsCap = ArgumentCaptor.forClass(List.class);
    ArgumentCaptor<List<ReviewDecision>> reviewsCap = ArgumentCaptor.forClass(List.class);
    ArgumentCaptor<List<AuditEntry>> auditCap = ArgumentCaptor.forClass(List.class);
    ArgumentCaptor<List<ApplicationOutcome>> outcomesCap = ArgumentCaptor.forClass(List.class);
    InOrder order = inOrder(applications, audit);
    order.verify(applications).saveRejectedBatch(appsCap.capture());
    order.verify(applications).createReviewsBatch(reviewsCap.capture());
    order.verify(audit).recordBatch(auditCap.capture());
    order.verify(applications).createOutcomes(outcomesCap.capture());

    assertThat(appsCap.getValue()).containsExactly(first, second);
    assertThat(first.status()).isEqualTo(ApplicationStatus.REJECTED);
    assertThat(first.revision()).isEqualTo(2L);
    assertThat(second.status()).isEqualTo(ApplicationStatus.REJECTED);
    assertThat(second.revision()).isEqualTo(4L);

    List<ReviewDecision> savedReviews = reviewsCap.getValue();
    assertThat(savedReviews).hasSize(2);
    assertThat(savedReviews.get(0).applicationId()).isEqualTo(first.id());
    assertThat(savedReviews.get(0).applicationRevision()).isEqualTo(1L);
    assertThat(savedReviews.get(0).result()).isEqualTo(ReviewResult.REJECTED);
    assertThat(savedReviews.get(0).reason()).isEqualTo(ReviewDecision.DEADLINE_REASON);
    assertThat(savedReviews.get(0).decidedBy()).isNull();
    assertThat(savedReviews.get(0).decidedAt()).isEqualTo(d1);
    assertThat(savedReviews.get(0).appealOpenUntil()).isNotNull();
    assertThat(savedReviews.get(1).applicationId()).isEqualTo(second.id());
    assertThat(savedReviews.get(1).applicationRevision()).isEqualTo(3L);
    assertThat(savedReviews.get(1).decidedAt()).isEqualTo(d2);

    List<AuditEntry> entries = auditCap.getValue();
    assertThat(entries).hasSize(2);
    assertThat(entries.get(0).actorType()).isEqualTo(ActorType.SYSTEM);
    assertThat(entries.get(0).actorAccountId()).isNull();
    assertThat(entries.get(0).eventType()).isEqualTo("APPLICATION_REJECTED");
    assertThat(entries.get(0).targetType()).isEqualTo("APPLICATION");
    assertThat(entries.get(0).targetId()).isEqualTo(first.id().toString());
    assertThat(entries.get(0).oldValues()).isEqualTo(Map.of("status", "SUBMITTED"));
    assertThat(entries.get(0).newValues())
        .containsEntry("status", "REJECTED")
        .containsEntry("revision", 2L)
        .containsEntry("reviewId", savedReviews.get(0).id().toString())
        .containsEntry("reviewedRevision", 1L)
        .containsEntry("reason", ReviewDecision.DEADLINE_REASON)
        .containsEntry("disabilityPoint", 0)
        .containsEntry("hardshipPoint", 0)
        .containsEntry("decidedAt", d1.toString())
        .containsEntry("appealOpenUntil", savedReviews.get(0).appealOpenUntil().toString());
    assertThat(entries.get(0).context().domain()).isEqualTo("APPLICATION");
    assertThat(entries.get(0).context().actorRole()).isEqualTo("SYSTEM");
    assertThat(entries.get(0).context().effectiveAt()).isEqualTo(d1);
    assertThat(entries.get(0).context().correctsEventId()).isNull();
    assertThat(entries.get(1).targetId()).isEqualTo(second.id().toString());
    assertThat(entries.get(1).context().domain()).isEqualTo("APPLICATION");
    assertThat(entries.get(1).context().actorRole()).isEqualTo("SYSTEM");
    assertThat(entries.get(1).context().effectiveAt()).isEqualTo(d2);
    assertThat(entries.get(1).oldValues()).isEqualTo(Map.of("status", "UNDER_REVIEW"));
    assertThat(entries.get(1).newValues())
        .containsEntry("revision", 4L)
        .containsEntry("reviewedRevision", 3L)
        .containsEntry("reviewId", savedReviews.get(1).id().toString());
    assertThat(outcomesCap.getValue()).hasSize(2);
  }

  private static ManageReviewHandler handler(
      ApplicationWriteRepository applications, AuditRecorder audit) {
    PlatformTransactionManager tx = mock(PlatformTransactionManager.class);
    TransactionStatus status = new SimpleTransactionStatus();
    when(tx.getTransaction(any())).thenReturn(status);
    return new ManageReviewHandler(
        mock(ApplicationActor.class),
        applications,
        mock(StaffApplicationReadRepository.class),
        mock(StudentEligibility.class),
        mock(ApplicationEvidence.class),
        mock(ManageQueueCalculationHandler.class),
        audit,
        tx,
        Clock.fixed(NOW, ZoneOffset.UTC),
        CALENDAR);
  }

  private static Application app(ApplicationStatus status, long revision) {
    Instant submitted = NOW.minusSeconds(86_400);
    return Application.restore(
        UUID.randomUUID(),
        "APP-2026-" + UUID.randomUUID().toString().substring(0, 6),
        UUID.randomUUID(),
        UUID.randomUUID(),
        true,
        submitted,
        status,
        new ApplicationDetails(
            new StayRange(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 6, 30)),
            "Near library",
            false,
            true),
        submitted,
        revision,
        null,
        null,
        null);
  }
}
